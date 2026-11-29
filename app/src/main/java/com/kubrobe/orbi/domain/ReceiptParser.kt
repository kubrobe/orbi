package com.kubrobe.orbi.domain

/** What the scanner found on a receipt. Both fields are suggestions the user confirms. */
data class ReceiptScan(val totalMinor: Long?, val merchant: String?)

/**
 * Picks the total and the shop name out of the lines of text read from a receipt photo.
 * Pure Kotlin so it can be unit-tested; the text itself comes from on-device OCR.
 */
object ReceiptParser {
    private val TOTAL_WORDS = listOf(
        "total", "jami", "umumiy", "itogo", "итого", "итог", "жами", "к оплате", "to'lash", "tolash", "summa k", "amount due",
    )
    private val SKIP_WORDS = listOf(
        "subtotal", "ндс", "qqs", "vat", "nds", "сдача", "qaytim", "change", "наличн", "naqd", "скидк", "chegirma", "bonus", "бонус", "cash", "card",
    )
    private val AMOUNT = Regex("""\d{1,3}(?:[  .,]\d{3})+(?:[.,]\d{1,2})?|\d+(?:[.,]\d{1,2})?""")
    private val DATE_OR_TIME = Regex("""\d{1,2}[./-]\d{1,2}[./-]\d{2,4}|\d{1,2}:\d{2}""")

    fun parse(lines: List<String>, currency: CurrencyCode): ReceiptScan {
        val clean = lines.map { it.trim() }.filter { it.isNotEmpty() }.take(200)
        return ReceiptScan(totalMinor = findTotal(clean, currency), merchant = findMerchant(clean))
    }

    private fun amountsIn(line: String, currency: CurrencyCode): List<Long> {
        val withoutDates = DATE_OR_TIME.replace(line, " ")
        return AMOUNT.findAll(withoutDates).mapNotNull { m ->
            val token = m.value
            // Long digit runs are card numbers, tax ids or phone numbers, not prices.
            if (token.count { it.isDigit() } > 12) return@mapNotNull null
            AmountText.parse(token.replace(" ", "").replace(" ", ""), currency)
        }.toList()
    }

    private fun findTotal(lines: List<String>, currency: CurrencyCode): Long? {
        var keyed: Long? = null
        for ((i, line) in lines.withIndex()) {
            val lower = line.lowercase()
            if (SKIP_WORDS.any { it in lower } || TOTAL_WORDS.none { it in lower }) continue
            // The amount is on the same line, or on the next one when the receipt prints it in a column.
            val found = amountsIn(line, currency).maxOrNull()
                ?: lines.getOrNull(i + 1)?.let { amountsIn(it, currency).maxOrNull() }
            // Receipts print the total near the end, so the last match wins.
            if (found != null) keyed = found
        }
        if (keyed != null) return keyed
        return lines.flatMap { amountsIn(it, currency) }.maxOrNull()
    }

    private fun findMerchant(lines: List<String>): String? =
        lines.take(6).firstOrNull { line ->
            val letters = line.count { it.isLetter() }
            letters >= 3 && letters * 2 >= line.length && line.length <= 40
        }?.take(40)
}
