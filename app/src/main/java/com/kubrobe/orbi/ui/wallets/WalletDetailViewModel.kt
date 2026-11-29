package com.kubrobe.orbi.ui.wallets

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kubrobe.orbi.data.OrbiRepository
import com.kubrobe.orbi.data.db.CategoryEntity
import com.kubrobe.orbi.data.db.TransactionEntity
import com.kubrobe.orbi.data.db.WalletWithBalance
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class WalletDetailState(
    val loaded: Boolean = false,
    /** Null once loaded means the wallet doesn't exist (any more). */
    val wallet: WalletWithBalance? = null,
    val transactions: List<TransactionEntity> = emptyList(),
    val categoriesById: Map<Long, CategoryEntity> = emptyMap(),
)

class WalletDetailViewModel(
    savedStateHandle: SavedStateHandle,
    repository: OrbiRepository,
) : ViewModel() {
    private val walletId: Long = savedStateHandle.get<Long>(ARG_ID) ?: -1L

    val uiState: StateFlow<WalletDetailState> = combine(
        repository.walletsWithBalance,
        repository.allTransactions,
        repository.allCategories,
    ) { wallets, txs, categories ->
        WalletDetailState(
            loaded = true,
            wallet = wallets.firstOrNull { it.wallet.id == walletId },
            transactions = txs.filter { it.walletId == walletId },
            categoriesById = categories.associateBy { it.id },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WalletDetailState())

    companion object {
        const val ARG_ID = "id"
    }
}
