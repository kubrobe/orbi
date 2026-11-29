package com.kubrobe.orbi.data

import com.kubrobe.orbi.data.db.CategoryEntity
import com.kubrobe.orbi.data.receipts.ReceiptStore
import com.kubrobe.orbi.data.db.OrbiDatabase
import com.kubrobe.orbi.data.db.TopUpSource
import com.kubrobe.orbi.data.db.TransactionEntity
import com.kubrobe.orbi.data.db.TxSource
import com.kubrobe.orbi.data.db.TxType
import com.kubrobe.orbi.data.db.WalletEntity
import com.kubrobe.orbi.data.db.WalletType
import com.kubrobe.orbi.data.db.WalletWithBalance
import com.kubrobe.orbi.domain.CurrencyCode
import kotlinx.coroutines.flow.Flow

/** Single entry point for all data. ViewModels never touch DAOs directly. */
class OrbiRepository(private val db: OrbiDatabase) {

    val walletsWithBalance: Flow<List<WalletWithBalance>> = db.walletDao().observeActiveWithBalance()
    val allWallets: Flow<List<WalletEntity>> = db.walletDao().observeAll()
    val activeCategories: Flow<List<CategoryEntity>> = db.categoryDao().observeActive()
    val allCategories: Flow<List<CategoryEntity>> = db.categoryDao().observeAll()
    val allTransactions: Flow<List<TransactionEntity>> = db.transactionDao().observeAll()
    val transactionCount: Flow<Int> = db.transactionDao().observeCount()
    val walletIdsWithTransactions: Flow<List<Long>> = db.transactionDao().observeWalletIdsWithTransactions()

    fun recentTransactions(limit: Int): Flow<List<TransactionEntity>> =
        db.transactionDao().observeRecent(limit)

    /** When each transaction was added (not its date), for the logging streak. */
    fun addedSince(from: Long): Flow<List<Long>> = db.transactionDao().observeCreatedSince(from)

    fun expensesBetween(from: Long, to: Long): Flow<List<TransactionEntity>> =
        db.transactionDao().observeExpensesBetween(from, to)

    /**
     * Adds a manual expense or top-up. Validates inputs here (not only in the UI) so no caller
     * can store a zero, negative or currency-mismatched amount.
     */
    suspend fun addTransaction(
        walletId: Long,
        categoryId: Long?,
        type: TxType,
        amountMinor: Long,
        note: String?,
        occurredAt: Long,
        source: TxSource = TxSource.MANUAL,
        externalRef: String? = null,
        topUpSource: TopUpSource? = null,
        receiptPath: String? = null,
    ): Long {
        require(amountMinor > 0) { "amount must be positive" }
        val wallet = requireNotNull(db.walletDao().getById(walletId)) { "unknown wallet" }
        require(!wallet.archived) { "wallet is archived" }
        if (type == TxType.EXPENSE) require(categoryId != null) { "expense needs a category" }
        require(receiptPath == null || (type == TxType.EXPENSE && ReceiptStore.isValidName(receiptPath))) { "bad receipt" }
        val cleanNote = note?.trim()?.take(MAX_NOTE_LENGTH)?.ifEmpty { null }
        return db.transactionDao().insert(
            TransactionEntity(
                walletId = walletId,
                categoryId = if (type == TxType.TOP_UP) null else categoryId,
                type = type,
                amountMinor = amountMinor,
                currency = wallet.currency,
                note = cleanNote,
                occurredAt = occurredAt,
                createdAt = System.currentTimeMillis(),
                source = source,
                externalRef = externalRef,
                topUpSource = if (type == TxType.TOP_UP) topUpSource else null,
                receiptPath = receiptPath,
            )
        )
    }

    /** Transactions that look like the same payment (same direction and amount, close in time). */
    suspend fun findSimilar(type: TxType, amountMinor: Long, currency: CurrencyCode, around: Long, windowMillis: Long): List<TransactionEntity> =
        db.transactionDao().findSimilar(type.name, amountMinor, currency.name, around - windowMillis, around + windowMillis + 1)

    suspend fun receiptNames(): Set<String> = db.transactionDao().receiptNames().toSet()

    suspend fun hasTransactionWithRef(ref: String): Boolean = db.transactionDao().countWithRef(ref) > 0

    /** Deletes and returns the removed row so the UI can offer Undo. */
    suspend fun deleteTransaction(id: Long): TransactionEntity? {
        val existing = db.transactionDao().getById(id) ?: return null
        db.transactionDao().deleteById(id)
        return existing
    }

    suspend fun getTransaction(id: Long): TransactionEntity? = db.transactionDao().getById(id)

    /**
     * Changes an existing transaction. Same checks as [addTransaction]; the id, creation time, source and
     * external reference stay, so an auto-captured payment is never captured again after it was edited.
     */
    suspend fun updateTransaction(
        id: Long,
        walletId: Long,
        categoryId: Long?,
        amountMinor: Long,
        note: String?,
        occurredAt: Long,
        topUpSource: TopUpSource?,
        receiptPath: String?,
    ) {
        val existing = requireNotNull(db.transactionDao().getById(id)) { "unknown transaction" }
        require(amountMinor > 0) { "amount must be positive" }
        val wallet = requireNotNull(db.walletDao().getById(walletId)) { "unknown wallet" }
        // Moving to another wallet is fine, but an archived one cannot receive money.
        require(!wallet.archived || wallet.id == existing.walletId) { "wallet is archived" }
        if (existing.type == TxType.EXPENSE) require(categoryId != null) { "expense needs a category" }
        require(receiptPath == null || (existing.type == TxType.EXPENSE && ReceiptStore.isValidName(receiptPath))) { "bad receipt" }
        val cleanNote = note?.trim()?.take(MAX_NOTE_LENGTH)?.ifEmpty { null }
        db.transactionDao().update(
            existing.copy(
                walletId = walletId,
                categoryId = if (existing.type == TxType.TOP_UP) null else categoryId,
                amountMinor = amountMinor,
                currency = wallet.currency,
                note = cleanNote,
                occurredAt = occurredAt,
                topUpSource = if (existing.type == TxType.TOP_UP) topUpSource else null,
                receiptPath = receiptPath,
            )
        )
    }

    suspend fun restoreTransaction(tx: TransactionEntity) {
        db.transactionDao().insert(tx)
    }

    suspend fun saveWallet(
        id: Long?,
        name: String,
        type: WalletType,
        currency: CurrencyCode,
        initialBalanceMinor: Long,
    ) {
        val cleanName = name.trim().take(MAX_WALLET_NAME_LENGTH)
        require(cleanName.isNotEmpty()) { "wallet name required" }
        require(initialBalanceMinor >= 0) { "initial balance cannot be negative" }
        val dao = db.walletDao()
        if (id == null) {
            val order = dao.nextSortOrder()
            dao.insert(
                WalletEntity(
                    customName = cleanName,
                    type = type,
                    currency = currency,
                    initialBalanceMinor = initialBalanceMinor,
                    initialBalanceAt = System.currentTimeMillis(),
                    colorIndex = order % 6,
                    sortOrder = order,
                )
            )
        } else {
            val existing = requireNotNull(dao.getById(id)) { "unknown wallet" }
            // Changing currency after transactions exist would silently corrupt balances,
            // so currency is only editable while the wallet has no transactions.
            if (existing.currency != currency) {
                require(db.transactionDao().countForWallet(id) == 0 && db.transferDao().countForWallet(id) == 0) { "currency locked" }
            }
            // Typing a balance means "this is what I have right now": older payments stop affecting it.
            val balanceChanged = existing.initialBalanceMinor != initialBalanceMinor || existing.currency != currency
            dao.update(
                existing.copy(
                    customName = cleanName,
                    type = type,
                    currency = currency,
                    initialBalanceMinor = initialBalanceMinor,
                    initialBalanceAt = if (balanceChanged) System.currentTimeMillis() else existing.initialBalanceAt,
                )
            )
        }
    }

    suspend fun archiveWallet(id: Long) {
        val dao = db.walletDao()
        val existing = dao.getById(id) ?: return
        dao.update(existing.copy(archived = true))
    }

    companion object {
        const val MAX_NOTE_LENGTH = 200
        const val MAX_WALLET_NAME_LENGTH = 40
    }
}
