package com.kubrobe.orbi.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kubrobe.orbi.data.OrbiRepository
import com.kubrobe.orbi.data.OverviewMath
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
import com.kubrobe.orbi.ui.goals.withWalletProgress
import com.kubrobe.orbi.domain.BudgetMath
import com.kubrobe.orbi.domain.BudgetSummary
import com.kubrobe.orbi.domain.CurrencyCode
import com.kubrobe.orbi.domain.InsightMath
import com.kubrobe.orbi.domain.MonthEnd
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.kubrobe.orbi.domain.WeeklyInsights
import com.kubrobe.orbi.domain.RateTable
import com.kubrobe.orbi.domain.sumInto
import com.kubrobe.orbi.ui.components.startMillis
import com.kubrobe.orbi.domain.Streak
import com.kubrobe.orbi.domain.StreakMath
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
    val goals: StateFlow<HomeGoals> = combine(goalRepository.goals, settings.settings, rates.rates, repository.walletsWithBalance) { g, s, r, w ->
        val today = LocalDate.now()
        // Money of a wallet-linked goal is still in that wallet's balance, so only manual goals are "set aside".
        val inGoals = r.sumInto(s.mainCurrency, g.filter { it.goal.walletId == null }.map { it.savedMinor.coerceAtLeast(0) to it.goal.currency })
        HomeGoals(loaded = true, items = g.withWalletProgress(w).map { it.toItem(today) }, savedMain = inGoals.total)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeGoals())

    /** Days in a row with something logged. Looks back a year, which is far more than any streak shown. */
    val streak: StateFlow<Streak> = repository.addedSince(LocalDate.now().minusDays(365).startMillis())
        .map { times ->
            val zone = java.time.ZoneId.systemDefault()
            val days = times.map { java.time.Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }.toSet()
            StreakMath.compute(days, LocalDate.now())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Streak(0, 0, false))

    /** This week against last week (rolling 7 days), for the insight card. Null until there is something to compare. */
    val insights: StateFlow<WeeklyInsights?> = combine(
        settings.settings.map { it.mainCurrency }.distinctUntilChanged(),
        rates.rates,
        repository.expensesBetween(
            LocalDate.now().minusDays(13).startMillis(),
            LocalDate.now().plusDays(1).startMillis(),
        ),
    ) { main, r, expenses -> InsightMath.weekly(expenses, r, main, LocalDate.now()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /**
     * Start day (epoch day) of the last finished budget month if it ended under budget and hasn't been
     * celebrated yet; null otherwise. Needs rates for every amount, so it stays quiet rather than guess.
     */
    val monthWin: StateFlow<Long?> = settings.settings
        .map { it.budgetStartDay }
        .distinctUntilChanged()
        .flatMapLatest { startDay ->
            val previous = BudgetMath.periodFor(LocalDate.now(), startDay).shifted(-1)
            combine(
                repository.expensesBetween(previous.start.startMillis(), previous.endExclusive.startMillis()),
                settings.settings,
                rates.rates,
            ) { expenses, s, r ->
                val converted = expenses.map { r.convert(it.amountMinor, it.currency, s.budgetCurrency) }
                val day = previous.start.toEpochDay()
                if (converted.any { it == null } || day == s.celebratedPeriodEpochDay) {
                    null
                } else if (MonthEnd.finishedUnderBudget(converted.sumOf { it ?: 0L }, s.budgetMinor)) {
                    day
                } else {
                    null
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun dismissMonthWin(epochDay: Long) {
        viewModelScope.launch { settings.markPeriodCelebrated(epochDay) }
    }

    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    /** Pull to refresh: fetches today's rates now. Stays visible for a moment so the orbit is seen. */
    fun refresh() {
        if (_refreshing.value) return
        viewModelScope.launch {
            _refreshing.value = true
            rates.refreshIfStale(force = true)
            delay(700)
            _refreshing.value = false
        }
    }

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
        val o = OverviewMath.compute(l.wallets, expenses, s, r, LocalDate.now())
        val allZero = l.wallets.all { it.wallet.initialBalanceMinor == 0L }
        return HomeUiState(
            loaded = true,
            mainCurrency = s.mainCurrency,
            wallets = l.wallets,
            totalMain = o.totalMain,
            perCurrency = l.wallets.groupBy { it.wallet.currency }.mapValues { (_, v) -> v.sumOf { it.balanceMinor } },
            spentTodayMain = o.spentTodayMain,
            budget = o.budget,
            missingRates = o.missingRates,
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
