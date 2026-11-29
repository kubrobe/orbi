package com.kubrobe.orbi.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class RecurrenceTest {
    private fun d(s: String) = LocalDate.parse(s)

    @Test fun monthlyOn31stKeepsTheDay() {
        val start = d("2027-01-31")
        assertEquals(d("2027-02-28"), Recurrence.occurrence(start, RecurFrequency.MONTHLY, 1))
        assertEquals(d("2027-03-31"), Recurrence.occurrence(start, RecurFrequency.MONTHLY, 2))
        assertEquals(d("2027-04-30"), Recurrence.occurrence(start, RecurFrequency.MONTHLY, 3))
    }

    @Test fun leapDayYearly() {
        val start = d("2028-02-29")
        assertEquals(d("2029-02-28"), Recurrence.occurrence(start, RecurFrequency.YEARLY, 1))
        assertEquals(d("2032-02-29"), Recurrence.occurrence(start, RecurFrequency.YEARLY, 4))
    }

    @Test fun weekly() {
        assertEquals(d("2026-12-15"), Recurrence.occurrence(d("2026-12-01"), RecurFrequency.WEEKLY, 2))
    }

    @Test fun nothingDueBeforeStart() {
        assertTrue(Recurrence.dueUpTo(d("2026-12-01"), RecurFrequency.MONTHLY, null, 0, d("2026-11-30")).isEmpty())
    }

    @Test fun dueOnStartDayItself() {
        val due = Recurrence.dueUpTo(d("2026-12-01"), RecurFrequency.MONTHLY, null, 0, d("2026-12-01"))
        assertEquals(listOf(Occurrence(0, d("2026-12-01"))), due)
    }

    @Test fun catchUpReturnsEveryMissedDateWithRealDates() {
        // Phone off from mid-December to early March.
        val due = Recurrence.dueUpTo(d("2026-12-01"), RecurFrequency.MONTHLY, null, 1, d("2027-03-02"))
        assertEquals(listOf(d("2027-01-01"), d("2027-02-01"), d("2027-03-01")), due.map { it.date })
        assertEquals(listOf(1, 2, 3), due.map { it.index })
    }

    @Test fun alreadyHandledOccurrencesAreNotRepeated() {
        val due = Recurrence.dueUpTo(d("2026-12-01"), RecurFrequency.MONTHLY, null, 4, d("2027-03-02"))
        assertTrue(due.isEmpty())
    }

    @Test fun endDateIsInclusive() {
        val due = Recurrence.dueUpTo(d("2026-12-01"), RecurFrequency.MONTHLY, d("2027-02-01"), 0, d("2027-06-01"))
        assertEquals(3, due.size)
        assertNull(Recurrence.next(d("2026-12-01"), RecurFrequency.MONTHLY, d("2027-02-01"), 3))
    }

    @Test fun catchUpIsCapped() {
        val due = Recurrence.dueUpTo(d("2020-01-01"), RecurFrequency.WEEKLY, null, 0, d("2026-12-01"))
        assertEquals(Recurrence.MAX_CATCH_UP, due.size)
    }

    @Test(expected = IllegalArgumentException::class)
    fun negativeIndexRejected() {
        Recurrence.occurrence(d("2026-12-01"), RecurFrequency.MONTHLY, -1)
    }
}
