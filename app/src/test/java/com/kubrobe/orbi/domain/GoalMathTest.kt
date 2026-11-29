package com.kubrobe.orbi.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class GoalMathTest {
    private val today = LocalDate.parse("2026-11-29")

    @Test fun noDeadlineNoPerMonth() {
        val p = GoalMath.progress(saved = 250_000, target = 1_000_000, deadline = null, today = today)
        assertEquals(750_000, p.remaining)
        assertEquals(0.25f, p.fraction, 0.0001f)
        assertNull(p.perMonth)
        assertNull(p.monthsLeft)
        assertFalse(p.reached)
    }

    @Test fun perMonthRoundsUp() {
        // 1 000 001 left over 3 months -> 333 334 a month, never short.
        val p = GoalMath.progress(0, 1_000_001, LocalDate.parse("2027-02-28"), today)
        assertEquals(3, p.monthsLeft)
        assertEquals(333_334L, p.perMonth)
    }

    @Test fun startedMonthCounts() {
        assertEquals(1, GoalMath.monthsLeft(today, LocalDate.parse("2026-12-05")))
        assertEquals(1, GoalMath.monthsLeft(today, LocalDate.parse("2026-12-29")))
        assertEquals(2, GoalMath.monthsLeft(today, LocalDate.parse("2026-12-30")))
    }

    @Test fun overdueAsksForEverythingNow() {
        val p = GoalMath.progress(100, 1_000, LocalDate.parse("2026-11-01"), today)
        assertTrue(p.overdue)
        assertEquals(0, p.monthsLeft)
        assertEquals(900L, p.perMonth)
    }

    @Test fun reachedGoal() {
        val p = GoalMath.progress(1_200, 1_000, LocalDate.parse("2026-11-01"), today)
        assertTrue(p.reached)
        assertFalse(p.overdue)
        assertEquals(0, p.remaining)
        assertEquals(1f, p.fraction, 0f)
        assertNull(p.perMonth)
    }

    @Test fun negativeSavedTreatedAsZero() {
        val p = GoalMath.progress(-50, 1_000, null, today)
        assertEquals(0, p.saved)
        assertEquals(1_000, p.remaining)
    }

    @Test(expected = IllegalArgumentException::class)
    fun zeroTargetRejected() {
        GoalMath.progress(0, 0, null, today)
    }
}
