package com.kubrobe.orbi.ui.wallets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kubrobe.orbi.data.OrbiRepository
import com.kubrobe.orbi.data.db.WalletType
import com.kubrobe.orbi.data.db.WalletWithBalance
import com.kubrobe.orbi.domain.CurrencyCode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class WalletsUiState(
    val loaded: Boolean = false,
    val wallets: List<WalletWithBalance> = emptyList(),
    /** Wallets that already have transactions: their currency can no longer change. */
    val currencyLocked: Set<Long> = emptySet(),
)

class WalletsViewModel(private val repository: OrbiRepository) : ViewModel() {

    val uiState: StateFlow<WalletsUiState> = combine(
        repository.walletsWithBalance,
        repository.walletIdsWithTransactions,
    ) { wallets, lockedIds ->
        WalletsUiState(loaded = true, wallets = wallets, currencyLocked = lockedIds.toSet())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WalletsUiState())

    fun save(
        id: Long?,
        name: String,
        type: WalletType,
        currency: CurrencyCode,
        initialBalanceMinor: Long,
        onDone: (Boolean) -> Unit,
    ) {
        viewModelScope.launch {
            val ok = runCatching { repository.saveWallet(id, name, type, currency, initialBalanceMinor) }.isSuccess
            onDone(ok)
        }
    }

    fun archive(id: Long) {
        viewModelScope.launch { repository.archiveWallet(id) }
    }
}
