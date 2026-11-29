package com.kubrobe.orbi.domain

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/**
 * Exchange rates as "how many UZS one unit of the currency costs" (CBU.uz official rates).
 * Rates are exact decimals (BigDecimal), never Double.
 */
data class RateTable(
    val uzsPerUnit: Map<CurrencyCode, BigDecimal>,
    /** CBU's own date for the rates, e.g. "28.11.2026". Empty when no rates were ever downloaded. */
    val rateDate: String = "",
    val fetchedAt: Long = 0L,
) {
    fun has(currency: CurrencyCode): Boolean = currency == CurrencyCode.UZS || uzsPerUnit[currency] != null

    /**
     * Converts [minor] units of [from] into minor units of [to], rounding half-up.
     * Returns null when a needed rate is missing — callers must show that, not guess.
     */
    fun convert(minor: Long, from: CurrencyCode, to: CurrencyCode): Long? {
        if (from == to) return minor
        val fromRate = rateOf(from) ?: return null
        val toRate = rateOf(to) ?: return null
        val major = BigDecimal.valueOf(minor).divide(BigDecimal.valueOf(from.factor), MathContext.DECIMAL128)
        val uzs = major.multiply(fromRate, MathContext.DECIMAL128)
        val targetMinor = uzs.divide(toRate, MathContext.DECIMAL128)
            .multiply(BigDecimal.valueOf(to.factor))
            .setScale(0, RoundingMode.HALF_UP)
        return runCatching { targetMinor.longValueExact() }.getOrNull()
    }

    private fun rateOf(c: CurrencyCode): BigDecimal? = if (c == CurrencyCode.UZS) BigDecimal.ONE else uzsPerUnit[c]

    companion object {
        val EMPTY = RateTable(emptyMap())

        /** Sanity bounds: a rate outside these is treated as corrupted data and rejected. */
        private val MIN_RATE = BigDecimal("0.0001")
        private val MAX_RATE = BigDecimal("10000000")

        /** Validates one CBU row: Rate is UZS per [nominal] units. Returns UZS per 1 unit, or null if implausible. */
        fun perUnit(rate: String, nominal: String): BigDecimal? {
            val r = rate.trim().toBigDecimalOrNull() ?: return null
            val n = nominal.trim().toBigDecimalOrNull() ?: return null
            if (n.signum() <= 0) return null
            val per = r.divide(n, MathContext.DECIMAL64)
            if (per < MIN_RATE || per > MAX_RATE) return null
            return per
        }

        /** Compact storage form: "USD=12017.70;KRW=9.00". */
        fun encode(rates: Map<CurrencyCode, BigDecimal>): String =
            rates.entries.joinToString(";") { "${it.key.name}=${it.value.toPlainString()}" }

        fun decode(text: String): Map<CurrencyCode, BigDecimal> =
            text.split(';').mapNotNull { part ->
                val (code, value) = part.split('=', limit = 2).takeIf { it.size == 2 } ?: return@mapNotNull null
                val currency = CurrencyCode.entries.firstOrNull { it.name == code } ?: return@mapNotNull null
                val v = value.toBigDecimalOrNull()?.takeIf { it.signum() > 0 } ?: return@mapNotNull null
                currency to v
            }.toMap()
    }
}
