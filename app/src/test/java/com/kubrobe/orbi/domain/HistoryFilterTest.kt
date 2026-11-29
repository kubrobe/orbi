package com.kubrobe.orbi.domain

import com.kubrobe.orbi.data.db.TransactionEntity
import com.kubrobe.orbi.data.db.TxType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class HistoryFilterTest {
    private fun tx(note: String? = null, amount: Long = 5_000_000, type: TxType = TxType.EXPENSE, cat: Long? = 1, wallet: Long = 1, day: LocalDate = LocalDate.of(2026, 11, 10)) =
        TransactionEntity(
            walletId = wallet, categoryId = cat, type = type, amountMinor = amount, currency = CurrencyCode.UZS,
            note = note, occurredAt = day.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() + 3_600_000, createdAt = 0,
        )

    private fun f(filter: HistoryFilter, t: TransactionEntity, cat: String? = null) = filter.matches(t, cat, ZoneOffset.UTC)

    @Test fun emptyFilterMatchesEverythingAndIsInactive() {
        assertFalse(HistoryFilter().isActive)
        assertTrue(f(HistoryFilter(), tx()))
    }

    @Test fun textMatchesNoteCategoryAndAmountCaseInsensitively() {
        assertTrue(f(HistoryFilter(query = "TAXI"), tx(note = "Yandex taxi")))
        assertTrue(f(HistoryFilter(query = "food"), tx(), cat = "Food"))
        assertTrue(f(HistoryFilter(query = "50000"), tx(amount = 5_000_000)))
        assertFalse(f(HistoryFilter(query = "bus"), tx(note = "taxi")))
    }

    @Test fun typeWalletAndCategoryNarrow() {
        assertFalse(f(HistoryFilter(type = TxType.TOP_UP), tx()))
        assertFalse(f(HistoryFilter(walletId = 2), tx(wallet = 1)))
        assertFalse(f(HistoryFilter(categoryId = 9), tx(cat = 1)))
        assertTrue(f(HistoryFilter(walletId = 1, categoryId = 1, type = TxType.EXPENSE), tx()))
    }

    @Test fun dateRangeIsInclusive() {
        val t = tx(day = LocalDate.of(2026, 11, 10))
        assertTrue(f(HistoryFilter(from = LocalDate.of(2026, 11, 10), to = LocalDate.of(2026, 11, 10)), t))
        assertFalse(f(HistoryFilter(from = LocalDate.of(2026, 11, 11)), t))
        assertFalse(f(HistoryFilter(to = LocalDate.of(2026, 11, 9)), t))
        assertEquals(true, HistoryFilter(from = LocalDate.of(2026, 1, 1)).isActive)
    }
}

class MonthEndTest {
    @Test fun underOrEqualBudgetWins() {
        assertTrue(MonthEnd.finishedUnderBudget(spentMinor = 900, budgetMinor = 1_000))
        assertTrue(MonthEnd.finishedUnderBudget(spentMinor = 1_000, budgetMinor = 1_000))
    }

    @Test fun overBudgetEmptyMonthOrNoBudgetDoNotWin() {
        assertFalse(MonthEnd.finishedUnderBudget(1_001, 1_000))
        assertFalse(MonthEnd.finishedUnderBudget(0, 1_000))
        assertFalse(MonthEnd.finishedUnderBudget(500, 0))
    }
}
