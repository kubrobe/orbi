package com.kubrobe.orbi.data.db

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.kubrobe.orbi.domain.CaptureDirection
import com.kubrobe.orbi.domain.CurrencyCode
import com.kubrobe.orbi.domain.RecurFrequency

enum class WalletType { CASH, CARD, EWALLET }

enum class TxType { EXPENSE, TOP_UP }

/** Where a transaction came from. */
/** Where top-up money came from. Only set on top-ups. */
enum class TopUpSource { SALARY, GIFT, CASH, OTHER }

enum class TxSource { MANUAL, SMS, NOTIFICATION, IMPORT, RECEIPT, VOICE, RECURRING }

/**
 * A wallet. Seeded wallets have a [seedKey] (name is localized in the UI);
 * user-created or renamed wallets use [customName].
 *
 * [initialBalanceMinor] is what the wallet held at [initialBalanceAt]. Only transactions at or
 * after that moment change the balance, so importing older history never double-counts.
 */
@Entity(tableName = "wallets")
data class WalletEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val seedKey: String? = null,
    val customName: String? = null,
    val type: WalletType,
    val currency: CurrencyCode,
    val initialBalanceMinor: Long = 0,
    @ColumnInfo(defaultValue = "0") val initialBalanceAt: Long = 0,
    val colorIndex: Int = 0,
    val sortOrder: Int = 0,
    val archived: Boolean = false,
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val seedKey: String? = null,
    val customName: String? = null,
    val iconKey: String,
    val colorIndex: Int,
    val sortOrder: Int,
    val archived: Boolean = false,
)

/**
 * One money movement. [amountMinor] is always positive; [type] says the direction.
 * [externalRef] is a fingerprint for auto-captured items (SMS id hash, etc.) so the same
 * bank message can never be logged twice — enforced by a unique index.
 */
@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = WalletEntity::class,
            parentColumns = ["id"],
            childColumns = ["walletId"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index("walletId"),
        Index("categoryId"),
        Index("occurredAt"),
        Index(value = ["externalRef"], unique = true),
    ],
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val walletId: Long,
    val categoryId: Long?,
    val type: TxType,
    val amountMinor: Long,
    val currency: CurrencyCode,
    val note: String?,
    val occurredAt: Long,
    val createdAt: Long,
    val source: TxSource = TxSource.MANUAL,
    val externalRef: String? = null,
    val topUpSource: TopUpSource? = null,
    /** File name of the receipt photo in Orbi's private storage (see ReceiptStore), if one was attached. */
    val receiptPath: String? = null,
)

/** Wallet plus its computed balance (initial + top-ups − expenses). */
data class WalletWithBalance(
    @Embedded val wallet: WalletEntity,
    val balanceMinor: Long,
)

enum class CaptureStatus { PENDING, ADDED, AUTO_ADDED, DISMISSED }

/**
 * A payment caught from a notification, waiting for review (or already handled).
 * Verification-code messages never become captures. [text] is a short excerpt for the review card.
 */
@Entity(
    tableName = "captures",
    indices = [Index(value = ["ref"], unique = true), Index("status"), Index("occurredAt")],
)
data class CaptureEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ref: String,
    val sourcePackage: String,
    val sourceName: String,
    val merchant: String?,
    val text: String,
    val amountMinor: Long,
    val currency: CurrencyCode,
    val direction: CaptureDirection,
    val occurredAt: Long,
    val status: CaptureStatus = CaptureStatus.PENDING,
    val transactionId: Long? = null,
)

/**
 * What Orbi has learned: for a merchant ("korzinka go"), an app ("app:uz.dida.payme") or a keyword
 * ("kw:atto"), which category / wallet / direction to use, and whether to add automatically.
 */
@Entity(tableName = "capture_rules", indices = [Index(value = ["matchKey"], unique = true)])
data class CaptureRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val matchKey: String,
    val categoryId: Long?,
    val walletId: Long?,
    val direction: CaptureDirection?,
    val autoAdd: Boolean,
)

/**
 * A payment that repeats (rent, phone plan, a monthly stipend). Dates come from [startEpochDay]
 * + [frequency] (see Recurrence); [nextIndex] is the first occurrence not handled yet.
 * [autoAdd] = add it by itself on the day; otherwise remind and wait for the user.
 */
@Entity(
    tableName = "recurring",
    foreignKeys = [
        ForeignKey(entity = WalletEntity::class, parentColumns = ["id"], childColumns = ["walletId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = CategoryEntity::class, parentColumns = ["id"], childColumns = ["categoryId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("walletId"), Index("categoryId")],
)
data class RecurringEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val walletId: Long,
    val categoryId: Long?,
    val type: TxType,
    val amountMinor: Long,
    val currency: CurrencyCode,
    val frequency: RecurFrequency,
    val startEpochDay: Long,
    val endEpochDay: Long?,
    val autoAdd: Boolean,
    val nextIndex: Int = 0,
    val createdAt: Long,
)

/** A reminder waiting for the user: "Rent was due on 1 Dec — add it?" */
@Entity(
    tableName = "recurring_due",
    foreignKeys = [
        ForeignKey(entity = RecurringEntity::class, parentColumns = ["id"], childColumns = ["recurringId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index(value = ["recurringId", "dueEpochDay"], unique = true)],
)
data class RecurringDueEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val recurringId: Long,
    val dueEpochDay: Long,
)

/** A savings goal ("Laptop", "Seoul trip"). Its saved amount is the sum of its [GoalMoveEntity] rows. */
@Entity(tableName = "goals")
data class GoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val targetMinor: Long,
    val currency: CurrencyCode,
    val deadlineEpochDay: Long?,
    val iconKey: String,
    val colorIndex: Int,
    val createdAt: Long,
    /** Linked wallet: the goal's progress is that wallet's balance and manual deposits are off. Null = manual goal. */
    val walletId: Long? = null,
)

/**
 * Money moved between a wallet and a goal. Positive = put into the goal (the wallet's balance
 * goes down), negative = taken back out. Deleting a goal deletes its moves, so the money
 * returns to the wallets it came from.
 */
@Entity(
    tableName = "goal_moves",
    foreignKeys = [
        ForeignKey(entity = GoalEntity::class, parentColumns = ["id"], childColumns = ["goalId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = WalletEntity::class, parentColumns = ["id"], childColumns = ["walletId"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [Index("goalId"), Index("walletId")],
)
data class GoalMoveEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val goalId: Long,
    val walletId: Long,
    val amountMinor: Long,
    val occurredAt: Long,
)

data class GoalWithSaved(
    @Embedded val goal: GoalEntity,
    val savedMinor: Long,
)

/** A monthly spending limit for one category. The month follows the budget start day from Settings. */
@Entity(
    tableName = "category_budgets",
    foreignKeys = [
        ForeignKey(entity = CategoryEntity::class, parentColumns = ["id"], childColumns = ["categoryId"], onDelete = ForeignKey.CASCADE),
    ],
)
data class CategoryBudgetEntity(
    @PrimaryKey val categoryId: Long,
    val limitMinor: Long,
    val currency: CurrencyCode,
)

/**
 * Money moved between two of the user's wallets (Cash to card). It is not spending, so it never
 * shows up in budgets or stats. [fromAmountMinor] leaves the first wallet, [toAmountMinor]
 * arrives in the second (they differ when the wallets use different currencies).
 */
@Entity(
    tableName = "transfers",
    foreignKeys = [
        ForeignKey(entity = WalletEntity::class, parentColumns = ["id"], childColumns = ["fromWalletId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = WalletEntity::class, parentColumns = ["id"], childColumns = ["toWalletId"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [Index("fromWalletId"), Index("toWalletId"), Index("occurredAt")],
)
data class TransferEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fromWalletId: Long,
    val toWalletId: Long,
    val fromAmountMinor: Long,
    val toAmountMinor: Long,
    val note: String?,
    val occurredAt: Long,
    val createdAt: Long,
)

enum class DebtDirection { THEY_OWE_ME, I_OWE_THEM }

/** Money lent to or borrowed from a person. [paidMinor] grows with part-payments; settled when it reaches [amountMinor]. */
@Entity(tableName = "debts")
data class DebtEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val person: String,
    val direction: DebtDirection,
    val amountMinor: Long,
    val paidMinor: Long,
    val currency: CurrencyCode,
    val note: String?,
    val dueEpochDay: Long?,
    val createdAt: Long,
) {
    val remainingMinor: Long get() = (amountMinor - paidMinor).coerceAtLeast(0)
    val settled: Boolean get() = paidMinor >= amountMinor
}
