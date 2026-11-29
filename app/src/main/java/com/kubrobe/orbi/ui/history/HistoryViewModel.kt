package com.kubrobe.orbi.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kubrobe.orbi.data.OrbiRepository
import com.kubrobe.orbi.data.db.CategoryEntity
import com.kubrobe.orbi.data.db.TransactionEntity
import com.kubrobe.orbi.data.db.TxType
import com.kubrobe.orbi.data.db.WalletEntity
import com.kubrobe.orbi.domain.CurrencyCode
import com.kubrobe.orbi.ui.components.epochToLocalDate
import com.kubrobe.orbi.domain.HistoryFilter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class DayGroup(
    val date: LocalDate,
    val items: List<TransactionEntity>,
    /** Net change per currency for the day (top-ups minus expenses). */
    val net: Map<CurrencyCode, Long>,
)

/** Same day with a subset of [items]; the net is recomputed so it always matches what is shown. */
fun DayGroup.withItems(items: List<TransactionEntity>): DayGroup = copy(
    items = items,
    net = items.groupBy { it.currency }.mapValues { (_, list) ->
        list.sumOf { if (it.type == TxType.TOP_UP) it.amountMinor else -it.amountMinor }
    },
)

data class HistoryUiState(
    val loaded: Boolean = false,
    val days: List<DayGroup> = emptyList(),
    val categoriesById: Map<Long, CategoryEntity> = emptyMap(),
    val walletsById: Map<Long, WalletEntity> = emptyMap(),
)

class HistoryViewModel(
    private val repository: OrbiRepository,
    private val receipts: com.kubrobe.orbi.data.receipts.ReceiptStore,
) : ViewModel() {

    private val _filter = MutableStateFlow(HistoryFilter())
    val filter: StateFlow<HistoryFilter> = _filter.asStateFlow()

    fun updateFilter(change: (HistoryFilter) -> HistoryFilter) = _filter.update(change)
    fun clearFilter() { _filter.value = HistoryFilter() }

    suspend fun loadReceipt(name: String): android.graphics.Bitmap? = receipts.load(name)


    val uiState: StateFlow<HistoryUiState> = combine(
        repository.allTransactions,
        repository.allCategories,
        repository.allWallets,
    ) { txs, categories, wallets ->
        // txs arrive newest-first and groupBy keeps order, so days are already newest-first.
        val days = txs.groupBy { epochToLocalDate(it.occurredAt) }
            .map { (date, items) ->
                DayGroup(
                    date = date,
                    items = items,
                    net = items.groupBy { it.currency }.mapValues { (_, list) ->
                        list.sumOf { if (it.type == TxType.TOP_UP) it.amountMinor else -it.amountMinor }
                    },
                )
            }
        HistoryUiState(
            loaded = true,
            days = days,
            categoriesById = categories.associateBy { it.id },
            walletsById = wallets.associateBy { it.id },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUiState())

    /** Deletes and hands the removed row to [onDeleted] so the screen can offer Undo. */
    fun delete(id: Long, onDeleted: (TransactionEntity) -> Unit) {
        viewModelScope.launch {
            repository.deleteTransaction(id)?.let(onDeleted)
        }
    }

    fun restore(tx: TransactionEntity) {
        viewModelScope.launch { repository.restoreTransaction(tx) }
    }
}
