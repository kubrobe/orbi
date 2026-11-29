package com.kubrobe.orbi.ui.recurring

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kubrobe.orbi.data.OrbiRepository
import com.kubrobe.orbi.data.db.CategoryEntity
import com.kubrobe.orbi.data.db.DueWithRecurring
import com.kubrobe.orbi.data.db.RecurringEntity
import com.kubrobe.orbi.data.db.TxType
import com.kubrobe.orbi.data.db.WalletEntity
import com.kubrobe.orbi.data.recurring.RecurringRepository
import com.kubrobe.orbi.domain.Occurrence
import com.kubrobe.orbi.domain.RecurFrequency
import com.kubrobe.orbi.domain.Recurrence
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class RecurringRow(val item: RecurringEntity, val next: Occurrence?)

data class RecurringUiState(
    val loaded: Boolean = false,
    val rows: List<RecurringRow> = emptyList(),
    val due: List<DueWithRecurring> = emptyList(),
    val wallets: List<WalletEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val walletsById: Map<Long, WalletEntity> = emptyMap(),
    val categoriesById: Map<Long, CategoryEntity> = emptyMap(),
)

/** Values from the editor; the repository validates them again. */
data class RecurringDraft(
    val id: Long?,
    val title: String,
    val walletId: Long,
    val categoryId: Long?,
    val type: TxType,
    val amountMinor: Long,
    val frequency: RecurFrequency,
    val start: LocalDate,
    val end: LocalDate?,
    val autoAdd: Boolean,
)

class RecurringViewModel(
    private val recurring: RecurringRepository,
    repository: OrbiRepository,
) : ViewModel() {

    val uiState: StateFlow<RecurringUiState> = combine(
        recurring.all,
        recurring.due,
        repository.allWallets,
        repository.activeCategories,
        repository.allCategories,
    ) { items, due, wallets, active, allCategories ->
        RecurringUiState(
            loaded = true,
            rows = items.map { r ->
                RecurringRow(
                    r,
                    Recurrence.next(LocalDate.ofEpochDay(r.startEpochDay), r.frequency, r.endEpochDay?.let(LocalDate::ofEpochDay), r.nextIndex),
                )
            }.sortedWith(compareBy(nullsLast<LocalDate>()) { it.next?.date }),
            due = due,
            wallets = wallets.filter { !it.archived },
            categories = active,
            walletsById = wallets.associateBy { it.id },
            categoriesById = allCategories.associateBy { it.id },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RecurringUiState())

    /** @param onResult true when saved; false when the repository rejected the values. */
    fun save(d: RecurringDraft, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = try {
                recurring.save(d.id, d.title, d.walletId, d.categoryId, d.type, d.amountMinor, d.frequency, d.start, d.end, d.autoAdd)
                true
            } catch (e: IllegalArgumentException) {
                false
            }
            onResult(ok)
            // A payment starting today should be handled right away, not at the next background run.
            if (ok) runCatchUp()
        }
    }

    fun delete(id: Long) {
        viewModelScope.launch { recurring.delete(id) }
    }

    fun confirm(dueId: Long, amountMinor: Long, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = try {
                recurring.confirmDue(dueId, amountMinor)
            } catch (e: IllegalArgumentException) {
                false
            }
            onResult(ok)
        }
    }

    fun skip(dueId: Long) {
        viewModelScope.launch { recurring.skipDue(dueId) }
    }

    private suspend fun runCatchUp() {
        try {
            recurring.processDue()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // The background job will try again.
        }
    }

}
