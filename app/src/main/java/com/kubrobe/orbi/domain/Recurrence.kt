package com.kubrobe.orbi.domain

import java.time.LocalDate

enum class RecurFrequency { WEEKLY, MONTHLY, YEARLY }

/** One scheduled date of a recurring payment. [index] 0 is the start date. */
data class Occurrence(val index: Int, val date: LocalDate)

/**
 * Dates of a recurring payment. Every date is computed from the start date (never from the
 * previous date), so "the 31st" stays the 31st: Jan 31 → Feb 28 → Mar 31, not Mar 28.
 */
object Recurrence {
    /** Safety cap so a payment that was off for years can't create thousands of rows at once. */
    const val MAX_CATCH_UP = 60

    fun occurrence(start: LocalDate, frequency: RecurFrequency, index: Int): LocalDate {
        require(index >= 0) { "index must not be negative" }
        val n = index.toLong()
        return when (frequency) {
            RecurFrequency.WEEKLY -> start.plusWeeks(n)
            RecurFrequency.MONTHLY -> start.plusMonths(n)
            RecurFrequency.YEARLY -> start.plusYears(n)
        }
    }

    /** The next date still to happen from [nextIndex] on, or null when the payment has ended. */
    fun next(start: LocalDate, frequency: RecurFrequency, end: LocalDate?, nextIndex: Int): Occurrence? {
        val date = occurrence(start, frequency, nextIndex)
        return if (end != null && date.isAfter(end)) null else Occurrence(nextIndex, date)
    }

    /**
     * Every occurrence from [nextIndex] whose date is on or before [today] (and not after [end]).
     * Missed days are all returned with their real dates (catch-up), up to [limit].
     */
    fun dueUpTo(
        start: LocalDate,
        frequency: RecurFrequency,
        end: LocalDate?,
        nextIndex: Int,
        today: LocalDate,
        limit: Int = MAX_CATCH_UP,
    ): List<Occurrence> {
        val out = ArrayList<Occurrence>()
        var i = nextIndex
        while (out.size < limit) {
            val o = next(start, frequency, end, i) ?: break
            if (o.date.isAfter(today)) break
            out += o
            i++
        }
        return out
    }
}
