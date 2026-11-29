package com.kubrobe.orbi.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.kubrobe.orbi.domain.CurrencyCode

@Database(
    entities = [WalletEntity::class, CategoryEntity::class, TransactionEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class OrbiDatabase : RoomDatabase() {
    abstract fun walletDao(): WalletDao
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao

    companion object {
        fun build(context: Context): OrbiDatabase =
            Room.databaseBuilder(context.applicationContext, OrbiDatabase::class.java, "orbi.db")
                .addCallback(SeedCallback)
                .build()
    }
}

/** Seed keys are stable IDs; their display names live in string resources (see CategoryVisuals). */
object Seed {
    data class SeedWallet(val key: String, val type: WalletType, val colorIndex: Int)
    data class SeedCategory(val key: String, val iconKey: String, val colorIndex: Int)

    val wallets = listOf(
        SeedWallet("cash", WalletType.CASH, 0),
        SeedWallet("card", WalletType.CARD, 1),
        SeedWallet("ewallet", WalletType.EWALLET, 2),
    )

    val categories = listOf(
        SeedCategory("food", "food", 0),
        SeedCategory("transport", "transport", 1),
        SeedCategory("dorm", "dorm", 2),
        SeedCategory("gym", "gym", 3),
        SeedCategory("shopping", "shopping", 4),
        SeedCategory("phone", "phone", 5),
        SeedCategory("education", "education", 6),
        SeedCategory("fun", "fun", 7),
        SeedCategory("health", "health", 8),
        SeedCategory("gifts", "gifts", 9),
        SeedCategory("other", "other", 10),
    )
}

private object SeedCallback : RoomDatabase.Callback() {
    override fun onCreate(db: SupportSQLiteDatabase) {
        super.onCreate(db)
        db.beginTransaction()
        try {
            Seed.wallets.forEachIndexed { index, w ->
                db.execSQL(
                    "INSERT INTO wallets (seedKey, customName, type, currency, initialBalanceMinor, colorIndex, sortOrder, archived) " +
                        "VALUES (?, NULL, ?, ?, 0, ?, ?, 0)",
                    arrayOf<Any?>(w.key, w.type.name, CurrencyCode.UZS.name, w.colorIndex, index),
                )
            }
            Seed.categories.forEachIndexed { index, c ->
                db.execSQL(
                    "INSERT INTO categories (seedKey, customName, iconKey, colorIndex, sortOrder, archived) " +
                        "VALUES (?, NULL, ?, ?, ?, 0)",
                    arrayOf<Any?>(c.key, c.iconKey, c.colorIndex, index),
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }
}
