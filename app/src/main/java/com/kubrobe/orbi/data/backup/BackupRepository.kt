package com.kubrobe.orbi.data.backup

import android.content.ContentValues
import com.kubrobe.orbi.data.db.OrbiDatabase
import com.kubrobe.orbi.data.db.TxType
import com.kubrobe.orbi.data.prefs.SettingsStore
import com.kubrobe.orbi.data.receipts.ReceiptStore
import com.kubrobe.orbi.domain.BackupCrypto
import com.kubrobe.orbi.domain.BackupException
import com.kubrobe.orbi.domain.Csv
import com.kubrobe.orbi.domain.CurrencyCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.math.BigDecimal
import java.time.Instant
import java.time.ZoneId
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Backup and export.
 *
 * A backup is one password-encrypted file holding every table (as JSON), the budget settings and the
 * receipt photos. Restoring replaces everything in Orbi with the file's content, inside one database
 * transaction: if anything is wrong the old data stays. Table and column names are checked against a
 * fixed list and the live schema, so a crafted file can't inject SQL or touch other tables.
 */
class BackupRepository(
    private val db: OrbiDatabase,
    private val settings: SettingsStore,
    private val receipts: ReceiptStore,
) {
    suspend fun createBackup(password: CharArray): ByteArray = withContext(Dispatchers.IO) {
        val sdb = db.openHelper.readableDatabase
        val tables = JSONObject()
        for (table in TABLES) {
            val rows = JSONArray()
            sdb.query("SELECT * FROM `$table`").use { c ->
                while (c.moveToNext()) {
                    val row = JSONObject()
                    for (i in 0 until c.columnCount) {
                        val value: Any = when (c.getType(i)) {
                            android.database.Cursor.FIELD_TYPE_INTEGER -> c.getLong(i)
                            android.database.Cursor.FIELD_TYPE_FLOAT -> c.getDouble(i)
                            android.database.Cursor.FIELD_TYPE_STRING -> c.getString(i)
                            else -> JSONObject.NULL
                        }
                        row.put(c.getColumnName(i), value)
                    }
                    rows.put(row)
                }
            }
            tables.put(table, rows)
        }
        val s = settings.settings.first()
        val root = JSONObject()
            .put("format", FORMAT)
            .put("dbVersion", sdb.version)
            .put("createdAt", System.currentTimeMillis())
            .put("tables", tables)
            .put(
                "settings",
                JSONObject()
                    .put("mainCurrency", s.mainCurrency.name)
                    .put("budgetMinor", s.budgetMinor)
                    .put("budgetCurrency", s.budgetCurrency.name)
                    .put("budgetStartDay", s.budgetStartDay),
            )
        val zipBytes = ByteArrayOutputStream()
        ZipOutputStream(zipBytes).use { zip ->
            zip.putNextEntry(ZipEntry(DATA_ENTRY))
            zip.write(root.toString().toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            for (file in receipts.files()) {
                zip.putNextEntry(ZipEntry(RECEIPT_PREFIX + file.name))
                zip.write(file.readBytes())
                zip.closeEntry()
            }
        }
        BackupCrypto.encrypt(password, zipBytes.toByteArray())
    }

    /** Replaces all data with the backup's. Throws [BackupException]; on any failure nothing changes. */
    suspend fun restore(file: ByteArray, password: CharArray): Int = withContext(Dispatchers.IO) {
        val plain = BackupCrypto.decrypt(password, file)
        var data: JSONObject? = null
        val photos = mutableMapOf<String, ByteArray>()
        var total = 0
        ZipInputStream(ByteArrayInputStream(plain)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val bytes = readLimited(zip, BackupCrypto.MAX_PLAIN_BYTES - total)
                total += bytes.size
                when {
                    entry.name == DATA_ENTRY -> data = runCatching { JSONObject(String(bytes, Charsets.UTF_8)) }.getOrNull()
                    entry.name.startsWith(RECEIPT_PREFIX) -> {
                        val name = entry.name.removePrefix(RECEIPT_PREFIX)
                        if (ReceiptStore.isValidName(name)) photos[name] = bytes
                    }
                }
            }
        }
        val root = data?.takeIf { it.optInt("format") == FORMAT } ?: throw BackupException(BackupException.Reason.INVALID_CONTENT)
        val sdb = db.openHelper.writableDatabase
        if (root.optInt("dbVersion") > sdb.version) throw BackupException(BackupException.Reason.TOO_NEW)
        val tables = root.optJSONObject("tables") ?: throw BackupException(BackupException.Reason.INVALID_CONTENT)

        var restoredRows = 0
        sdb.beginTransaction()
        try {
            for (table in TABLES.reversed()) sdb.execSQL("DELETE FROM `$table`")
            for (table in TABLES) {
                val rows = tables.optJSONArray(table) ?: continue
                val columns = columnsOf(table)
                for (i in 0 until rows.length()) {
                    val row = rows.optJSONObject(i) ?: throw BackupException(BackupException.Reason.INVALID_CONTENT)
                    val values = ContentValues()
                    for (key in row.keys()) {
                        if (key !in columns) continue // a column this version doesn't have: ignore it
                        when (val v = row.get(key)) {
                            JSONObject.NULL -> values.putNull(key)
                            is Long -> values.put(key, v)
                            is Int -> values.put(key, v.toLong())
                            is Double -> values.put(key, v)
                            is String -> values.put(key, v)
                            else -> throw BackupException(BackupException.Reason.INVALID_CONTENT)
                        }
                    }
                    if (sdb.insert(table, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE, values) == -1L) {
                        throw BackupException(BackupException.Reason.INVALID_CONTENT)
                    }
                    restoredRows++
                }
            }
            sdb.setTransactionSuccessful()
        } catch (e: BackupException) {
            throw e
        } catch (e: Exception) {
            throw BackupException(BackupException.Reason.INVALID_CONTENT)
        } finally {
            sdb.endTransaction()
        }
        for ((name, bytes) in photos) receipts.restore(name, bytes)
        root.optJSONObject("settings")?.let { applySettings(it) }
        db.invalidationTracker.refreshVersionsAsync()
        restoredRows
    }

    private suspend fun applySettings(s: JSONObject) {
        val main = CurrencyCode.entries.firstOrNull { it.name == s.optString("mainCurrency") }
        val budgetCurrency = CurrencyCode.entries.firstOrNull { it.name == s.optString("budgetCurrency") }
        if (main != null) settings.setMainCurrency(main)
        val minor = s.optLong("budgetMinor", -1)
        if (budgetCurrency != null && minor >= 0) settings.setBudget(minor, budgetCurrency)
        if (s.has("budgetStartDay")) settings.setBudgetStartDay(s.optInt("budgetStartDay", 1))
    }

    private fun columnsOf(table: String): Set<String> {
        val out = mutableSetOf<String>()
        db.openHelper.writableDatabase.query("PRAGMA table_info(`$table`)").use { c ->
            while (c.moveToNext()) out += c.getString(1)
        }
        return out
    }

    /** All transactions as a spreadsheet-friendly CSV (UTF-8 with BOM so Excel shows Cyrillic correctly). */
    suspend fun exportCsv(): String = withContext(Dispatchers.IO) {
        val dao = db.transactionDao()
        val txs = dao.observeAll().first()
        val categories = db.categoryDao().all().associateBy { it.id }
        val wallets = db.walletDao().observeAll().first().associateBy { it.id }
        val zone = ZoneId.systemDefault()
        val sb = StringBuilder("﻿")
        sb.append(Csv.row(listOf("Date", "Time", "Type", "Amount", "Currency", "Category", "Wallet", "Note", "Source"))).append("\r\n")
        for (tx in txs) {
            val at = Instant.ofEpochMilli(tx.occurredAt).atZone(zone)
            val category = tx.categoryId?.let(categories::get)
            val wallet = wallets[tx.walletId]
            sb.append(
                Csv.row(
                    listOf(
                        at.toLocalDate().toString(),
                        "%02d:%02d".format(at.hour, at.minute),
                        if (tx.type == TxType.EXPENSE) "Expense" else "Top-up",
                        BigDecimal.valueOf(tx.amountMinor).movePointLeft(tx.currency.decimals).toPlainString(),
                        tx.currency.name,
                        category?.let { it.customName ?: it.seedKey.orEmpty() }.orEmpty(),
                        wallet?.let { it.customName ?: it.seedKey.orEmpty() }.orEmpty(),
                        tx.note.orEmpty(),
                        tx.source.name,
                    )
                )
            ).append("\r\n")
        }
        sb.toString()
    }

    private fun readLimited(zip: ZipInputStream, limit: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val n = zip.read(buffer)
            if (n < 0) break
            total += n
            if (total > limit) throw BackupException(BackupException.Reason.TOO_BIG)
            out.write(buffer, 0, n)
        }
        return out.toByteArray()
    }

    companion object {
        private const val FORMAT = 1
        private const val DATA_ENTRY = "data.json"
        private const val RECEIPT_PREFIX = "receipts/"

        /** Parents before children: restore inserts in this order and deletes in reverse. */
        val TABLES = listOf(
            "wallets", "categories", "transactions", "captures", "capture_rules",
            "recurring", "recurring_due", "goals", "goal_moves",
            "category_budgets", "transfers", "debts",
        )
    }
}
