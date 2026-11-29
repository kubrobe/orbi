package com.kubrobe.orbi.data.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.kubrobe.orbi.domain.CurrencyCode

enum class WalletType { CASH, CARD, EWALLET }

enum class TxType { EXPENSE, TOP_UP }

/** Where a transaction came from. SMS/NOTIFICATION/RECEIPT/VOICE/RECURRING arrive on later days. */
enum class TxSource { MANUAL, SMS, NOTIFICATION, RECEIPT, VOICE, RECURRING }

/**
 * A wallet. Seeded wallets have a [seedKey] (name is localized in the UI);
 * user-created or renamed wallets use [customName].
 */
@Entity(tableName = "wallets")
data class WalletEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val seedKey: String? = null,
    val customName: String? = null,
    val type: WalletType,
    val currency: CurrencyCode,
    val initialBalanceMinor: Long = 0,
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
)

/** Wallet plus its computed balance (initial + top-ups − expenses). */
data class WalletWithBalance(
    @Embedded val wallet: WalletEntity,
    val balanceMinor: Long,
)
