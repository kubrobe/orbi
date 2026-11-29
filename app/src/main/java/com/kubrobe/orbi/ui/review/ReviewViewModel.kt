package com.kubrobe.orbi.ui.review

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kubrobe.orbi.data.OrbiRepository
import com.kubrobe.orbi.data.ai.AiClient
import com.kubrobe.orbi.data.ai.AiProblem
import com.kubrobe.orbi.data.ai.AiResult
import com.kubrobe.orbi.data.prefs.SettingsStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import com.kubrobe.orbi.data.capture.CaptureRepository
import com.kubrobe.orbi.data.capture.CaptureSuggestion
import com.kubrobe.orbi.data.db.CaptureEntity
import com.kubrobe.orbi.data.db.CategoryEntity
import com.kubrobe.orbi.data.db.TxType
import com.kubrobe.orbi.data.db.WalletWithBalance
import com.kubrobe.orbi.domain.CaptureDirection
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** What the AI category helper can do right now. */
enum class AiMode { OFF, NEEDS_SHARING, READY }

/** Result of asking the AI about one payment. Nothing is saved from it; the person still taps Add. */
sealed interface AiAsk {
    data object Loading : AiAsk
    data class Suggested(val categoryId: Long) : AiAsk
    data object NoIdea : AiAsk
    data class Problem(val problem: AiProblem) : AiAsk
}

data class ReviewItem(
    val capture: CaptureEntity,
    val suggestion: CaptureSuggestion,
    /** Same amount around the same time already exists (probably typed in by hand). */
    val maybeDuplicate: Boolean,
)

data class ReviewUiState(
    val loaded: Boolean = false,
    val items: List<ReviewItem> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val wallets: List<WalletWithBalance> = emptyList(),
)

private data class Inputs(
    val pending: List<CaptureEntity>,
    val rules: List<com.kubrobe.orbi.data.db.CaptureRuleEntity>,
    val categories: List<CategoryEntity>,
    val wallets: List<WalletWithBalance>,
)

@OptIn(ExperimentalCoroutinesApi::class)
class ReviewViewModel(
    private val captures: CaptureRepository,
    private val repository: OrbiRepository,
    private val ai: AiClient,
    settings: SettingsStore,
) : ViewModel() {

    /** The merchant name of a payment is the only thing sent, and only after the person taps Suggest. */
    val aiMode: StateFlow<AiMode> = settings.settings.map { s ->
        when {
            !s.aiConfigured -> AiMode.OFF
            !s.aiShareDetails -> AiMode.NEEDS_SHARING
            else -> AiMode.READY
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AiMode.OFF)

    private val _asks = MutableStateFlow<Map<Long, AiAsk>>(emptyMap())
    val asks: StateFlow<Map<Long, AiAsk>> = _asks.asStateFlow()

    fun suggest(captureId: Long, merchant: String, categories: List<Pair<Long, String>>) {
        if (_asks.value[captureId] == AiAsk.Loading) return
        _asks.update { it + (captureId to AiAsk.Loading) }
        viewModelScope.launch {
            val result = ai.categorize(merchant, categories.map { it.second })
            val ask = when (result) {
                is AiResult.Failed -> AiAsk.Problem(result.problem)
                is AiResult.Ok -> categories.firstOrNull { it.second.equals(result.value, ignoreCase = true) }
                    ?.let { AiAsk.Suggested(it.first) } ?: AiAsk.NoIdea
            }
            _asks.update { it + (captureId to ask) }
        }
    }

    val uiState: StateFlow<ReviewUiState> = combine(
        captures.pending,
        captures.rules,
        repository.activeCategories,
        repository.walletsWithBalance,
    ) { p, r, c, w -> Inputs(p, r, c, w) }
        .mapLatest { input ->
            ReviewUiState(
                loaded = true,
                items = input.pending.map { cap ->
                    val type = if (cap.direction == CaptureDirection.INCOME) TxType.TOP_UP else TxType.EXPENSE
                    ReviewItem(
                        capture = cap,
                        suggestion = captures.suggest(cap, input.rules),
                        maybeDuplicate = repository.findSimilar(
                            type, cap.amountMinor, cap.currency, cap.occurredAt, CaptureRepository.SAME_PAYMENT_WINDOW,
                        ).isNotEmpty(),
                    )
                },
                categories = input.categories,
                wallets = input.wallets,
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReviewUiState())

    fun confirm(id: Long, direction: CaptureDirection, categoryId: Long?, walletId: Long, remember: Boolean, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = runCatching { captures.confirm(id, direction, categoryId, walletId, remember) }.isSuccess
            onDone(ok)
        }
    }

    fun dismiss(id: Long) {
        viewModelScope.launch { captures.dismiss(id) }
    }
}
