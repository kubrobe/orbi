package com.kubrobe.orbi.ui.budgets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kubrobe.orbi.data.OrbiRepository
import com.kubrobe.orbi.data.db.CategoryEntity
import com.kubrobe.orbi.data.planning.CategoryBudgetProgress
import com.kubrobe.orbi.data.planning.CategoryBudgetRepository
import com.kubrobe.orbi.data.planning.computeCategoryProgress
import com.kubrobe.orbi.data.prefs.SettingsStore
import com.kubrobe.orbi.data.rates.RatesRepository
import com.kubrobe.orbi.domain.BudgetMath
import com.kubrobe.orbi.domain.CurrencyCode
import com.kubrobe.orbi.ui.components.startMillis
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class BudgetRow(val category: CategoryEntity, val item: CategoryBudgetProgress?)

data class BudgetsUiState(
    val loaded: Boolean = false,
    val rows: List<BudgetRow> = emptyList(),
    val periodStart: LocalDate = LocalDate.now(),
    /** Last day of the budget month (inclusive). */
    val periodEnd: LocalDate = LocalDate.now(),
)

@OptIn(ExperimentalCoroutinesApi::class)
class BudgetsViewModel(
    repository: OrbiRepository,
    private val budgets: CategoryBudgetRepository,
    settings: SettingsStore,
    rates: RatesRepository,
) : ViewModel() {

    val uiState: StateFlow<BudgetsUiState> = settings.settings
        .map { it.budgetStartDay }
        .distinctUntilChanged()
        .flatMapLatest { startDay ->
            val period = BudgetMath.periodFor(LocalDate.now(), startDay)
            combine(
                repository.activeCategories,
                budgets.budgets,
                repository.expensesBetween(period.start.startMillis(), period.endExclusive.startMillis()),
                rates.rates,
            ) { categories, limits, expenses, r ->
                val progress = computeCategoryProgress(limits, expenses, r).associateBy { it.budget.categoryId }
                val rows = categories.map { BudgetRow(it, progress[it.id]) }
                    // Categories with a limit first, the most used on top.
                    .sortedWith(compareBy<BudgetRow> { it.item == null }.thenByDescending { it.item?.progress?.fraction ?: 0f })
                BudgetsUiState(true, rows, period.start, period.endExclusive.minusDays(1))
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BudgetsUiState())

    fun setLimit(categoryId: Long, limitMinor: Long, currency: CurrencyCode, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            onResult(runCatching { budgets.set(categoryId, limitMinor, currency) }.isSuccess)
        }
    }

    fun clear(categoryId: Long) {
        viewModelScope.launch { budgets.clear(categoryId) }
    }
}
