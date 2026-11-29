package com.kubrobe.orbi.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime

/**
 * Builds a fake page with the same column positions as a real Payme statement
 * (names and numbers are invented).
 */
class PaymeStatementParserTest {

    private class Page(val page: Int) {
        val words = mutableListOf<PdfWord>()
        fun w(x0: Float, x1: Float, y: Float, text: String) { words += PdfWord(page, x0, x1, y, text) }

        fun header() {
            w(26.7f, 44.1f, 36f, "To'lov"); w(45.8f, 64.4f, 36f, "sanasi")
            w(77.7f, 95.1f, 32f, "To'lov"); w(79.5f, 93.5f, 40f, "vaqti")
            w(110.1f, 144.4f, 32f, "Tranzaksiya"); w(122.5f, 132.1f, 40f, "turi")
            w(152.2f, 176.5f, 32f, "Yetkazib"); w(178.1f, 203.1f, 32f, "beruvchi"); w(170.5f, 184.8f, 40f, "nomi")
            w(209.2f, 233.5f, 32f, "Yetkazib"); w(235.2f, 260.1f, 32f, "beruvchi"); w(208.0f, 245.2f, 40f, "tashkilotning")
            w(266.2f, 283.6f, 36f, "To'lov"); w(285.3f, 307.3f, 36f, "miqdori")
            w(321.8f, 352.7f, 36f, "Kategoriya")
            w(370.1f, 387.1f, 32f, "Qabul"); w(388.7f, 411.3f, 32f, "qiluvchi")
            w(687.1f, 704.5f, 36f, "To'lov"); w(706.1f, 722.1f, 36f, "holati")
        }

        /** One statement row centered on [y]. Provider lines are placed above/on/below the main line. */
        fun row(
            y: Float, date: String, time: String, type: String,
            provider: List<String>, org: String, amount: List<String>, category: String, status: String = "To'langan",
        ) {
            w(30.6f, 61.2f, y, date)
            w(74.7f, 98.0f, y, time)
            w(118.0f, 136.6f, y, type)
            val startY = y - (provider.size - 1) * 3.9f
            provider.forEachIndexed { i, line -> w(158f, 200f, startY + i * 7.8f, line) }
            w(212f, 258f, y, org)
            var x = 273.4f
            amount.forEach { part -> val width = part.length * 3f; w(x, x + width, y, part); x += width + 1.7f }
            w(325.7f, 348.9f, y, category)
            w(375f, 410f, y - 3.6f, "Получатель:")
            w(481.5f, 528.8f, y, "986000******0000")
            w(691.6f, 717.7f, y, status)
        }
    }

    private fun samplePage(): List<PdfWord> = Page(1).apply {
        header()
        row(58f, "26-11-2026", "20:46:19", "Chiqim", listOf("Aliyev B."), "Aliyev B.", listOf("62", "682.00"), "перевод")
        row(81f, "26-11-2026", "20:43:45", "Kirim", listOf("Karimov D."), "Karimov D.", listOf("55", "000.00"), "перевод")
        row(104f, "23-11-2026", "13:22:41", "Chiqim", listOf("Supermarket -", "Chilonzor"), "MCHJ", listOf("2", "490.00"), "магазин")
        row(127f, "23-11-2026", "11:24:56", "Chiqim", listOf("UNIVERSITY"), "NOU", listOf("2", "525", "000.00"), "образование")
        row(150f, "22-11-2026", "10:00:00", "Chiqim", listOf("Cafe Test"), "OOO", listOf("9", "000.00"), "общепит", status = "Bekor qilingan")
    }.words

    @Test fun readsAllPaidRows() {
        val result = PaymeStatementParser.parse(samplePage())!!
        assertEquals(4, result.rows.size)
        assertEquals(1, result.skippedRows) // the cancelled one
    }

    @Test fun readsFieldsOfFirstRow() {
        val r = PaymeStatementParser.parse(samplePage())!!.rows.first()
        assertEquals(LocalDateTime.of(2026, 11, 26, 20, 46, 19), r.dateTime)
        assertEquals(CaptureDirection.EXPENSE, r.direction)
        assertEquals(62_682L, r.amountMinor)
        assertEquals("Aliyev B.", r.merchant)
        assertEquals("transfers", PaymeCategoryMap.seedKeyFor(r.categoryLabel))
    }

    @Test fun incomeAndWrappedMerchantAndBigAmounts() {
        val rows = PaymeStatementParser.parse(samplePage())!!.rows
        assertEquals(CaptureDirection.INCOME, rows[1].direction)
        assertEquals("Supermarket - Chilonzor", rows[2].merchant)
        assertEquals(2_525_000L, rows[3].amountMinor)
        assertEquals("education", PaymeCategoryMap.seedKeyFor(rows[3].categoryLabel))
    }

    @Test fun refsAreUnique() {
        val rows = PaymeStatementParser.parse(samplePage())!!.rows
        assertEquals(rows.size, rows.map { it.ref }.toSet().size)
    }

    @Test fun notAStatement() =
        assertNull(PaymeStatementParser.parse(listOf(PdfWord(1, 10f, 50f, 10f, "Hello"), PdfWord(1, 60f, 90f, 10f, "world"))))
}
