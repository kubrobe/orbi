package com.kubrobe.orbi.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** How a goal is doing, for the ring and the "about Y per month" line. */
data class GoalProgress(
    val saved: Long,
    val target: Long,
    /** 0..1, for the ring. */
    val fraction: Float,
    val remaining: Long,
    val reached: Boolean,
    /** Whole months left until the deadline (a started month counts). Null without a deadline. */
    val monthsLeft: Int?,
    /** What to put aside each month to make the deadline. Null without a deadline or when reached. */
    val perMonth: Long?,
    val overdue: Boolean,
)

object GoalMath {
    fun progress(saved: Long, target: Long, deadline: LocalDate?, today: LocalDate): GoalProgress {
        require(target > 0) { "target must be positive" }
        val safeSaved = saved.coerceAtLeast(0)
        val remaining = (target - safeSaved).coerceAtLeast(0)
        val reached = remaining == 0L
        val fraction = (safeSaved.toDouble() / target).coerceIn(0.0, 1.0).toFloat()
        val months = deadline?.let { monthsLeft(today, it) }
        val overdue = deadline != null && !reached && deadline.isBefore(today)
        val perMonth = when {
            reached || months == null -> null
            months <= 0 -> remaining // deadline passed or is today: everything that's left
            else -> ceilDiv(remaining, months.toLong())
        }
        return GoalProgress(safeSaved, target, fraction, remaining, reached, months, perMonth, overdue)
    }

    /** Months from [today] to [deadline], rounding a started month up. 0 when the deadline is today or past. */
    fun monthsLeft(today: LocalDate, deadline: LocalDate): Int {
        if (!deadline.isAfter(today)) return 0
        val whole = ChronoUnit.MONTHS.between(today, deadline)
        val extra = if (today.plusMonths(whole).isBefore(deadline)) 1 else 0
        return (whole + extra).toInt()
    }

    private fun ceilDiv(a: Long, b: Long): Long = (a + b - 1) / b
}
