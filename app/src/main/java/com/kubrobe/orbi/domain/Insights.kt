package com.kubrobe.orbi.domain

import com.kubrobe.orbi.data.db.TransactionEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** One category's spending in the last 7 days against the 7 days before, in the main currency. */
data class CategoryChange(val categoryId: Long, val thisWeek: Long, val prevWeek: Long) {
    val delta: Long get() = thisWeek - prevWeek

    /** Positive = more than last week. Only meaningful when [prevWeek] > 0. */
    val percent: Int get() = if (prevWeek <= 0) 0 else (delta * 100 / prevWeek).coerceIn(-999, 999).toInt()
}

data class WeeklyInsights(
    val thisWeekTotal: Long,
    val prevWeekTotal: Long,
    /** The most notable category change, if any is big enough to mention. */
    val top: CategoryChange?,
    val missingRates: Boolean,
) {
    val totalPercent: Int? get() = if (prevWeekTotal <= 0) null else ((thisWeekTotal - prevWeekTotal) * 100 / prevWeekTotal).coerceIn(-999, 999).toInt()
}

object InsightMath {
    /** A change must be at least this many percent to be worth saying. */
    const val MIN_PERCENT = 20

    /** Rolling weeks: [today-6, today] against [today-13, today-7]. */
    fun weekly(
        expenses: List<TransactionEntity>,
        rates: RateTable,
        main: CurrencyCode,
        today: LocalDate,
        zone: ZoneId = ZoneId.systemDefault(),
    ): WeeklyInsights {
        val thisStart = today.minusDays(6)
        val prevStart = today.minusDays(13)
        val thisByCat = mutableMapOf<Long, Long>()
        val prevByCat = mutableMapOf<Long, Long>()
        var thisTotal = 0L
        var prevTotal = 0L
        var missing = false
        for (tx in expenses) {
            val day = Instant.ofEpochMilli(tx.occurredAt).atZone(zone).toLocalDate()
            val isThis = !day.isBefore(thisStart) && !day.isAfter(today)
            val isPrev = !day.isBefore(prevStart) && day.isBefore(thisStart)
            if (!isThis && !isPrev) continue
            val converted = rates.convert(tx.amountMinor, tx.currency, main)
            if (converted == null) {
                missing = true
                continue
            }
            if (isThis) thisTotal += converted else prevTotal += converted
            val cat = tx.categoryId ?: continue
            val bucket = if (isThis) thisByCat else prevByCat
            bucket[cat] = (bucket[cat] ?: 0L) + converted
        }
        val bigger = maxOf(thisTotal, prevTotal)
        val top = (thisByCat.keys + prevByCat.keys)
            .map { CategoryChange(it, thisByCat[it] ?: 0L, prevByCat[it] ?: 0L) }
            // Needs something to compare with, a clear percentage change, and a change that matters
            // against the whole week (at least 10% of it), so tiny categories don't make noise.
            .filter { it.prevWeek > 0 && kotlin.math.abs(it.percent) >= MIN_PERCENT && kotlin.math.abs(it.delta) * 10 >= bigger }
            .maxByOrNull { kotlin.math.abs(it.delta) }
        return WeeklyInsights(thisTotal, prevTotal, top, missing)
    }
}
