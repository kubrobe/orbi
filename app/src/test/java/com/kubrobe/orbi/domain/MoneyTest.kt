package com.kubrobe.orbi.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyTest {
    private val nb = ' '

    @Test fun formatsUzsWithSpacesAndSuffix() =
        assertEquals("125${nb}000${nb}so‘m", Money.format(125_000, CurrencyCode.UZS, "so‘m"))

    @Test fun formatsNegativeWithRealMinus() =
        assertEquals("−1${nb}500${nb}so‘m", Money.format(-1_500, CurrencyCode.UZS, "so‘m"))

    @Test fun formatsUsdCents() {
        assertEquals("$1,234.56", Money.format(123_456, CurrencyCode.USD, ""))
        assertEquals("$0.05", Money.format(5, CurrencyCode.USD, ""))
    }

    @Test fun formatsKrw() = assertEquals("₩12,000", Money.format(12_000, CurrencyCode.KRW, ""))

    @Test fun parsesValidInput() {
        assertEquals(125_000L, Money.parseInput("125000", CurrencyCode.UZS))
        assertEquals(1_250L, Money.parseInput("12.5", CurrencyCode.USD))
        assertEquals(1_205L, Money.parseInput("12.05", CurrencyCode.USD))
    }

    @Test fun rejectsInvalidInput() {
        assertNull(Money.parseInput("", CurrencyCode.UZS))
        assertNull(Money.parseInput("1.005", CurrencyCode.USD))
        assertNull(Money.parseInput("1.5", CurrencyCode.UZS))
        assertNull(Money.parseInput("99999999999999", CurrencyCode.UZS)) // 14 digits
    }

    @Test fun keypadRespectsCurrencyRules() {
        var t = ""
        "0012.345".forEach { t = Money.applyKey(t, it, CurrencyCode.USD) }
        assertEquals("12.34", t)
        t = ""
        "5.7".forEach { t = Money.applyKey(t, it, CurrencyCode.UZS) }
        assertEquals("57", t)
        assertEquals("12", Money.applyKey("123", '⌫', CurrencyCode.UZS))
    }
}
