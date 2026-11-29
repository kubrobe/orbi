package com.kubrobe.orbi.data.capture

import androidx.room.withTransaction
import com.kubrobe.orbi.data.OrbiRepository
import com.kubrobe.orbi.data.db.CaptureEntity
import com.kubrobe.orbi.data.db.CaptureRuleEntity
import com.kubrobe.orbi.data.db.CaptureStatus
import com.kubrobe.orbi.data.db.OrbiDatabase
import com.kubrobe.orbi.data.db.TxSource
import com.kubrobe.orbi.data.db.TxType
import com.kubrobe.orbi.domain.CaptureDirection
import com.kubrobe.orbi.domain.CaptureParser
import com.kubrobe.orbi.domain.CurrencyCode
import com.kubrobe.orbi.domain.PaymeCategoryMap
import com.kubrobe.orbi.domain.StatementRow
import kotlinx.coroutines.flow.Flow
import java.security.MessageDigest
import java.time.ZoneId

/** What Orbi would do with a caught payment, based on what it has learned. */
data class CaptureSuggestion(
    val categoryId: Long?,
    val walletId: Long?,
    val direction: CaptureDirection,
    val autoAdd: Boolean,
)

enum class ImportStatus { NEW, ALREADY_IN_ORBI, MAYBE_DUPLICATE }

data class ImportItem(val row: StatementRow, val status: ImportStatus, val categoryId: Long?)

/**
 * Turns notifications and statements into transactions, and learns from your choices:
 * merchant rules ("m:<key>") remember category + wallet; app rules ("app:<package>") remember
 * only the wallet; keyword rules ("kw:atto") are built in.
 */
class CaptureRepository(
    private val db: OrbiDatabase,
    private val repository: OrbiRepository,
) {
    private val dao = db.captureDao()

    val pending: Flow<List<CaptureEntity>> = dao.observePending()
    val pendingCount: Flow<Int> = dao.observePendingCount()
    val rules: Flow<List<CaptureRuleEntity>> = dao.observeRules()

    /**
     * Called by the notification listener for apps the user picked. Verification codes and
     * messages without an amount are dropped here and never stored.
     */
    suspend fun processNotification(packageName: String, appName: String, title: String?, text: String, postedAt: Long) {
        val parsed = CaptureParser.parse(title, text, appName) ?: return
        val excerpt = CaptureParser.normalize(listOfNotNull(title, text).joinToString(" · ")).take(MAX_EXCERPT)
        // Apps sometimes post the same notification twice; ignore repeats within 2 minutes.
        if (dao.countRecentSame(packageName, parsed.amountMinor, excerpt, postedAt - DUPLICATE_WINDOW) > 0) return
        val capture = CaptureEntity(
            ref = "n:" + sha256("$packageName|$postedAt|$excerpt"),
            sourcePackage = packageName,
            sourceName = appName.take(40),
            merchant = parsed.merchant,
            text = excerpt,
            amountMinor = parsed.amountMinor,
            currency = parsed.currency,
            direction = parsed.direction,
            occurredAt = postedAt,
        )
        db.withTransaction {
            val id = dao.insert(capture)
            if (id != -1L) tryAutoAdd(capture.copy(id = id))
        }
    }

    fun suggest(capture: CaptureEntity, rules: List<CaptureRuleEntity>): CaptureSuggestion {
        val byKey = rules.associateBy { it.matchKey }
        val merchantRule = capture.merchant?.let { byKey[merchantRuleKey(it)] }
        val appRule = byKey[appRuleKey(capture.sourcePackage)]
        val haystack = "${capture.sourceName} ${capture.merchant ?: ""} ${capture.text}".lowercase()
        val keywordRule = rules.firstOrNull { it.matchKey.startsWith(KW) && it.matchKey.removePrefix(KW) in haystack }
        // A rule's direction only fills in when the notification itself was unclear.
        val direction = if (capture.direction != CaptureDirection.UNKNOWN) capture.direction
        else merchantRule?.direction ?: keywordRule?.direction ?: CaptureDirection.UNKNOWN
        return CaptureSuggestion(
            categoryId = merchantRule?.categoryId ?: keywordRule?.categoryId,
            walletId = merchantRule?.walletId ?: appRule?.walletId ?: keywordRule?.walletId,
            direction = direction,
            // App rules never auto-add: "everything from Payme is Food" would be wrong.
            autoAdd = (merchantRule ?: keywordRule)?.autoAdd ?: false,
        )
    }

    private suspend fun tryAutoAdd(capture: CaptureEntity) {
        val s = suggest(capture, dao.rules())
        if (!s.autoAdd || s.direction == CaptureDirection.UNKNOWN) return
        val walletId = s.walletId ?: return
        val wallet = db.walletDao().getById(walletId) ?: return
        if (wallet.archived || wallet.currency != capture.currency) return
        val type = if (s.direction == CaptureDirection.EXPENSE) TxType.EXPENSE else TxType.TOP_UP
        val categoryId = if (type == TxType.EXPENSE) {
            s.categoryId?.takeIf { db.categoryDao().getById(it)?.archived == false } ?: return
        } else null
        // Already typed in by hand? Then leave it for review instead of adding it twice.
        if (repository.findSimilar(type, capture.amountMinor, capture.currency, capture.occurredAt, SAME_PAYMENT_WINDOW).isNotEmpty()) return
        val txId = repository.addTransaction(
            walletId = walletId,
            categoryId = categoryId,
            type = type,
            amountMinor = capture.amountMinor,
            note = capture.merchant,
            occurredAt = capture.occurredAt,
            source = TxSource.NOTIFICATION,
            externalRef = capture.ref,
        )
        dao.setStatus(capture.id, CaptureStatus.AUTO_ADDED.name, txId)
    }

    /** User confirmed a caught payment in the review list. */
    suspend fun confirm(captureId: Long, direction: CaptureDirection, categoryId: Long?, walletId: Long, remember: Boolean) {
        require(direction != CaptureDirection.UNKNOWN) { "direction needed" }
        db.withTransaction {
            val c = dao.getById(captureId) ?: return@withTransaction
            if (c.status != CaptureStatus.PENDING) return@withTransaction
            val type = if (direction == CaptureDirection.EXPENSE) TxType.EXPENSE else TxType.TOP_UP
            val txId = repository.addTransaction(
                walletId = walletId,
                categoryId = if (type == TxType.EXPENSE) categoryId else null,
                type = type,
                amountMinor = c.amountMinor,
                note = c.merchant,
                occurredAt = c.occurredAt,
                source = TxSource.NOTIFICATION,
                externalRef = c.ref,
            )
            dao.setStatus(c.id, CaptureStatus.ADDED.name, txId)
            // Always remember the wallet for this app; remember the merchant only when asked.
            val appKey = appRuleKey(c.sourcePackage)
            val appRule = dao.ruleFor(appKey)
            dao.upsertRule(CaptureRuleEntity(id = appRule?.id ?: 0, matchKey = appKey, categoryId = null, walletId = walletId, direction = null, autoAdd = false))
            val merchant = c.merchant
            if (merchant != null && CaptureParser.merchantKey(merchant).isNotEmpty()) {
                val key = merchantRuleKey(merchant)
                val existing = dao.ruleFor(key)
                dao.upsertRule(
                    CaptureRuleEntity(
                        id = existing?.id ?: 0,
                        matchKey = key,
                        categoryId = if (type == TxType.EXPENSE) categoryId else existing?.categoryId,
                        walletId = walletId,
                        direction = if (c.direction == CaptureDirection.UNKNOWN) direction else existing?.direction,
                        autoAdd = remember,
                    )
                )
            }
        }
    }

    suspend fun dismiss(captureId: Long) = dao.setStatus(captureId, CaptureStatus.DISMISSED.name, null)

    // ---------------- Payme statement import ----------------

    /** Compares statement rows with what is already in Orbi and picks a category for each. */
    suspend fun prepareImport(rows: List<StatementRow>): List<ImportItem> {
        val categories = db.categoryDao().all()
        val seedIds = categories.filter { !it.archived && it.seedKey != null }.associate { it.seedKey!! to it.id }
        val rules = dao.rules().associateBy { it.matchKey }
        val keywordRules = rules.values.filter { it.matchKey.startsWith(KW) }
        val zone = ZoneId.systemDefault()
        return rows.map { row ->
            val at = row.dateTime.atZone(zone).toInstant().toEpochMilli()
            val type = if (row.direction == CaptureDirection.INCOME) TxType.TOP_UP else TxType.EXPENSE
            val status = when {
                repository.hasTransactionWithRef(row.ref) -> ImportStatus.ALREADY_IN_ORBI
                repository.findSimilar(type, row.amountMinor, CurrencyCode.UZS, at, SAME_PAYMENT_WINDOW).isNotEmpty() -> ImportStatus.ALREADY_IN_ORBI
                repository.findSimilar(type, row.amountMinor, CurrencyCode.UZS, at, MAYBE_SAME_WINDOW).isNotEmpty() -> ImportStatus.MAYBE_DUPLICATE
                else -> ImportStatus.NEW
            }
            val categoryId = if (type == TxType.EXPENSE) {
                val lower = row.merchant.lowercase()
                rules[merchantRuleKey(row.merchant)]?.categoryId
                    ?: keywordRules.firstOrNull { it.matchKey.removePrefix(KW) in lower }?.categoryId
                    ?: PaymeCategoryMap.seedKeyFor(row.categoryLabel)?.let(seedIds::get)
                    ?: seedIds["other"]
            } else null
            ImportItem(row, status, categoryId)
        }
    }

    /**
     * Adds the chosen rows. Statement refs make this safe to run twice. Categories picked here are
     * remembered as suggestions (not auto-add) for future notifications from the same merchant.
     * @return how many transactions were added.
     */
    suspend fun commitImport(items: List<ImportItem>, walletId: Long): Int {
        val zone = ZoneId.systemDefault()
        var added = 0
        db.withTransaction {
            val wallet = db.walletDao().getById(walletId) ?: return@withTransaction
            require(wallet.currency == CurrencyCode.UZS) { "Payme statements are in UZS" }
            for (item in items) {
                if (repository.hasTransactionWithRef(item.row.ref)) continue
                val type = if (item.row.direction == CaptureDirection.INCOME) TxType.TOP_UP else TxType.EXPENSE
                if (type == TxType.EXPENSE && item.categoryId == null) continue
                repository.addTransaction(
                    walletId = walletId,
                    categoryId = item.categoryId,
                    type = type,
                    amountMinor = item.row.amountMinor,
                    note = item.row.merchant,
                    occurredAt = item.row.dateTime.atZone(zone).toInstant().toEpochMilli(),
                    source = TxSource.IMPORT,
                    externalRef = item.row.ref,
                )
                added++
                if (type == TxType.EXPENSE) {
                    val key = merchantRuleKey(item.row.merchant)
                    if (dao.ruleFor(key) == null && CaptureParser.merchantKey(item.row.merchant).isNotEmpty()) {
                        dao.upsertRule(CaptureRuleEntity(matchKey = key, categoryId = item.categoryId, walletId = walletId, direction = null, autoAdd = false))
                    }
                }
            }
        }
        return added
    }

    companion object {
        private const val KW = "kw:"
        private const val MAX_EXCERPT = 240
        private const val DUPLICATE_WINDOW = 2 * 60 * 1000L
        /** Same amount and direction within 15 minutes = the same payment. */
        const val SAME_PAYMENT_WINDOW = 15 * 60 * 1000L
        /** Same amount within 12 hours = maybe the same payment typed in by hand later. */
        const val MAYBE_SAME_WINDOW = 12 * 60 * 60 * 1000L

        fun merchantRuleKey(merchant: String) = "m:" + CaptureParser.merchantKey(merchant)
        fun appRuleKey(packageName: String) = "app:$packageName"

        private fun sha256(s: String): String =
            MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }
    }
}
