package com.kubrobe.orbi.domain

import java.time.LocalDate

/** How many days in a row the user logged something. */
data class Streak(val current: Int, val best: Int, val loggedToday: Boolean)

object StreakMath {
    /**
     * [days] are the calendar days on which something was logged. A streak stays alive through today
     * if yesterday was logged, so the number doesn't drop to zero before the user has had a chance
     * to log today.
     */
    fun compute(days: Set<LocalDate>, today: LocalDate): Streak {
        if (days.isEmpty()) return Streak(0, 0, false)
        val loggedToday = today in days
        var current = 0
        var cursor = if (loggedToday) today else today.minusDays(1)
        while (cursor in days) {
            current++
            cursor = cursor.minusDays(1)
        }
        var best = 0
        var run = 0
        var previous: LocalDate? = null
        for (day in days.filter { !it.isAfter(today) }.sorted()) {
            run = if (previous != null && previous.plusDays(1) == day) run + 1 else 1
            if (run > best) best = run
            previous = day
        }
        return Streak(current, best, loggedToday)
    }
}
