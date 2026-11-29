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
            FROM transactions t WHERE t.walletId = w.id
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

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(tx: TransactionEntity): Long

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getById(id: Long): TransactionEntity?

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: Long): Int
}
