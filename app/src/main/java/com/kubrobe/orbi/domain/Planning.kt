package com.kubrobe.orbi.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class LimitStatus { OK, WARN, OVER }

/** How much of a category's monthly limit is used. All amounts are in the limit's own currency. */
data class LimitProgress(val limitMinor: Long, val spentMinor: Long, val status: LimitStatus) {
    val remainingMinor: Long get() = limitMinor - spentMinor

    /** 0..1+ share used (above 1 when over the limit). */
    val fraction: Float get() = if (limitMinor <= 0) 0f else (spentMinor.toDouble() / limitMinor).toFloat()
}

object CategoryBudgetMath {
    /** The ring turns amber from this share of the limit. */
    const val WARN_PERCENT = 80

    fun progress(limitMinor: Long, spentMinor: Long): LimitProgress {
        require(limitMinor > 0 && spentMinor >= 0)
        val status = when {
            spentMinor > limitMinor -> LimitStatus.OVER
            spentMinor * 100 >= limitMinor * WARN_PERCENT -> LimitStatus.WARN
            else -> LimitStatus.OK
        }
        return LimitProgress(limitMinor, spentMinor, status)
    }
}

enum class DueState { NONE, LATER, SOON, TODAY, OVERDUE }

object DebtMath {
    /** "Soon" means within this many days. */
    const val SOON_DAYS = 3

    fun dueState(dueEpochDay: Long?, today: LocalDate): DueState {
        if (dueEpochDay == null) return DueState.NONE
        val days = ChronoUnit.DAYS.between(today, LocalDate.ofEpochDay(dueEpochDay))
        return when {
            days < 0 -> DueState.OVERDUE
            days == 0L -> DueState.TODAY
            days <= SOON_DAYS -> DueState.SOON
            else -> DueState.LATER
        }
    }
}
