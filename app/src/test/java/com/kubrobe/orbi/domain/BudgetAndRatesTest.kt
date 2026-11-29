package com.kubrobe.orbi.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

class BudgetAndRatesTest {

    @Test fun periodStartsOnChosenDay() {
        val p = BudgetMath.periodFor(LocalDate.of(2026, 11, 29), 15)
        assertEquals(LocalDate.of(2026, 11, 15), p.start)
        assertEquals(LocalDate.of(2026, 12, 15), p.endExclusive)
        assertEquals(30, p.totalDays)
    }

    @Test fun periodBeforeStartDayBelongsToPreviousMonth() {
        val p = BudgetMath.periodFor(LocalDate.of(2026, 12, 3), 15)
        assertEquals(LocalDate.of(2026, 11, 15), p.start)
    }

    @Test fun periodAcrossNewYearAndFebruary() {
        assertEquals(LocalDate.of(2026, 12, 25), BudgetMath.periodFor(LocalDate.of(2027, 1, 10), 25).start)
        assertEquals(28, BudgetMath.periodFor(LocalDate.of(2027, 2, 1), 1).totalDays)
    }

    @Test fun startDayIsClamped() {
        assertEquals(28, BudgetMath.clampStartDay(31))
        assertEquals(1, BudgetMath.clampStartDay(0))
    }

    @Test fun safeToSpendSpreadsRemainingBudget() {
        val p = BudgetPeriod(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 12, 1))
        val s = BudgetMath.summary(3_000_000, 1_000_000, 50_000, p, LocalDate.of(2026, 11, 21))
        assertEquals(10, s.daysLeft)
        assertEquals(200_000L, s.dailyAllowance)
        assertEquals(150_000L, s.safeToday)
        assertEquals(BudgetStatus.ON_TRACK, s.status)
    }

    @Test fun overspendingTodayIsFlagged() {
        val p = BudgetPeriod(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 12, 1))
        val s = BudgetMath.summary(3_000_000, 1_000_000, 250_000, p, LocalDate.of(2026, 11, 21))
        assertEquals(-50_000L, s.safeToday)
        assertEquals(BudgetStatus.OVER_TODAY, s.status)
    }

    @Test fun overBudgetIsFlagged() {
        val p = BudgetPeriod(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 12, 1))
        val s = BudgetMath.summary(1_000_000, 1_200_000, 0, p, LocalDate.of(2026, 11, 21))
        assertEquals(0L, s.dailyAllowance)
        assertEquals(BudgetStatus.OVER_BUDGET, s.status)
    }

    private val rates = RateTable(mapOf(CurrencyCode.USD to BigDecimal("12017.70"), CurrencyCode.KRW to BigDecimal("9.00")))

    @Test fun convertsBetweenCurrencies() {
        assertEquals(1_201_770L, rates.convert(10_000, CurrencyCode.USD, CurrencyCode.UZS)) // $100.00
        assertEquals(90_000L, rates.convert(10_000, CurrencyCode.KRW, CurrencyCode.UZS))
        assertEquals(10_000L, rates.convert(90_000, CurrencyCode.UZS, CurrencyCode.KRW))
        assertEquals(832L, rates.convert(100_000, CurrencyCode.UZS, CurrencyCode.USD)) // 100 000 so‘m ≈ $8.32
    }

    @Test fun missingRateGivesNull() {
        assertNull(RateTable.EMPTY.convert(100, CurrencyCode.USD, CurrencyCode.UZS))
        assertEquals(100L, RateTable.EMPTY.convert(100, CurrencyCode.UZS, CurrencyCode.UZS))
    }

    @Test fun rejectsImplausibleRates() {
        assertNull(RateTable.perUnit("0", "1"))
        assertNull(RateTable.perUnit("abc", "1"))
        assertNull(RateTable.perUnit("100", "0"))
        assertEquals(BigDecimal("9.00"), RateTable.perUnit("9.00", "1"))
    }

    @Test fun encodeDecodeRoundTrip() {
        assertEquals(rates.uzsPerUnit, RateTable.decode(RateTable.encode(rates.uzsPerUnit)))
        assertEquals(emptyMap<CurrencyCode, BigDecimal>(), RateTable.decode("garbage;USD=-1"))
    }
}
