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
