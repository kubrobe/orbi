package com.kubrobe.orbi.data.goals

import androidx.room.withTransaction
import com.kubrobe.orbi.data.db.GoalEntity
import com.kubrobe.orbi.data.db.GoalMoveEntity
import com.kubrobe.orbi.data.db.GoalWithSaved
import com.kubrobe.orbi.data.db.OrbiDatabase
import com.kubrobe.orbi.data.db.WalletShare
import com.kubrobe.orbi.domain.CurrencyCode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate

/**
 * Savings goals. Money "moves" from a wallet into a goal: the wallet's balance goes down (it's
 * no longer spendable) but nothing counts as spending, so the budget is unaffected.
 * A goal linked to a wallet takes no deposits: its progress is that wallet's balance.
 * Every rule is checked here, inside one transaction, not only in the UI.
 */
class GoalRepository(private val db: OrbiDatabase) {
    private val dao = db.goalDao()
    private val mutex = Mutex()

    val goals: Flow<List<GoalWithSaved>> = dao.observeWithSaved()

    suspend fun save(
        id: Long?,
        name: String,
        targetMinor: Long,
        currency: CurrencyCode,
        deadline: LocalDate?,
        iconKey: String,
        colorIndex: Int,
        walletId: Long? = null,
        today: LocalDate = LocalDate.now(),
    ) = mutex.withLock {
        val cleanName = name.trim().take(MAX_NAME_LENGTH)
        require(cleanName.isNotEmpty()) { "name required" }
        require(targetMinor > 0) { "target must be positive" }
        require(iconKey in ICON_KEYS) { "unknown icon" }
        require(colorIndex in 0 until COLOR_COUNT) { "unknown colour" }
        val existing = id?.let { requireNotNull(dao.getById(it)) { "unknown goal" } }
        if (walletId != null) {
            val wallet = requireNotNull(db.walletDao().getById(walletId)) { "unknown wallet" }
            require(wallet.currency == currency) { "currency mismatch" }
            if (walletId != existing?.walletId) {
                require(!wallet.archived) { "wallet is archived" }
                // Money already deposited by hand would be lost from the ring, so linking needs an empty goal.
                require(existing == null || dao.moveCount(existing.id) == 0) { "goal has deposits" }
            }
        }
        // A new or changed deadline can't be in the past.
        if (deadline != null && deadline.toEpochDay() != existing?.deadlineEpochDay) {
            require(!deadline.isBefore(today)) { "deadline in the past" }
        }
        if (existing == null) {
            dao.insert(
                GoalEntity(
                    name = cleanName,
                    targetMinor = targetMinor,
                    currency = currency,
                    deadlineEpochDay = deadline?.toEpochDay(),
                    iconKey = iconKey,
                    colorIndex = colorIndex,
                    createdAt = System.currentTimeMillis(),
                    walletId = walletId,
                )
            )
        } else {
            // Money already saved is in the old currency, so the currency is locked once used.
            if (existing.currency != currency) require(dao.moveCount(existing.id) == 0) { "currency locked" }
            dao.update(
                existing.copy(
                    name = cleanName,
                    targetMinor = targetMinor,
                    currency = currency,
                    deadlineEpochDay = deadline?.toEpochDay(),
                    iconKey = iconKey,
                    colorIndex = colorIndex,
                    walletId = walletId,
                )
            )
        }
        Unit
    }

    /** Puts money from [walletId] into the goal. Only from a wallet in the goal's currency, and only what the wallet has. */
    suspend fun addMoney(goalId: Long, walletId: Long, amountMinor: Long) = mutex.withLock {
        require(amountMinor > 0) { "amount must be positive" }
        db.withTransaction {
            val goal = requireNotNull(dao.getById(goalId)) { "unknown goal" }
            require(goal.walletId == null) { "goal follows a wallet" }
            val wallet = requireNotNull(db.walletDao().getById(walletId)) { "unknown wallet" }
            require(!wallet.archived) { "wallet is archived" }
            require(wallet.currency == goal.currency) { "currency mismatch" }
            val balance = db.walletDao().balanceOf(walletId) ?: 0L
            require(amountMinor <= balance) { "not enough in wallet" }
            dao.insertMove(GoalMoveEntity(goalId = goalId, walletId = walletId, amountMinor = amountMinor, occurredAt = System.currentTimeMillis()))
        }
    }

    /** Takes money back out to [walletId]: only up to what this goal holds from that wallet. */
    suspend fun withdraw(goalId: Long, walletId: Long, amountMinor: Long) = mutex.withLock {
        require(amountMinor > 0) { "amount must be positive" }
        db.withTransaction {
            val goal = requireNotNull(dao.getById(goalId)) { "unknown goal" }
            require(goal.walletId == null) { "goal follows a wallet" }
            val fromWallet = dao.savedFromWallet(goalId, walletId)
            require(amountMinor <= fromWallet) { "more than saved from this wallet" }
            dao.insertMove(GoalMoveEntity(goalId = goalId, walletId = walletId, amountMinor = -amountMinor, occurredAt = System.currentTimeMillis()))
        }
    }

    /** Which wallets the goal's money came from (for "take out"). */
    suspend fun sharesOf(goalId: Long): List<WalletShare> = dao.perWallet(goalId)

    /** Deleting a goal returns its money to the wallets it came from (its moves are removed). */
    suspend fun delete(goalId: Long) = mutex.withLock { dao.deleteById(goalId) }

    companion object {
        const val MAX_NAME_LENGTH = 40
        const val COLOR_COUNT = 12
        /** Allowed goal icons (the UI maps them to vector icons). */
        val ICON_KEYS = listOf("savings", "laptop", "flight", "school", "home", "gift", "phone", "car")
    }
}
