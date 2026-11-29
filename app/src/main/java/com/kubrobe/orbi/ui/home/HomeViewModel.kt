package com.kubrobe.orbi.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kubrobe.orbi.data.OrbiRepository
import com.kubrobe.orbi.data.capture.CaptureRepository
import com.kubrobe.orbi.data.capture.CaptureSettings
import com.kubrobe.orbi.data.db.CategoryEntity
import com.kubrobe.orbi.data.db.TransactionEntity
import com.kubrobe.orbi.data.db.WalletEntity
import com.kubrobe.orbi.data.db.WalletWithBalance
import com.kubrobe.orbi.data.prefs.AppSettings
import com.kubrobe.orbi.data.prefs.SettingsStore
import com.kubrobe.orbi.data.rates.RatesRepository
import com.kubrobe.orbi.data.recurring.RecurringRepository
import com.kubrobe.orbi.data.goals.GoalRepository
import com.kubrobe.orbi.ui.goals.GoalItem
import com.kubrobe.orbi.ui.goals.toItem
import com.kubrobe.orbi.domain.BudgetMath
import com.kubrobe.orbi.domain.BudgetSummary
import com.kubrobe.orbi.domain.CurrencyCode
import com.kubrobe.orbi.domain.RateTable
import com.kubrobe.orbi.domain.sumInto
import com.kubrobe.orbi.ui.components.epochToLocalDate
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

data class HomeUiState(
    val loaded: Boolean = false,
    val mainCurrency: CurrencyCode = CurrencyCode.UZS,
    val wallets: List<WalletWithBalance> = emptyList(),
    /** All wallets converted into [mainCurrency]. */
    val totalMain: Long = 0L,
    /** Raw balance per currency, shown under the total when you hold more than one currency. */
    val perCurrency: Map<CurrencyCode, Long> = emptyMap(),
    val spentTodayMain: Long = 0L,
    /** Null when no budget is set. */
    val budget: BudgetSummary? = null,
    /** True when some amounts couldn't be converted (no exchange rates downloaded yet). */
    val missingRates: Boolean = false,
    val recent: List<TransactionEntity> = emptyList(),
    val categoriesById: Map<Long, CategoryEntity> = emptyMap(),
    val walletsById: Map<Long, WalletEntity> = emptyMap(),
    val showSetupCard: Boolean = false,
)

data class HomeGoals(
    val loaded: Boolean = false,
    val items: List<GoalItem> = emptyList(),
    /** Money set aside in goals (not part of the wallet balances), in the main currency. */
    val savedMain: Long = 0L,
)

private data class Lists(
    val wallets: List<WalletWithBalance>,
    val recent: List<TransactionEntity>,
    val categories: List<CategoryEntity>,
    val allWallets: List<WalletEntity>,
)

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val repository: OrbiRepository,
    private val settings: SettingsStore,
    private val rates: RatesRepository,
    captures: CaptureRepository,
    private val captureSettings: CaptureSettings,
    recurring: RecurringRepository,
    goalRepository: GoalRepository,
) : ViewModel() {

    /** Savings goals for the Home section, plus everything saved in them in the main currency. */
    val goals: StateFlow<HomeGoals> = combine(goalRepository.goals, settings.settings, rates.rates) { g, s, r ->
        val today = LocalDate.now()
        val inGoals = r.sumInto(s.mainCurrency, g.map { it.savedMinor.coerceAtLeast(0) to it.goal.currency })
        HomeGoals(loaded = true, items = g.map { it.toItem(today) }, savedMain = inGoals.total)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeGoals())

    /** Recurring payments waiting for a tap ("Rent was due — add it?"). */
    val dueCount: StateFlow<Int> =
        recurring.dueCount.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    /** Caught payments waiting for one tap. */
    val pendingCount: StateFlow<Int> =
        captures.pendingCount.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    /** The "Catch payments automatically" card stays until set up or dismissed. */
    val captureIntroDismissed: StateFlow<Boolean> =
        captureSettings.introDismissed.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    fun dismissCaptureIntro() {
        viewModelScope.launch { captureSettings.dismissIntro() }
    }

    private val lists = combine(
        repository.walletsWithBalance,
        repository.recentTransactions(RECENT_LIMIT),
        repository.allCategories,
        repository.allWallets,
    ) { w, r, c, a -> Lists(w, r, c, a) }

    /** Expenses of the current budget month; re-queried when the start day changes. */
    private val periodExpenses = settings.settings
        .map { it.budgetStartDay }
        .distinctUntilChanged()
        .flatMapLatest { startDay ->
            val period = BudgetMath.periodFor(LocalDate.now(), startDay)
            repository.expensesBetween(period.start.startMillis(), period.endExclusive.startMillis())
        }

    val uiState: StateFlow<HomeUiState> = combine(
        lists,
        periodExpenses,
        repository.transactionCount,
        settings.settings,
        rates.rates,
    ) { l, expenses, txCount, s, r -> build(l, expenses, txCount, s, r) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    private fun build(l: Lists, expenses: List<TransactionEntity>, txCount: Int, s: AppSettings, r: RateTable): HomeUiState {
        val today = LocalDate.now()
        val main = s.mainCurrency
        val totals = r.sumInto(main, l.wallets.map { it.balanceMinor to it.wallet.currency })
        val (todayRows, earlierRows) = expenses.partition { epochToLocalDate(it.occurredAt) == today }
        val spentToday = r.sumInto(main, todayRows.map { it.amountMinor to it.currency })
        val spentBefore = r.sumInto(main, earlierRows.map { it.amountMinor to it.currency })
        val budgetMain = if (s.hasBudget) r.convert(s.budgetMinor, s.budgetCurrency, main) else null
        val summary = budgetMain?.let {
            BudgetMath.summary(
                budget = it,
                spentBeforeToday = spentBefore.total,
                spentToday = spentToday.total,
                period = BudgetMath.periodFor(today, s.budgetStartDay),
                today = today,
            )
        }
        val allZero = l.wallets.all { it.wallet.initialBalanceMinor == 0L }
        return HomeUiState(
            loaded = true,
            mainCurrency = main,
            wallets = l.wallets,
            totalMain = totals.total,
            perCurrency = l.wallets.groupBy { it.wallet.currency }.mapValues { (_, v) -> v.sumOf { it.balanceMinor } },
            spentTodayMain = spentToday.total,
            budget = summary,
            missingRates = totals.missingRates || spentToday.missingRates || spentBefore.missingRates ||
                (s.hasBudget && budgetMain == null),
            recent = l.recent,
            categoriesById = l.categories.associateBy { it.id },
            walletsById = l.allWallets.associateBy { it.id },
            showSetupCard = !s.setupCardDismissed && allZero && txCount == 0,
        )
    }

    fun dismissSetupCard() {
        viewModelScope.launch { settings.setSetupCardDismissed(true) }
    }

    /** Called when Home opens; only hits the network if cached rates are old. */
    fun refreshRates() {
        viewModelScope.launch { rates.refreshIfStale() }
    }

    companion object {
        const val RECENT_LIMIT = 5
    }
}
