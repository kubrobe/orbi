package com.kubrobe.orbi.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.kubrobe.orbi.domain.CurrencyCode

@Database(
    entities = [
        WalletEntity::class, CategoryEntity::class, TransactionEntity::class,
        CaptureEntity::class, CaptureRuleEntity::class,
        RecurringEntity::class, RecurringDueEntity::class,
        GoalEntity::class, GoalMoveEntity::class,
        CategoryBudgetEntity::class, TransferEntity::class, DebtEntity::class,
    ],
    version = 8,
    exportSchema = true,
)
abstract class OrbiDatabase : RoomDatabase() {
    abstract fun walletDao(): WalletDao
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun captureDao(): CaptureDao
    abstract fun recurringDao(): RecurringDao
    abstract fun goalDao(): GoalDao
    abstract fun categoryBudgetDao(): CategoryBudgetDao
    abstract fun transferDao(): TransferDao
    abstract fun debtDao(): DebtDao

    companion object {
        fun build(context: Context): OrbiDatabase =
            Room.databaseBuilder(context.applicationContext, OrbiDatabase::class.java, "orbi.db")
                .openHelperFactory(DatabaseEncryption.factory(context.applicationContext))
                .addCallback(SeedCallback)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8)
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
        SeedCategory("transfers", "transfers", 11),
        SeedCategory("other", "other", 10),
    )

    /** ATTO top-ups are transport spending. */
    const val ATTO_RULE_SQL =
        "INSERT OR IGNORE INTO capture_rules (matchKey, categoryId, walletId, direction, autoAdd) " +
            "SELECT 'kw:atto', id, NULL, 'EXPENSE', 1 FROM categories WHERE seedKey = 'transport'"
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
            db.execSQL(Seed.ATTO_RULE_SQL)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }
}

/**
 * v1 → v2 (Day 3): wallet balance "as of" time, captured notifications, learned rules,
 * and a "Transfers" category. SQL matches exactly what Room generates for the entities.
 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `wallets` ADD COLUMN `initialBalanceAt` INTEGER NOT NULL DEFAULT 0")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `captures` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`ref` TEXT NOT NULL, `sourcePackage` TEXT NOT NULL, `sourceName` TEXT NOT NULL, `merchant` TEXT, " +
                "`text` TEXT NOT NULL, `amountMinor` INTEGER NOT NULL, `currency` TEXT NOT NULL, `direction` TEXT NOT NULL, " +
                "`occurredAt` INTEGER NOT NULL, `status` TEXT NOT NULL, `transactionId` INTEGER)"
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_captures_ref` ON `captures` (`ref`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_captures_status` ON `captures` (`status`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_captures_occurredAt` ON `captures` (`occurredAt`)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `capture_rules` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`matchKey` TEXT NOT NULL, `categoryId` INTEGER, `walletId` INTEGER, `direction` TEXT, `autoAdd` INTEGER NOT NULL)"
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_capture_rules_matchKey` ON `capture_rules` (`matchKey`)")
        db.execSQL(
            "INSERT INTO categories (seedKey, customName, iconKey, colorIndex, sortOrder, archived) " +
                "SELECT 'transfers', NULL, 'transfers', 11, 10, 0 WHERE NOT EXISTS (SELECT 1 FROM categories WHERE seedKey = 'transfers')"
        )
        db.execSQL("UPDATE categories SET sortOrder = 11 WHERE seedKey = 'other'")
        db.execSQL(Seed.ATTO_RULE_SQL)
    }
}

/**
 * v2 → v3 (Day 4): recurring payments and their waiting reminders.
 * Column order, types, NOT NULL, foreign keys and indices match what Room generates for
 * RecurringEntity / RecurringDueEntity (Room checks this when the database opens).
 */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `recurring` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`title` TEXT NOT NULL, `walletId` INTEGER NOT NULL, `categoryId` INTEGER, `type` TEXT NOT NULL, " +
                "`amountMinor` INTEGER NOT NULL, `currency` TEXT NOT NULL, `frequency` TEXT NOT NULL, " +
                "`startEpochDay` INTEGER NOT NULL, `endEpochDay` INTEGER, `autoAdd` INTEGER NOT NULL, " +
                "`nextIndex` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, " +
                "FOREIGN KEY(`walletId`) REFERENCES `wallets`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT , " +
                "FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_recurring_walletId` ON `recurring` (`walletId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_recurring_categoryId` ON `recurring` (`categoryId`)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `recurring_due` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`recurringId` INTEGER NOT NULL, `dueEpochDay` INTEGER NOT NULL, " +
                "FOREIGN KEY(`recurringId`) REFERENCES `recurring`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
        )
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_recurring_due_recurringId_dueEpochDay` " +
                "ON `recurring_due` (`recurringId`, `dueEpochDay`)"
        )
    }
}

/** v3 → v4 (Day 4): savings goals and the money moved into them. Matches Room's generated schema. */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `goals` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, `targetMinor` INTEGER NOT NULL, `currency` TEXT NOT NULL, " +
                "`deadlineEpochDay` INTEGER, `iconKey` TEXT NOT NULL, `colorIndex` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `goal_moves` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`goalId` INTEGER NOT NULL, `walletId` INTEGER NOT NULL, `amountMinor` INTEGER NOT NULL, `occurredAt` INTEGER NOT NULL, " +
                "FOREIGN KEY(`goalId`) REFERENCES `goals`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , " +
                "FOREIGN KEY(`walletId`) REFERENCES `wallets`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_goal_moves_goalId` ON `goal_moves` (`goalId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_goal_moves_walletId` ON `goal_moves` (`walletId`)")
    }
}

/** v4 → v5: where a top-up came from (salary, gift, cash, other). Nullable, so old rows stay valid. */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `transactions` ADD COLUMN `topUpSource` TEXT")
    }
}

/** v5 → v6 (round 3): category budgets, wallet-to-wallet transfers, debts. Matches Room's generated schema. */
val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `category_budgets` (`categoryId` INTEGER NOT NULL, `limitMinor` INTEGER NOT NULL, " +
                "`currency` TEXT NOT NULL, PRIMARY KEY(`categoryId`), " +
                "FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `transfers` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`fromWalletId` INTEGER NOT NULL, `toWalletId` INTEGER NOT NULL, `fromAmountMinor` INTEGER NOT NULL, " +
                "`toAmountMinor` INTEGER NOT NULL, `note` TEXT, `occurredAt` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, " +
                "FOREIGN KEY(`fromWalletId`) REFERENCES `wallets`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT , " +
                "FOREIGN KEY(`toWalletId`) REFERENCES `wallets`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transfers_fromWalletId` ON `transfers` (`fromWalletId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transfers_toWalletId` ON `transfers` (`toWalletId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transfers_occurredAt` ON `transfers` (`occurredAt`)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `debts` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `person` TEXT NOT NULL, " +
                "`direction` TEXT NOT NULL, `amountMinor` INTEGER NOT NULL, `paidMinor` INTEGER NOT NULL, `currency` TEXT NOT NULL, " +
                "`note` TEXT, `dueEpochDay` INTEGER, `createdAt` INTEGER NOT NULL)"
        )
    }
}

/** v6 → v7: receipt photo file name on a transaction. Nullable, so old rows stay valid. */
val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `transactions` ADD COLUMN `receiptPath` TEXT")
    }
}

/** v7 → v8: a goal can follow one wallet's balance. Nullable, so old goals stay manual. */
val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `goals` ADD COLUMN `walletId` INTEGER")
    }
}
