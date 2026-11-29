package com.kubrobe.orbi.data.planning

import androidx.room.withTransaction
import com.kubrobe.orbi.data.OrbiRepository
import com.kubrobe.orbi.data.db.OrbiDatabase
import com.kubrobe.orbi.data.db.TransferEntity
import com.kubrobe.orbi.domain.RateTable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Moves money between two of the user's own wallets. Not spending: it never touches budgets or stats.
 * Balances are checked inside one transaction so two quick taps can't overdraw a wallet.
 */
class TransferRepository(private val db: OrbiDatabase) {
    private val mutex = Mutex()

    val transfers: Flow<List<TransferEntity>> = db.transferDao().observeAll()

    /**
     * @param toAmountMinor what arrives; null = same amount (same currency) or converted at today's rate.
     */
    suspend fun transfer(
        fromWalletId: Long,
        toWalletId: Long,
        fromAmountMinor: Long,
        toAmountMinor: Long?,
        rates: RateTable,
        note: String?,
        occurredAt: Long,
    ): Long = mutex.withLock {
        db.withTransaction {
            require(fromWalletId != toWalletId) { "same wallet" }
            require(fromAmountMinor > 0) { "amount must be positive" }
            val from = requireNotNull(db.walletDao().getById(fromWalletId)) { "unknown wallet" }
            val to = requireNotNull(db.walletDao().getById(toWalletId)) { "unknown wallet" }
            require(!from.archived && !to.archived) { "wallet is archived" }
            val arriving = when {
                toAmountMinor != null -> toAmountMinor
                from.currency == to.currency -> fromAmountMinor
                else -> requireNotNull(rates.convert(fromAmountMinor, from.currency, to.currency)) { "no rate" }
            }
            require(arriving > 0) { "arriving amount must be positive" }
            if (from.currency == to.currency) require(arriving == fromAmountMinor) { "same-currency transfer keeps the amount" }
            val balance = db.walletDao().balanceOf(fromWalletId) ?: 0L
            require(fromAmountMinor <= balance) { "not enough money" }
            db.transferDao().insert(
                TransferEntity(
                    fromWalletId = fromWalletId,
                    toWalletId = toWalletId,
                    fromAmountMinor = fromAmountMinor,
                    toAmountMinor = arriving,
                    note = note?.trim()?.take(OrbiRepository.MAX_NOTE_LENGTH)?.ifEmpty { null },
                    occurredAt = occurredAt,
                    createdAt = System.currentTimeMillis(),
                )
            )
        }
    }

    /** Deletes and returns the row so the UI can offer Undo. */
    suspend fun delete(id: Long): TransferEntity? {
        val existing = db.transferDao().getById(id) ?: return null
        db.transferDao().deleteById(id)
        return existing
    }

    suspend fun restore(transfer: TransferEntity) {
        db.transferDao().insert(transfer)
    }
}
