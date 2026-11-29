package com.kubrobe.orbi.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StreakMathTest {
    private val today = LocalDate.of(2025, 3, 10)
    private fun days(vararg back: Long) = back.map { today.minusDays(it) }.toSet()

    @Test fun noDaysMeansNoStreak() {
        assertEquals(Streak(0, 0, false), StreakMath.compute(emptySet(), today))
    }

    @Test fun countsConsecutiveDaysIncludingToday() {
        val s = StreakMath.compute(days(0, 1, 2), today)
        assertEquals(3, s.current)
        assertTrue(s.loggedToday)
    }

    @Test fun streakSurvivesUntilEndOfToday() {
        val s = StreakMath.compute(days(1, 2, 3, 4), today)
        assertEquals(4, s.current)
        assertFalse(s.loggedToday)
    }

    @Test fun missedDayResetsCurrentButKeepsBest() {
        val s = StreakMath.compute(days(0, 3, 4, 5, 6), today)
        assertEquals(1, s.current)
        assertEquals(4, s.best)
    }

    @Test fun gapOfTwoDaysEndsCurrent() {
        assertEquals(0, StreakMath.compute(days(2, 3), today).current)
    }
}
