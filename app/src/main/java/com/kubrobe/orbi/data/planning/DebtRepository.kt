package com.kubrobe.orbi.data.planning

import androidx.room.withTransaction
import com.kubrobe.orbi.data.OrbiRepository
import com.kubrobe.orbi.data.db.DebtDirection
import com.kubrobe.orbi.data.db.DebtEntity
import com.kubrobe.orbi.data.db.OrbiDatabase
import com.kubrobe.orbi.domain.CurrencyCode
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/**
 * Who owes you and whom you owe. Debts are tracked on their own: they don't change wallet balances,
 * budgets or stats, so lending 100 000 so'm doesn't look like spending.
 */
class DebtRepository(private val db: OrbiDatabase) {
    private val dao = db.debtDao()

    val debts: Flow<List<DebtEntity>> = dao.observeAll()

    suspend fun save(
        id: Long?,
        person: String,
        direction: DebtDirection,
        amountMinor: Long,
        currency: CurrencyCode,
        note: String?,
        due: LocalDate?,
        today: LocalDate = LocalDate.now(),
    ) = db.withTransaction {
        val cleanPerson = person.trim().take(MAX_PERSON_LENGTH)
        require(cleanPerson.isNotEmpty()) { "person required" }
        require(amountMinor > 0) { "amount must be positive" }
        val cleanNote = note?.trim()?.take(OrbiRepository.MAX_NOTE_LENGTH)?.ifEmpty { null }
        val existing = id?.let { requireNotNull(dao.getById(it)) { "unknown debt" } }
        if (due != null && due.toEpochDay() != existing?.dueEpochDay) require(!due.isBefore(today)) { "due date in the past" }
        if (existing == null) {
            dao.insert(
                DebtEntity(
                    person = cleanPerson, direction = direction, amountMinor = amountMinor, paidMinor = 0,
                    currency = currency, note = cleanNote, dueEpochDay = due?.toEpochDay(),
                    createdAt = System.currentTimeMillis(),
                )
            )
        } else {
            // The paid part is in the old currency, so currency is locked once something was paid.
            if (existing.currency != currency) require(existing.paidMinor == 0L) { "currency locked" }
            require(amountMinor >= existing.paidMinor) { "amount below what was paid" }
            dao.update(
                existing.copy(
                    person = cleanPerson, direction = direction, amountMinor = amountMinor, currency = currency,
                    note = cleanNote, dueEpochDay = due?.toEpochDay(),
                )
            )
        }
    }

    /** A part-payment (or the rest). Can never exceed what is still open. */
    suspend fun addPayment(id: Long, amountMinor: Long) = db.withTransaction {
        require(amountMinor > 0) { "amount must be positive" }
        val existing = requireNotNull(dao.getById(id)) { "unknown debt" }
        require(amountMinor <= existing.remainingMinor) { "more than what is left" }
        dao.update(existing.copy(paidMinor = existing.paidMinor + amountMinor))
    }

    suspend fun delete(id: Long): DebtEntity? {
        val existing = dao.getById(id) ?: return null
        dao.deleteById(id)
        return existing
    }

    suspend fun restore(debt: DebtEntity) {
        dao.insert(debt)
    }

    suspend fun dueOnOrBefore(today: LocalDate): List<DebtEntity> = dao.dueOnOrBefore(today.toEpochDay())

    companion object {
        const val MAX_PERSON_LENGTH = 40
    }
}
