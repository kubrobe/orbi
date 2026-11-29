package com.kubrobe.orbi.domain

/** Decides whether a finished budget month deserves a celebration. */
object MonthEnd {
    /**
     * True when something was spent but no more than the budget. A month with no spending at all doesn't
     * count (probably the app wasn't in use) and neither does having no budget.
     */
    fun finishedUnderBudget(spentMinor: Long, budgetMinor: Long): Boolean =
        budgetMinor > 0L && spentMinor > 0L && spentMinor <= budgetMinor
}
