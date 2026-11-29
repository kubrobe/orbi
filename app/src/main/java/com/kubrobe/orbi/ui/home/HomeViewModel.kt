package com.kubrobe.orbi.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kubrobe.orbi.data.OrbiRepository
import com.kubrobe.orbi.data.db.CategoryEntity
import com.kubrobe.orbi.data.db.TransactionEntity
import com.kubrobe.orbi.data.db.WalletEntity
import com.kubrobe.orbi.data.db.WalletWithBalance
import com.kubrobe.orbi.data.prefs.SettingsStore
import com.kubrobe.orbi.domain.CurrencyCode
import com.kubrobe.orbi.ui.components.startMillis
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class HomeUiState(
    val loaded: Boolean = false,
    val wallets: List<WalletWithBalance> = emptyList(),
    /** Total per currency — we don't mix currencies until exchange rates arrive (Day 2). */
    val totals: Map<CurrencyCode, Long> = emptyMap(),
    val spentToday: Map<CurrencyCode, Long> = emptyMap(),
    val recent: List<TransactionEntity> = emptyList(),
    val categoriesById: Map<Long, CategoryEntity> = emptyMap(),
    val walletsById: Map<Long, WalletEntity> = emptyMap(),
    val showSetupCard: Boolean = false,
)

class HomeViewModel(
    private val repository: OrbiRepository,
    private val settings: SettingsStore,
) : ViewModel() {

    private val today = LocalDate.now()

    private val base = combine(
        repository.walletsWithBalance,
        repository.recentTransactions(RECENT_LIMIT),
        repository.allCategories,
        repository.allWallets,
    ) { wallets, recent, categories, allWallets ->
        HomeUiState(
            loaded = true,
            wallets = wallets,
            totals = wallets.groupBy { it.wallet.currency }
                .mapValues { (_, list) -> list.sumOf { it.balanceMinor } },
            recent = recent,
            categoriesById = categories.associateBy { it.id },
            walletsById = allWallets.associateBy { it.id },
        )
    }

    val uiState: StateFlow<HomeUiState> = combine(
        base,
        repository.expensesBetween(today.startMillis(), today.plusDays(1).startMillis()),
        repository.transactionCount,
        settings.settings,
    ) { state, todayExpenses, txCount, appSettings ->
        val allZero = state.wallets.all { it.wallet.initialBalanceMinor == 0L }
        state.copy(
            spentToday = todayExpenses.groupBy { it.currency }
                .mapValues { (_, list) -> list.sumOf { it.amountMinor } },
            showSetupCard = !appSettings.setupCardDismissed && allZero && txCount == 0,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    fun dismissSetupCard() {
        viewModelScope.launch { settings.setSetupCardDismissed(true) }
    }

    companion object {
        const val RECENT_LIMIT = 5
    }
}
