package com.kubrobe.orbi.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VoiceParserTest {
    @Test fun digitsAndNote() {
        val e = VoiceParser.parse("coffee 15000", CurrencyCode.UZS)
        assertEquals(15_000L, e.amountMinor)
        assertEquals("coffee", e.note)
    }

    @Test fun spokenGroupsWithSpaces() {
        val e = VoiceParser.parse("taksi 12 500", CurrencyCode.UZS)
        assertEquals(12_500L, e.amountMinor)
        assertEquals("taksi", e.note)
    }

    @Test fun thousandWords() {
        assertEquals(15_000L, VoiceParser.parse("non 15 ming", CurrencyCode.UZS).amountMinor)
        assertEquals(15_000L, VoiceParser.parse("такси 15 тысяч", CurrencyCode.UZS).amountMinor)
        assertEquals(15_000L, VoiceParser.parse("lunch 15k", CurrencyCode.UZS).amountMinor)
    }

    @Test fun millionWords() {
        assertEquals(2_000_000L, VoiceParser.parse("rent 2 million", CurrencyCode.UZS).amountMinor)
        assertEquals(2_000_000L, VoiceParser.parse("аренда 2 миллиона", CurrencyCode.UZS).amountMinor)
    }

    @Test fun noNumberKeepsNoteOnly() {
        val e = VoiceParser.parse("bread", CurrencyCode.UZS)
        assertNull(e.amountMinor)
        assertEquals("bread", e.note)
    }

    @Test fun emptyGivesNothing() {
        val e = VoiceParser.parse("  ", CurrencyCode.UZS)
        assertNull(e.amountMinor)
        assertNull(e.note)
    }
}
