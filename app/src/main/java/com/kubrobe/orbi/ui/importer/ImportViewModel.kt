package com.kubrobe.orbi.ui.importer

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kubrobe.orbi.data.OrbiRepository
import com.kubrobe.orbi.data.capture.CaptureRepository
import com.kubrobe.orbi.data.capture.ImportItem
import com.kubrobe.orbi.data.capture.ImportStatus
import com.kubrobe.orbi.data.db.CategoryEntity
import com.kubrobe.orbi.data.db.WalletWithBalance
import com.kubrobe.orbi.data.importer.PdfWordsReader
import com.kubrobe.orbi.domain.CurrencyCode
import com.kubrobe.orbi.domain.PaymeStatementParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ImportPhase { IDLE, READING, READY, ERROR, SAVING }

data class ImportForm(
    val phase: ImportPhase = ImportPhase.IDLE,
    val items: List<ImportItem> = emptyList(),
    /** Refs of rows that will be added. */
    val selected: Set<String> = emptySet(),
    /** Category changes made on this screen, by row ref. */
    val categoryOverrides: Map<String, Long> = emptyMap(),
    val walletId: Long? = null,
)

data class ImportUiState(
    val form: ImportForm = ImportForm(),
    val wallets: List<WalletWithBalance> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
) {
    fun categoryFor(item: ImportItem): Long? = form.categoryOverrides[item.row.ref] ?: item.categoryId
    val selectedCount: Int get() = form.items.count { it.row.ref in form.selected }
}

class ImportViewModel(
    app: Application,
    private val captures: CaptureRepository,
    repository: OrbiRepository,
) : AndroidViewModel(app) {

    private val form = MutableStateFlow(ImportForm())

    val uiState: StateFlow<ImportUiState> = combine(
        form.asStateFlow(),
        repository.walletsWithBalance,
        repository.activeCategories,
    ) { f, wallets, categories ->
        // Payme statements are in so'm: only UZS wallets can receive them.
        val uzs = wallets.filter { it.wallet.currency == CurrencyCode.UZS }
        val wallet = f.walletId ?: (uzs.firstOrNull { it.wallet.seedKey == "card" } ?: uzs.firstOrNull())?.wallet?.id
        ImportUiState(f.copy(walletId = wallet), uzs, categories)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ImportUiState())

    fun load(uri: Uri) {
        form.value = ImportForm(phase = ImportPhase.READING)
        viewModelScope.launch {
            val items = withContext(Dispatchers.IO) {
                runCatching {
                    val words = PdfWordsReader.read(getApplication(), uri)
                    val result = PaymeStatementParser.parse(words) ?: return@runCatching null
                    captures.prepareImport(result.rows)
                }.getOrNull()
            }
            form.value = if (items.isNullOrEmpty()) {
                ImportForm(phase = ImportPhase.ERROR)
            } else {
                ImportForm(
                    phase = ImportPhase.READY,
                    items = items.sortedByDescending { it.row.dateTime },
                    selected = items.filter { it.status == ImportStatus.NEW }.map { it.row.ref }.toSet(),
                )
            }
        }
    }

    fun toggle(ref: String) = form.update { f ->
        val item = f.items.firstOrNull { it.row.ref == ref } ?: return@update f
        if (item.status == ImportStatus.ALREADY_IN_ORBI) return@update f
        f.copy(selected = if (ref in f.selected) f.selected - ref else f.selected + ref)
    }

    fun setCategory(ref: String, categoryId: Long) = form.update { it.copy(categoryOverrides = it.categoryOverrides + (ref to categoryId)) }

    fun setWallet(id: Long) = form.update { it.copy(walletId = id) }

    fun commit(onDone: (Int) -> Unit) {
        val state = uiState.value
        val walletId = state.form.walletId ?: return
        if (state.form.phase != ImportPhase.READY) return
        val chosen = state.form.items
            .filter { it.row.ref in state.form.selected }
            .map { it.copy(categoryId = state.categoryFor(it)) }
        form.update { it.copy(phase = ImportPhase.SAVING) }
        viewModelScope.launch {
            val added = runCatching { captures.commitImport(chosen, walletId) }.getOrDefault(-1)
            if (added < 0) {
                form.update { it.copy(phase = ImportPhase.READY) }
            } else {
                form.value = ImportForm()
                onDone(added)
            }
        }
    }
}
