package com.kubrobe.orbi.ui.review

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kubrobe.orbi.data.OrbiRepository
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
) : ViewModel() {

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
