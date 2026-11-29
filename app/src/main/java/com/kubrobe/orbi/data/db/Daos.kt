package com.kubrobe.orbi.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface WalletDao {
    @Query(
        """
        SELECT w.*, w.initialBalanceMinor + COALESCE((
            SELECT SUM(CASE WHEN t.type = 'TOP_UP' THEN t.amountMinor ELSE -t.amountMinor END)
            FROM transactions t WHERE t.walletId = w.id AND t.occurredAt >= w.initialBalanceAt
        ), 0) - COALESCE((
            SELECT SUM(m.amountMinor) FROM goal_moves m
            WHERE m.walletId = w.id AND m.occurredAt >= w.initialBalanceAt
        ), 0) - COALESCE((
            SELECT SUM(x.fromAmountMinor) FROM transfers x
            WHERE x.fromWalletId = w.id AND x.occurredAt >= w.initialBalanceAt
        ), 0) + COALESCE((
            SELECT SUM(x.toAmountMinor) FROM transfers x
            WHERE x.toWalletId = w.id AND x.occurredAt >= w.initialBalanceAt
        ), 0) AS balanceMinor
        FROM wallets w
        WHERE w.archived = 0
        ORDER BY w.sortOrder, w.id
        """
    )
    fun observeActiveWithBalance(): Flow<List<WalletWithBalance>>

    @Query("SELECT * FROM wallets ORDER BY sortOrder, id")
    fun observeAll(): Flow<List<WalletEntity>>

    @Query("SELECT * FROM wallets WHERE id = :id")
    suspend fun getById(id: Long): WalletEntity?

    /** Same formula as [observeActiveWithBalance], for one wallet (validating goal moves). */
    @Query(
        """
        SELECT w.initialBalanceMinor + COALESCE((
            SELECT SUM(CASE WHEN t.type = 'TOP_UP' THEN t.amountMinor ELSE -t.amountMinor END)
            FROM transactions t WHERE t.walletId = w.id AND t.occurredAt >= w.initialBalanceAt
        ), 0) - COALESCE((
            SELECT SUM(m.amountMinor) FROM goal_moves m
            WHERE m.walletId = w.id AND m.occurredAt >= w.initialBalanceAt
        ), 0) - COALESCE((
            SELECT SUM(x.fromAmountMinor) FROM transfers x
            WHERE x.fromWalletId = w.id AND x.occurredAt >= w.initialBalanceAt
        ), 0) + COALESCE((
            SELECT SUM(x.toAmountMinor) FROM transfers x
            WHERE x.toWalletId = w.id AND x.occurredAt >= w.initialBalanceAt
        ), 0)
        FROM wallets w WHERE w.id = :id
        """
    )
    suspend fun balanceOf(id: Long): Long?

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM wallets")
    suspend fun nextSortOrder(): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(wallet: WalletEntity): Long

    @Update
    suspend fun update(wallet: WalletEntity)
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories WHERE archived = 0 ORDER BY sortOrder, id")
    fun observeActive(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY sortOrder, id")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY sortOrder, id")
    suspend fun all(): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun getById(id: Long): CategoryEntity?
}

@Dao
interface TransactionDao {
    @Update
    suspend fun update(tx: TransactionEntity)

    @Query("SELECT * FROM transactions ORDER BY occurredAt DESC, id DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY occurredAt DESC, id DESC")
    fun observeAll(): Flow<List<TransactionEntity>>

    @Query(
        """
        SELECT * FROM transactions
        WHERE type = 'EXPENSE' AND occurredAt >= :fromInclusive AND occurredAt < :toExclusive
        """
    )
    fun observeExpensesBetween(fromInclusive: Long, toExclusive: Long): Flow<List<TransactionEntity>>

    @Query("SELECT createdAt FROM transactions WHERE createdAt >= :fromInclusive")
    fun observeCreatedSince(fromInclusive: Long): Flow<List<Long>>

    @Query("SELECT COUNT(*) FROM transactions")
    fun observeCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM transactions WHERE walletId = :walletId")
    suspend fun countForWallet(walletId: Long): Int

    @Query("SELECT walletId FROM transactions GROUP BY walletId")
    fun observeWalletIdsWithTransactions(): Flow<List<Long>>

    /** Candidates for "is this payment already in Orbi?" checks. */
    @Query(
        """
        SELECT * FROM transactions
        WHERE type = :type AND amountMinor = :amountMinor AND currency = :currency
          AND occurredAt >= :fromInclusive AND occurredAt < :toExclusive
        """
    )
    suspend fun findSimilar(type: String, amountMinor: Long, currency: String, fromInclusive: Long, toExclusive: Long): List<TransactionEntity>

    @Query("SELECT receiptPath FROM transactions WHERE receiptPath IS NOT NULL")
    suspend fun receiptNames(): List<String>

    @Query("SELECT COUNT(*) FROM transactions WHERE externalRef = :ref")
    suspend fun countWithRef(ref: String): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(tx: TransactionEntity): Long

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getById(id: Long): TransactionEntity?

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: Long): Int
}

@Dao
interface CaptureDao {
    /** Returns -1 when a capture with the same ref already exists (duplicate notification). */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(capture: CaptureEntity): Long

    @Query("SELECT * FROM captures WHERE status = 'PENDING' ORDER BY occurredAt DESC")
    fun observePending(): Flow<List<CaptureEntity>>

    @Query("SELECT COUNT(*) FROM captures WHERE status = 'PENDING'")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT * FROM captures WHERE id = :id")
    suspend fun getById(id: Long): CaptureEntity?

    @Query("UPDATE captures SET status = :status, transactionId = :transactionId WHERE id = :id")
    suspend fun setStatus(id: Long, status: String, transactionId: Long?)

    @Query(
        """
        SELECT COUNT(*) FROM captures
        WHERE sourcePackage = :pkg AND amountMinor = :amountMinor AND text = :text AND occurredAt >= :since
        """
    )
    suspend fun countRecentSame(pkg: String, amountMinor: Long, text: String, since: Long): Int

    @Query("SELECT * FROM capture_rules")
    fun observeRules(): Flow<List<CaptureRuleEntity>>

    @Query("SELECT * FROM capture_rules")
    suspend fun rules(): List<CaptureRuleEntity>

    @Query("SELECT * FROM capture_rules WHERE matchKey = :key")
    suspend fun ruleFor(key: String): CaptureRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRule(rule: CaptureRuleEntity)
}

/** A due reminder with its recurring payment, for the review list. */
data class DueWithRecurring(
    @androidx.room.Embedded(prefix = "due_") val due: RecurringDueEntity,
    @androidx.room.Embedded val recurring: RecurringEntity,
)

@Dao
interface RecurringDao {
    @Query("SELECT * FROM recurring ORDER BY title COLLATE NOCASE, id")
    fun observeAll(): Flow<List<RecurringEntity>>

    @Query("SELECT * FROM recurring")
    suspend fun all(): List<RecurringEntity>

    @Query("SELECT * FROM recurring WHERE id = :id")
    suspend fun getById(id: Long): RecurringEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(item: RecurringEntity): Long

    @Update
    suspend fun update(item: RecurringEntity)

    @Query("DELETE FROM recurring WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE recurring SET nextIndex = :nextIndex WHERE id = :id")
    suspend fun setNextIndex(id: Long, nextIndex: Int)

    /** Returns -1 when this reminder already exists (the check ran twice). */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDue(due: RecurringDueEntity): Long

    @Query(
        """
        SELECT d.id AS due_id, d.recurringId AS due_recurringId, d.dueEpochDay AS due_dueEpochDay, r.*
        FROM recurring_due d JOIN recurring r ON r.id = d.recurringId
        ORDER BY d.dueEpochDay, d.id
        """
    )
    fun observeDue(): Flow<List<DueWithRecurring>>

    @Query("SELECT COUNT(*) FROM recurring_due")
    fun observeDueCount(): Flow<Int>

    @Query("SELECT * FROM recurring_due WHERE id = :id")
    suspend fun getDue(id: Long): RecurringDueEntity?

    @Query("DELETE FROM recurring_due WHERE id = :id")
    suspend fun deleteDue(id: Long)
}

@Dao
interface GoalDao {
    @Query(
        """
        SELECT g.*, COALESCE((SELECT SUM(m.amountMinor) FROM goal_moves m WHERE m.goalId = g.id), 0) AS savedMinor
        FROM goals g ORDER BY g.createdAt, g.id
        """
    )
    fun observeWithSaved(): Flow<List<GoalWithSaved>>

    @Query("SELECT * FROM goals WHERE id = :id")
    suspend fun getById(id: Long): GoalEntity?

    @Query("SELECT COALESCE(SUM(amountMinor), 0) FROM goal_moves WHERE goalId = :goalId")
    suspend fun savedIn(goalId: Long): Long

    /** What this goal holds from one wallet (money can only go back where it came from). */
    @Query("SELECT COALESCE(SUM(amountMinor), 0) FROM goal_moves WHERE goalId = :goalId AND walletId = :walletId")
    suspend fun savedFromWallet(goalId: Long, walletId: Long): Long

    @Query("SELECT COUNT(*) FROM goal_moves WHERE goalId = :goalId")
    suspend fun moveCount(goalId: Long): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(goal: GoalEntity): Long

    @Update
    suspend fun update(goal: GoalEntity)

    @Query("DELETE FROM goals WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertMove(move: GoalMoveEntity): Long

    @Query("SELECT walletId, SUM(amountMinor) AS amountMinor FROM goal_moves WHERE goalId = :goalId GROUP BY walletId HAVING SUM(amountMinor) > 0")
    suspend fun perWallet(goalId: Long): List<WalletShare>
}

data class WalletShare(val walletId: Long, val amountMinor: Long)

@Dao
interface CategoryBudgetDao {
    @Query("SELECT * FROM category_budgets")
    fun observeAll(): Flow<List<CategoryBudgetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(budget: CategoryBudgetEntity)

    @Query("DELETE FROM category_budgets WHERE categoryId = :categoryId")
    suspend fun delete(categoryId: Long)

    @Query("SELECT * FROM category_budgets WHERE categoryId = :categoryId")
    suspend fun get(categoryId: Long): CategoryBudgetEntity?
}

@Dao
interface TransferDao {
    @Query("SELECT * FROM transfers ORDER BY occurredAt DESC, id DESC")
    fun observeAll(): Flow<List<TransferEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(transfer: TransferEntity): Long

    @Query("SELECT COUNT(*) FROM transfers WHERE fromWalletId = :walletId OR toWalletId = :walletId")
    suspend fun countForWallet(walletId: Long): Int

    @Query("SELECT * FROM transfers WHERE id = :id")
    suspend fun getById(id: Long): TransferEntity?

    @Query("DELETE FROM transfers WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface DebtDao {
    @Query("SELECT * FROM debts ORDER BY (paidMinor >= amountMinor), COALESCE(dueEpochDay, 9223372036854775807), id DESC")
    fun observeAll(): Flow<List<DebtEntity>>

    @Query("SELECT * FROM debts WHERE paidMinor < amountMinor AND dueEpochDay IS NOT NULL AND dueEpochDay <= :epochDay")
    suspend fun dueOnOrBefore(epochDay: Long): List<DebtEntity>

    @Query("SELECT * FROM debts WHERE id = :id")
    suspend fun getById(id: Long): DebtEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(debt: DebtEntity): Long

    @Update
    suspend fun update(debt: DebtEntity)

    @Query("DELETE FROM debts WHERE id = :id")
    suspend fun deleteById(id: Long)
}
