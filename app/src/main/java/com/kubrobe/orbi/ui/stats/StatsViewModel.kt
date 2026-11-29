package com.kubrobe.orbi.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kubrobe.orbi.data.OrbiRepository
import com.kubrobe.orbi.data.db.CategoryEntity
import com.kubrobe.orbi.data.prefs.SettingsStore
import com.kubrobe.orbi.data.rates.RatesRepository
import com.kubrobe.orbi.domain.BudgetMath
import com.kubrobe.orbi.domain.BudgetPeriod
import com.kubrobe.orbi.domain.CurrencyCode
import com.kubrobe.orbi.ui.components.epochToLocalDate
import com.kubrobe.orbi.ui.components.startMillis
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.LocalDate

data class CategorySlice(val category: CategoryEntity?, val amount: Long, val share: Float, val isRest: Boolean = false)

data class DayBar(val date: LocalDate, val amount: Long)

data class StatsUiState(
    val loaded: Boolean = false,
    val currency: CurrencyCode = CurrencyCode.UZS,
    val period: BudgetPeriod = BudgetMath.periodFor(LocalDate.now(), 1),
    val isCurrentPeriod: Boolean = true,
    val total: Long = 0L,
    /** Largest first. Small categories are merged into one "everything else" slice for the donut. */
    val slices: List<CategorySlice> = emptyList(),
    /** Full list for the table under the chart (also the accessible version of the chart). */
    val allCategories: List<CategorySlice> = emptyList(),
    val days: List<DayBar> = emptyList(),
    /** Budget ÷ days in the period, in [currency]. Null when no budget. */
    val dailyLimit: Long? = null,
    val budget: Long? = null,
    val missingRates: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
class StatsViewModel(
    private val repository: OrbiRepository,
    private val settings: SettingsStore,
    private val rates: RatesRepository,
) : ViewModel() {

    /** 0 = current budget month, -1 = previous, ... Never positive (no future periods). */
    private val offset = MutableStateFlow(0)

    private val periodFlow = combine(
        offset,
        settings.settings.map { it.budgetStartDay }.distinctUntilChanged(),
    ) { o, startDay -> BudgetMath.periodFor(LocalDate.now(), startDay).shifted(o.toLong()) }
        .distinctUntilChanged()

    private val expenses = periodFlow.flatMapLatest { p ->
        repository.expensesBetween(p.start.startMillis(), p.endExclusive.startMillis()).map { p to it }
    }

    val uiState: StateFlow<StatsUiState> = combine(
        expenses,
        repository.allCategories,
        settings.settings,
        rates.rates,
        offset,
    ) { (period, txs), categories, s, r, o ->
        val main = s.mainCurrency
        var missing = false
        // Convert every expense once into the main currency.
        val converted = txs.mapNotNull { tx ->
            val amount = r.convert(tx.amountMinor, tx.currency, main)
            if (amount == null) { missing = true; null } else Triple(tx, amount, epochToLocalDate(tx.occurredAt))
        }
        val total = converted.sumOf { it.second }
        val byId = categories.associateBy { it.id }
        val all = converted.groupBy { it.first.categoryId }
            .map { (id, rows) ->
                val amount = rows.sumOf { it.second }
                CategorySlice(id?.let(byId::get), amount, if (total == 0L) 0f else amount.toFloat() / total)
            }
            .sortedByDescending { it.amount }
        val slices = if (all.size <= MAX_SLICES) all else {
            val top = all.take(MAX_SLICES - 1)
            val rest = all.drop(MAX_SLICES - 1).sumOf { it.amount }
            top + CategorySlice(null, rest, if (total == 0L) 0f else rest.toFloat() / total, isRest = true)
        }
        val perDay = converted.groupBy { it.third }.mapValues { (_, v) -> v.sumOf { it.second } }
        val budget = if (s.hasBudget) r.convert(s.budgetMinor, s.budgetCurrency, main) else null
        StatsUiState(
            loaded = true,
            currency = main,
            period = period,
            isCurrentPeriod = o == 0,
            total = total,
            slices = slices,
            allCategories = all,
            days = period.days().map { DayBar(it, perDay[it] ?: 0L) },
            dailyLimit = budget?.let { it / period.totalDays },
            budget = budget,
            missingRates = missing || (s.hasBudget && budget == null),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsUiState())

    fun previous() = offset.update { (it - 1).coerceAtLeast(-MAX_MONTHS_BACK) }
    fun next() = offset.update { (it + 1).coerceAtMost(0) }

    companion object {
        /** Donut shows at most 5 slices (a 6th "everything else"), per the no-pie-overuse rule. */
        const val MAX_SLICES = 6
        const val MAX_MONTHS_BACK = 36
    }
}
