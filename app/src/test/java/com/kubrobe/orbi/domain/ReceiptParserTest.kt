package com.kubrobe.orbi.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReceiptParserTest {
    @Test fun takesAmountFromTotalLine() {
        val r = ReceiptParser.parse(
            listOf("KORZINKA MARKET", "Non 8 000", "Sut 12 500", "JAMI: 20 500", "Naqd 50 000", "Qaytim 29 500"),
            CurrencyCode.UZS,
        )
        assertEquals(20_500L, r.totalMinor)
        assertEquals("KORZINKA MARKET", r.merchant)
    }

    @Test fun readsAmountOnNextLine() {
        val r = ReceiptParser.parse(listOf("Cafe Demo", "Choy 5 000", "TOTAL", "5 000"), CurrencyCode.UZS)
        assertEquals(5_000L, r.totalMinor)
    }

    @Test fun lastTotalWinsAndSubtotalIsIgnored() {
        val r = ReceiptParser.parse(listOf("Shop", "Subtotal 90 000", "Total 100 000"), CurrencyCode.UZS)
        assertEquals(100_000L, r.totalMinor)
    }

    @Test fun fallsBackToLargestAmountAndSkipsDates() {
        val r = ReceiptParser.parse(listOf("Demo Store", "12.03.2025 14:30", "Item 3 000", "Item 7 500"), CurrencyCode.UZS)
        assertEquals(7_500L, r.totalMinor)
    }

    @Test fun skipsLongDigitRuns() {
        val r = ReceiptParser.parse(listOf("Demo", "Card 8600123456789012", "Total 4 000"), CurrencyCode.UZS)
        assertEquals(4_000L, r.totalMinor)
    }

    @Test fun emptyTextGivesNothing() {
        val r = ReceiptParser.parse(emptyList(), CurrencyCode.UZS)
        assertNull(r.totalMinor)
        assertNull(r.merchant)
    }
}
