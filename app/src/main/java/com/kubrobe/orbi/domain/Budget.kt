package com.kubrobe.orbi.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** One budget month: [start] inclusive, [endExclusive] exclusive. */
data class BudgetPeriod(val start: LocalDate, val endExclusive: LocalDate) {
    val totalDays: Int get() = ChronoUnit.DAYS.between(start, endExclusive).toInt()

    /** Days left counting [today] itself (today is day 1 of what's left). */
    fun daysLeftIncluding(today: LocalDate): Int =
        ChronoUnit.DAYS.between(today, endExclusive).toInt().coerceIn(1, totalDays)

    operator fun contains(date: LocalDate): Boolean = !date.isBefore(start) && date.isBefore(endExclusive)

    fun shifted(months: Long): BudgetPeriod =
        BudgetPeriod(start.plusMonths(months), endExclusive.plusMonths(months))

    /** Every day of the period in order. */
    fun days(): List<LocalDate> = (0 until totalDays).map { start.plusDays(it.toLong()) }
}

enum class BudgetStatus { ON_TRACK, CAREFUL, OVER_TODAY, OVER_BUDGET }

data class BudgetSummary(
    val budget: Long,
    val spent: Long,
    val remaining: Long,
    val daysLeft: Int,
    /** What can be spent per day from now on, if the rest is spread evenly (fixed for today). */
    val dailyAllowance: Long,
    /** Today's allowance minus what was already spent today. Negative = over today's limit. */
    val safeToday: Long,
    val status: BudgetStatus,
) {
    /** 0..1+ share of the month's budget already used. */
    val usedFraction: Float get() = if (budget <= 0) 0f else (spent.toDouble() / budget).toFloat()
}

object BudgetMath {
    /** Start days 29–31 don't exist in every month, so they are not allowed. */
    fun clampStartDay(day: Int): Int = day.coerceIn(1, 28)

    fun periodFor(date: LocalDate, startDay: Int): BudgetPeriod {
        val d = clampStartDay(startDay)
        val start = if (date.dayOfMonth >= d) date.withDayOfMonth(d) else date.minusMonths(1).withDayOfMonth(d)
        return BudgetPeriod(start, start.plusMonths(1))
    }

    /**
     * Safe-to-spend: whatever budget is left at the start of today, spread evenly over the
     * days left (today included). Spending less today automatically raises tomorrow's amount;
     * overspending lowers it.
     */
    fun summary(
        budget: Long,
        spentBeforeToday: Long,
        spentToday: Long,
        period: BudgetPeriod,
        today: LocalDate,
    ): BudgetSummary {
        require(budget >= 0 && spentBeforeToday >= 0 && spentToday >= 0)
        val daysLeft = period.daysLeftIncluding(today)
        val leftAtStartOfToday = (budget - spentBeforeToday).coerceAtLeast(0)
        val allowance = leftAtStartOfToday / daysLeft
        val safeToday = allowance - spentToday
        val spent = spentBeforeToday + spentToday
        val remaining = budget - spent
        val status = when {
            remaining < 0 -> BudgetStatus.OVER_BUDGET
            safeToday < 0 -> BudgetStatus.OVER_TODAY
            safeToday * 4 < allowance -> BudgetStatus.CAREFUL // less than 25% of today's amount left
            else -> BudgetStatus.ON_TRACK
        }
        return BudgetSummary(budget, spent, remaining, daysLeft, allowance, safeToday, status)
    }
}
