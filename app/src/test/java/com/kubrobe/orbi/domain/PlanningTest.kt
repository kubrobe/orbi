package com.kubrobe.orbi.domain

import com.kubrobe.orbi.data.db.CategoryBudgetEntity
import com.kubrobe.orbi.data.db.TransactionEntity
import com.kubrobe.orbi.data.db.TxType
import com.kubrobe.orbi.data.planning.computeCategoryProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

class PlanningTest {
    @Test
    fun limitStatusSwitchesAtEightyPercentAndOverTheLimit() {
        assertEquals(LimitStatus.OK, CategoryBudgetMath.progress(1000, 799).status)
        assertEquals(LimitStatus.WARN, CategoryBudgetMath.progress(1000, 800).status)
        assertEquals(LimitStatus.WARN, CategoryBudgetMath.progress(1000, 1000).status)
        assertEquals(LimitStatus.OVER, CategoryBudgetMath.progress(1000, 1001).status)
        assertEquals(-1L, CategoryBudgetMath.progress(1000, 1001).remainingMinor)
    }

    @Test
    fun debtDueStates() {
        val today = LocalDate.of(2026, 12, 10)
        assertEquals(DueState.NONE, DebtMath.dueState(null, today))
        assertEquals(DueState.OVERDUE, DebtMath.dueState(today.minusDays(1).toEpochDay(), today))
        assertEquals(DueState.TODAY, DebtMath.dueState(today.toEpochDay(), today))
        assertEquals(DueState.SOON, DebtMath.dueState(today.plusDays(3).toEpochDay(), today))
        assertEquals(DueState.LATER, DebtMath.dueState(today.plusDays(4).toEpochDay(), today))
    }

    private fun expense(category: Long, minor: Long, currency: CurrencyCode) = TransactionEntity(
        walletId = 1, categoryId = category, type = TxType.EXPENSE, amountMinor = minor, currency = currency,
        note = null, occurredAt = 0, createdAt = 0,
    )

    @Test
    fun categoryProgressConvertsOtherCurrenciesAndFlagsMissingRates() {
        val rates = RateTable(mapOf(CurrencyCode.USD to BigDecimal("12000")))
        val budgets = listOf(CategoryBudgetEntity(1, 1_000_000, CurrencyCode.UZS))
        val ok = computeCategoryProgress(
            budgets,
            listOf(expense(1, 500_000, CurrencyCode.UZS), expense(1, 2500, CurrencyCode.USD), expense(2, 9_999_999, CurrencyCode.UZS)),
            rates,
        ).single()
        // 500 000 + $25 (= 300 000 so'm); the other category is ignored.
        assertEquals(800_000L, ok.progress.spentMinor)
        assertEquals(LimitStatus.WARN, ok.progress.status)
        assertFalse(ok.missingRates)

        val missing = computeCategoryProgress(budgets, listOf(expense(1, 2500, CurrencyCode.USD)), RateTable.EMPTY).single()
        assertTrue(missing.missingRates)
        assertEquals(0L, missing.progress.spentMinor)
    }
}

class InsightMathTest {
    private val zone = java.time.ZoneId.of("UTC")
    private val today = LocalDate.of(2026, 12, 13)

    private fun tx(category: Long, minor: Long, daysAgo: Long) = TransactionEntity(
        walletId = 1, categoryId = category, type = TxType.EXPENSE, amountMinor = minor, currency = CurrencyCode.UZS,
        note = null, occurredAt = today.minusDays(daysAgo).atTime(12, 0).atZone(zone).toInstant().toEpochMilli(), createdAt = 0,
    )

    @Test
    fun picksTheBiggestMeaningfulCategoryChange() {
        val expenses = listOf(
            tx(1, 130_000, 2), tx(1, 100_000, 8), // food: 130 000 now vs 100 000 before = +30%
            tx(2, 10_000, 1), tx(2, 10_000, 10),                   // transport: flat
            tx(3, 5_000, 3), tx(3, 1_000, 11),                     // tiny category: ignored as noise
        )
        val result = InsightMath.weekly(expenses, RateTable.EMPTY, CurrencyCode.UZS, today, zone)
        val top = result.top!!
        assertEquals(1L, top.categoryId)
        assertEquals(30, top.percent)
        assertEquals(145_000L, result.thisWeekTotal)
    }

    @Test
    fun nothingToSayWithoutLastWeek() {
        val result = InsightMath.weekly(listOf(tx(1, 50_000, 1)), RateTable.EMPTY, CurrencyCode.UZS, today, zone)
        assertEquals(null, result.top)
        assertEquals(null, result.totalPercent)
    }

    @Test
    fun weeksUseRollingSevenDayWindows() {
        // 6 days ago still counts as "this week", 7 days ago is "last week", 14 days ago is ignored.
        val result = InsightMath.weekly(listOf(tx(1, 100, 6), tx(1, 200, 7), tx(1, 400, 14)), RateTable.EMPTY, CurrencyCode.UZS, today, zone)
        assertEquals(100L, result.thisWeekTotal)
        assertEquals(200L, result.prevWeekTotal)
    }
}
