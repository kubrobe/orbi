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
