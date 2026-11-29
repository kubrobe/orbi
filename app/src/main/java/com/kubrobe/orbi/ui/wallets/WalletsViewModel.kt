package com.kubrobe.orbi.ui.wallets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kubrobe.orbi.data.OrbiRepository
import com.kubrobe.orbi.data.db.TransferEntity
import com.kubrobe.orbi.data.db.WalletType
import com.kubrobe.orbi.data.planning.TransferRepository
import com.kubrobe.orbi.data.rates.RatesRepository
import com.kubrobe.orbi.domain.RateTable
import kotlinx.coroutines.flow.first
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
    val transfers: List<TransferEntity> = emptyList(),
    val rates: RateTable = RateTable.EMPTY,
)

class WalletsViewModel(
    private val repository: OrbiRepository,
    private val transfers: TransferRepository,
    private val rates: RatesRepository,
) : ViewModel() {

    val uiState: StateFlow<WalletsUiState> = combine(
        repository.walletsWithBalance,
        repository.walletIdsWithTransactions,
        transfers.transfers,
        rates.rates,
    ) { wallets, lockedIds, moves, r ->
        val inTransfers = moves.flatMap { listOf(it.fromWalletId, it.toWalletId) }
        WalletsUiState(loaded = true, wallets = wallets, currencyLocked = lockedIds.toSet() + inTransfers, transfers = moves, rates = r)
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

    /** [toAmountMinor] null = same amount, or converted at today's CBU rate when the currencies differ. */
    fun transfer(
        fromId: Long,
        toId: Long,
        fromAmountMinor: Long,
        toAmountMinor: Long?,
        onResult: (Boolean) -> Unit,
    ) {
        viewModelScope.launch {
            val r = rates.rates.first()
            val ok = runCatching {
                transfers.transfer(fromId, toId, fromAmountMinor, toAmountMinor, r, null, System.currentTimeMillis())
            }.isSuccess
            onResult(ok)
        }
    }

    fun deleteTransfer(id: Long, onDeleted: (TransferEntity?) -> Unit) {
        viewModelScope.launch { onDeleted(transfers.delete(id)) }
    }

    fun restoreTransfer(transfer: TransferEntity) {
        viewModelScope.launch { transfers.restore(transfer) }
    }
}
