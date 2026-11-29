package com.kubrobe.orbi.ui.add

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kubrobe.orbi.R
import android.net.Uri
import com.kubrobe.orbi.data.OrbiRepository
import com.kubrobe.orbi.data.ai.AiClient
import com.kubrobe.orbi.data.ai.AiResult
import com.kubrobe.orbi.data.prefs.SettingsStore
import kotlinx.coroutines.flow.map
import com.kubrobe.orbi.data.receipts.ReceiptScanner
import com.kubrobe.orbi.data.receipts.ReceiptStore
import com.kubrobe.orbi.domain.ReceiptScan
import com.kubrobe.orbi.data.db.CategoryEntity
import com.kubrobe.orbi.data.db.TopUpSource
import com.kubrobe.orbi.data.db.TxType
import com.kubrobe.orbi.data.db.WalletWithBalance
import com.kubrobe.orbi.domain.CurrencyCode
import com.kubrobe.orbi.domain.Money
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

data class AddForm(
    val type: TxType = TxType.EXPENSE,
    val amountText: String = "",
    val walletId: Long? = null,
    val categoryId: Long? = null,
    val topUpSource: TopUpSource? = null,
    val note: String = "",
    /** Stored receipt photo file name (already shrunk), if one was attached. */
    val receiptName: String? = null,
    val receiptBusy: Boolean = false,
    val receiptFailed: Boolean = false,
    val scanBusy: Boolean = false,
    /** What the scanner found on the photo; shown as a suggestion the user accepts or ignores. */
    val scanResult: ReceiptScan? = null,
    val scanFailed: Boolean = false,
    val date: LocalDate = LocalDate.now(),
    @StringRes val error: Int? = null,
    val saving: Boolean = false,
    /** True while changing an existing transaction (the type can't change then). */
    val editing: Boolean = false,
    /** Set once the row is stored; the screen then closes itself. */
    val savedType: TxType? = null,
)

/** The optional AI category hint under the note field. Never blocks saving; failures just hide it. */
sealed interface AddAi {
    /** AI isn't set up: show nothing. */
    data object Off : AddAi
    /** Set up, but "Share notes and amounts" is off, so the note is never sent. */
    data object NeedsSharing : AddAi
    data object Idle : AddAi
    data object Loading : AddAi
    data class Suggested(val categoryId: Long) : AddAi
}

data class AddUiState(
    val form: AddForm = AddForm(),
    val wallets: List<WalletWithBalance> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
) {
    val selectedWallet: WalletWithBalance? = wallets.firstOrNull { it.wallet.id == form.walletId } ?: wallets.firstOrNull()
    val currency: CurrencyCode = selectedWallet?.wallet?.currency ?: CurrencyCode.UZS
}

class AddTransactionViewModel(
    savedStateHandle: SavedStateHandle,
    private val repository: OrbiRepository,
    private val receipts: ReceiptStore,
    private val scanner: ReceiptScanner,
    private val ai: AiClient,
    private val settings: SettingsStore,
) : ViewModel() {

    private val aiResult = MutableStateFlow<AddAi>(AddAi.Idle)

    /** Mode follows the settings; the actual result shows only in the READY mode. */
    val aiHint: StateFlow<AddAi> = combine(settings.settings.map { s ->
        when {
            !s.aiConfigured -> AddAi.Off
            !s.aiShareDetails -> AddAi.NeedsSharing
            else -> null
        }
    }, aiResult) { mode, result -> mode ?: result }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AddAi.Off)

    /** Asks the AI which category fits the shop or note. Called by the screen after the person stops typing. */
    fun suggestCategory(note: String, categories: List<Pair<Long, String>>) {
        val text = note.trim()
        if (text.length < 3 || categories.isEmpty() || form.value.type != TxType.EXPENSE) {
            aiResult.value = AddAi.Idle
            return
        }
        aiResult.value = AddAi.Loading
        viewModelScope.launch {
            val r = ai.categorize(text, categories.map { it.second })
            aiResult.value = (r as? AiResult.Ok)?.value
                ?.let { name -> categories.firstOrNull { it.second.equals(name, ignoreCase = true) } }
                ?.let { AddAi.Suggested(it.first) } ?: AddAi.Idle
        }
    }

    fun acceptSuggestion(categoryId: Long) {
        onCategory(categoryId)
        aiResult.value = AddAi.Idle
    }

    private val initialType: TxType = savedStateHandle.get<String>(ARG_TYPE)
        ?.let { raw -> TxType.entries.firstOrNull { it.name == raw } }
        ?: TxType.EXPENSE

    private val initialWallet: Long? = savedStateHandle.get<Long>(ARG_WALLET)?.takeIf { it > 0 }

    /** Set when the screen was opened from a swipe in History to change an existing transaction. */
    private val editId: Long? = savedStateHandle.get<Long>(ARG_EDIT)?.takeIf { it > 0 }
    private var originalReceipt: String? = null
    private var originalOccurredAt: Long = 0L
    private var originalDate: LocalDate? = null

    /** Chosen up front by the widget's quick-add buttons; the repository still validates on save. */
    private val initialCategory: Long? = savedStateHandle.get<Long>(ARG_CATEGORY)?.takeIf { it > 0 }

    private val form = MutableStateFlow(
        AddForm(type = initialType, walletId = initialWallet, categoryId = initialCategory, editing = editId != null),
    )

    init {
        if (editId != null) {
            viewModelScope.launch {
                val tx = repository.getTransaction(editId) ?: run {
                    form.update { it.copy(error = R.string.error_amount) }
                    return@launch
                }
                originalReceipt = tx.receiptPath
                originalOccurredAt = tx.occurredAt
                val day = com.kubrobe.orbi.ui.components.epochToLocalDate(tx.occurredAt)
                originalDate = day
                form.update {
                    it.copy(
                        type = tx.type,
                        amountText = com.kubrobe.orbi.ui.components.plainAmount(tx.amountMinor, tx.currency),
                        walletId = tx.walletId,
                        categoryId = tx.categoryId,
                        topUpSource = tx.topUpSource,
                        note = tx.note.orEmpty(),
                        receiptName = tx.receiptPath,
                        date = day,
                    )
                }
            }
        }
    }

    val uiState: StateFlow<AddUiState> = combine(
        form.asStateFlow(),
        repository.walletsWithBalance,
        repository.activeCategories,
    ) { f, wallets, categories ->
        AddUiState(form = f, wallets = wallets, categories = categories)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AddUiState(form = AddForm(type = initialType, walletId = initialWallet, categoryId = initialCategory)))

    fun onType(type: TxType) = form.update { it.copy(type = type, error = null) }

    fun onKey(key: Char) {
        val currency = uiState.value.currency
        form.update { it.copy(amountText = Money.applyKey(it.amountText, key, currency), error = null) }
    }

    fun onWallet(id: Long) {
        val newCurrency = uiState.value.wallets.firstOrNull { it.wallet.id == id }?.wallet?.currency ?: return
        form.update { f ->
            // Drop decimals that the new wallet's currency doesn't allow (USD → UZS).
            val text = if (newCurrency.decimals == 0) f.amountText.substringBefore('.') else f.amountText
            f.copy(walletId = id, amountText = text, error = null)
        }
    }

    fun onTopUpSource(source: TopUpSource) = form.update { it.copy(topUpSource = if (it.topUpSource == source) null else source) }

    fun onCategory(id: Long) = form.update { it.copy(categoryId = id, error = null) }

    fun cameraTarget(): Uri = receipts.newCameraTarget()

    suspend fun loadReceipt(name: String): android.graphics.Bitmap? = receipts.load(name)

    fun attachReceipt(source: Uri) {
        form.update { it.copy(receiptBusy = true, receiptFailed = false) }
        viewModelScope.launch {
            val name = receipts.save(source)
            val old = form.value.receiptName
            // The photo that came with the saved transaction is only dropped by the orphan cleanup after the edit is saved.
            if (name != null && old != null && old != originalReceipt) receipts.delete(old)
            form.update { it.copy(receiptBusy = false, receiptName = name ?: it.receiptName, receiptFailed = name == null, scanResult = null, scanFailed = false) }
        }
    }

    /** Reads the attached photo on the phone and offers the total it finds. Nothing is filled in until the user accepts. */
    fun scanReceipt() {
        val name = form.value.receiptName ?: return
        if (form.value.scanBusy) return
        val currency = uiState.value.currency
        form.update { it.copy(scanBusy = true, scanFailed = false, scanResult = null) }
        viewModelScope.launch {
            val bitmap = receipts.load(name)
            val scan = if (bitmap == null) null else runCatching { scanner.scan(bitmap, currency) }.getOrNull()
            val usable = scan?.takeIf { it.totalMinor != null || it.merchant != null }
            form.update { it.copy(scanBusy = false, scanResult = usable, scanFailed = usable == null) }
        }
    }

    fun acceptScan() {
        val scan = form.value.scanResult ?: return
        val currency = uiState.value.currency
        form.update { f ->
            f.copy(
                amountText = scan.totalMinor?.let { com.kubrobe.orbi.ui.components.plainAmount(it, currency) } ?: f.amountText,
                note = if (f.note.isBlank() && scan.merchant != null) scan.merchant.take(OrbiRepository.MAX_NOTE_LENGTH) else f.note,
                scanResult = null,
                error = null,
            )
        }
    }

    /** Fills the amount and note from what the user said. The result is visible on screen and edited like typed text. */
    fun onVoice(text: String) {
        val currency = uiState.value.currency
        val entry = com.kubrobe.orbi.domain.VoiceParser.parse(text, currency)
        if (entry.amountMinor == null && entry.note == null) return
        form.update { f ->
            f.copy(
                amountText = entry.amountMinor?.let { com.kubrobe.orbi.ui.components.plainAmount(it, currency) } ?: f.amountText,
                note = entry.note ?: f.note,
                error = null,
            )
        }
    }

    fun dismissScan() = form.update { it.copy(scanResult = null, scanFailed = false) }

    fun removeReceipt() {
        form.value.receiptName?.takeIf { it != originalReceipt }?.let(receipts::delete)
        form.update { it.copy(receiptName = null, receiptFailed = false, scanResult = null, scanFailed = false) }
    }

    /** A photo that was never saved with an expense is deleted when the screen closes. */
    override fun onCleared() {
        val name = form.value.receiptName
        if (name != null && form.value.savedType == null && name != originalReceipt) receipts.delete(name)
        super.onCleared()
    }

    fun onNote(note: String) = form.update { it.copy(note = note.take(OrbiRepository.MAX_NOTE_LENGTH)) }

    fun onDate(date: LocalDate) {
        // Future dates are not allowed: an expense hasn't happened yet.
        val safe = if (date.isAfter(LocalDate.now())) LocalDate.now() else date
        form.update { it.copy(date = safe) }
    }

    fun save() {
        val state = uiState.value
        val f = state.form
        if (f.saving) return
        val wallet = state.selectedWallet ?: return
        val amount = Money.parseInput(f.amountText, wallet.wallet.currency)
        val error = when {
            amount == null && f.amountText.isNotEmpty() -> R.string.error_amount_too_big
            amount == null || amount <= 0L -> R.string.error_amount
            f.type == TxType.EXPENSE && f.categoryId == null -> R.string.error_category
            else -> null
        }
        if (error != null) {
            form.update { it.copy(error = error) }
            return
        }
        form.update { it.copy(saving = true) }
        viewModelScope.launch {
            val zone = ZoneId.systemDefault()
            val occurredAt = if (editId != null && f.date == originalDate) {
                originalOccurredAt
            } else if (f.date == LocalDate.now()) {
                System.currentTimeMillis()
            } else {
                f.date.atTime(LocalTime.NOON).atZone(zone).toInstant().toEpochMilli()
            }
            runCatching {
                if (editId != null) {
                    repository.updateTransaction(
                        id = editId,
                        walletId = wallet.wallet.id,
                        categoryId = f.categoryId,
                        amountMinor = amount!!,
                        note = f.note,
                        occurredAt = occurredAt,
                        topUpSource = f.topUpSource,
                        receiptPath = if (f.type == TxType.EXPENSE) f.receiptName else null,
                    )
                    return@runCatching
                }
                repository.addTransaction(
                    walletId = wallet.wallet.id,
                    categoryId = f.categoryId,
                    type = f.type,
                    amountMinor = amount!!,
                    note = f.note,
                    occurredAt = occurredAt,
                    topUpSource = f.topUpSource,
                    receiptPath = if (f.type == TxType.EXPENSE) f.receiptName else null,
                )
            }.onSuccess {
                form.update { it.copy(saving = false, savedType = f.type) }
            }.onFailure {
                form.update { it.copy(saving = false, error = R.string.error_amount) }
            }
        }
    }

    companion object {
        const val ARG_TYPE = "type"
        const val ARG_WALLET = "wallet"
        const val ARG_EDIT = "edit"
        const val ARG_CATEGORY = "category"
    }
}
