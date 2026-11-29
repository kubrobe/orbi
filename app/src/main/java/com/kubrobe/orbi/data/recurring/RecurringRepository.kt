package com.kubrobe.orbi.data.recurring

import android.database.sqlite.SQLiteConstraintException
import androidx.room.withTransaction
import com.kubrobe.orbi.data.OrbiRepository
import com.kubrobe.orbi.data.db.DueWithRecurring
import com.kubrobe.orbi.data.db.OrbiDatabase
import com.kubrobe.orbi.data.db.RecurringDueEntity
import com.kubrobe.orbi.data.db.RecurringEntity
import com.kubrobe.orbi.data.db.TxSource
import com.kubrobe.orbi.data.db.TxType
import com.kubrobe.orbi.domain.RecurFrequency
import com.kubrobe.orbi.domain.Recurrence
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** What one check of due payments did, for the notification. */
data class ProcessResult(
    val added: List<Pair<RecurringEntity, LocalDate>>,
    val reminders: List<Pair<RecurringEntity, LocalDate>>,
) {
    val isEmpty: Boolean get() = added.isEmpty() && reminders.isEmpty()
}

/**
 * Recurring payments. All validation happens here (not only in the editor), and processing is
 * safe to run twice at the same time: each occurrence has a fixed reference
 * ("rec:<id>:<epochDay>") that the transactions table only accepts once.
 */
class RecurringRepository(private val db: OrbiDatabase, private val repository: OrbiRepository) {
    private val dao = db.recurringDao()
    private val mutex = Mutex()

    val all: Flow<List<RecurringEntity>> = dao.observeAll()
    val due: Flow<List<DueWithRecurring>> = dao.observeDue()
    val dueCount: Flow<Int> = dao.observeDueCount()

    suspend fun save(
        id: Long?,
        title: String,
        walletId: Long,
        categoryId: Long?,
        type: TxType,
        amountMinor: Long,
        frequency: RecurFrequency,
        start: LocalDate,
        end: LocalDate?,
        autoAdd: Boolean,
        today: LocalDate = LocalDate.now(),
    ) {
        val cleanTitle = title.trim().take(MAX_TITLE_LENGTH)
        require(cleanTitle.isNotEmpty()) { "title required" }
        require(amountMinor > 0) { "amount must be positive" }
        val wallet = requireNotNull(db.walletDao().getById(walletId)) { "unknown wallet" }
        require(!wallet.archived) { "wallet is archived" }
        if (type == TxType.EXPENSE) {
            requireNotNull(categoryId) { "expense needs a category" }
            requireNotNull(db.categoryDao().getById(categoryId)) { "unknown category" }
        }
        if (end != null) require(!end.isBefore(start)) { "end before start" }

        val existing = id?.let { requireNotNull(dao.getById(it)) { "unknown recurring payment" } }
        val scheduleChanged = existing == null ||
            existing.startEpochDay != start.toEpochDay() || existing.frequency != frequency
        // A new or re-scheduled payment can't start in the past: that would silently back-fill
        // old payments. Editing the amount or wallet keeps the existing schedule.
        if (scheduleChanged) require(!start.isBefore(today)) { "start in the past" }

        val row = RecurringEntity(
            id = existing?.id ?: 0,
            title = cleanTitle,
            walletId = walletId,
            categoryId = if (type == TxType.TOP_UP) null else categoryId,
            type = type,
            amountMinor = amountMinor,
            currency = wallet.currency,
            frequency = frequency,
            startEpochDay = start.toEpochDay(),
            endEpochDay = end?.toEpochDay(),
            autoAdd = autoAdd,
            nextIndex = if (scheduleChanged) 0 else existing?.nextIndex ?: 0,
            createdAt = existing?.createdAt ?: System.currentTimeMillis(),
        )
        mutex.withLock {
            if (existing == null) dao.insert(row) else dao.update(row)
        }
    }

    /** Deleting a recurring payment also removes its waiting reminders; added payments stay. */
    suspend fun delete(id: Long) = mutex.withLock { dao.deleteById(id) }

    /**
     * Handles every occurrence due on or before [today], including days missed while the phone
     * was off: auto-add ones become transactions dated on their real day, the rest become
     * reminders. Returns what happened so the caller can notify.
     */
    suspend fun processDue(today: LocalDate = LocalDate.now()): ProcessResult = mutex.withLock {
        val added = mutableListOf<Pair<RecurringEntity, LocalDate>>()
        val reminders = mutableListOf<Pair<RecurringEntity, LocalDate>>()
        for (r in dao.all()) {
            val occurrences = Recurrence.dueUpTo(
                start = LocalDate.ofEpochDay(r.startEpochDay),
                frequency = r.frequency,
                end = r.endEpochDay?.let(LocalDate::ofEpochDay),
                nextIndex = r.nextIndex,
                today = today,
            )
            if (occurrences.isEmpty()) continue
            db.withTransaction {
                for (o in occurrences) {
                    val autoAdded = r.autoAdd && tryAdd(r, o.date, r.amountMinor, today)
                    if (autoAdded) {
                        added += r to o.date
                    } else if (dao.insertDue(RecurringDueEntity(recurringId = r.id, dueEpochDay = o.date.toEpochDay())) != -1L) {
                        // Auto-add can fail (e.g. the wallet was archived): then it waits as a reminder.
                        reminders += r to o.date
                    }
                }
                dao.setNextIndex(r.id, occurrences.last().index + 1)
            }
        }
        ProcessResult(added, reminders)
    }

    /** The user confirmed a reminder (maybe with a different amount, e.g. this month's bill). */
    suspend fun confirmDue(dueId: Long, amountMinor: Long): Boolean = mutex.withLock {
        require(amountMinor > 0) { "amount must be positive" }
        val due = dao.getDue(dueId) ?: return@withLock false
        val r = dao.getById(due.recurringId) ?: return@withLock false
        val ok = db.withTransaction {
            val added = tryAdd(r, LocalDate.ofEpochDay(due.dueEpochDay), amountMinor, LocalDate.now()) ||
                repository.hasTransactionWithRef(refFor(r.id, due.dueEpochDay)) // already added: just clear it
            if (added) dao.deleteDue(dueId)
            added
        }
        ok
    }

    /** "Not this time": drops the reminder without adding anything. */
    suspend fun skipDue(dueId: Long) = mutex.withLock { dao.deleteDue(dueId) }

    /** Adds one occurrence as a transaction. False when it can't be added (or already was). */
    private suspend fun tryAdd(r: RecurringEntity, date: LocalDate, amountMinor: Long, today: LocalDate): Boolean {
        val ref = refFor(r.id, date.toEpochDay())
        if (repository.hasTransactionWithRef(ref)) return false
        val zone = ZoneId.systemDefault()
        val occurredAt = if (date == today) System.currentTimeMillis()
        else date.atTime(LocalTime.NOON).atZone(zone).toInstant().toEpochMilli()
        return try {
            repository.addTransaction(
                walletId = r.walletId,
                categoryId = r.categoryId,
                type = r.type,
                amountMinor = amountMinor,
                note = r.title,
                occurredAt = occurredAt,
                source = TxSource.RECURRING,
                externalRef = ref,
            )
            true
        } catch (e: IllegalArgumentException) {
            false // archived wallet, missing category: keep it as a reminder instead
        } catch (e: SQLiteConstraintException) {
            false // added at the same moment by another run
        }
    }

    companion object {
        const val MAX_TITLE_LENGTH = 40
        fun refFor(recurringId: Long, epochDay: Long) = "rec:$recurringId:$epochDay"
    }
}
