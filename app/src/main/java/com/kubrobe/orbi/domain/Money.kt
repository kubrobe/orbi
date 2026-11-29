package com.kubrobe.orbi.domain

/**
 * Money is always stored as a whole number of "minor units" (Long) plus a currency.
 * Never use Float/Double for money: 0.1 + 0.2 != 0.3.
 *
 * UZS and KRW are handled with 0 decimals (nobody pays in tiyin or jeon), USD with 2.
 */
enum class CurrencyCode(val decimals: Int, val symbol: String) {
    UZS(0, ""),
    KRW(0, "₩"),
    USD(2, "$");

    val factor: Long get() = pow10(decimals)
}

object Money {
    /** Largest amount accepted from user input: 9 999 999 999 999 (13 digits). Keeps sums far from Long overflow. */
    const val MAX_INPUT_WHOLE_DIGITS = 13

    private const val NBSP = ' '
    private const val MINUS = '−'

    /**
     * Formats [minor] for display, e.g. "125 000 so‘m", "₩12,000", "$12.50".
     * [uzsSuffix] comes from string resources so it is localized (so‘m / сум).
     */
    fun format(minor: Long, currency: CurrencyCode, uzsSuffix: String, signed: Boolean = false): String {
        val negative = minor < 0
        val abs = if (minor == Long.MIN_VALUE) Long.MAX_VALUE else kotlin.math.abs(minor)
        val whole = abs / currency.factor
        val frac = abs % currency.factor
        val groupSep = if (currency == CurrencyCode.UZS) NBSP else ','
        val wholeText = group(whole, groupSep)
        val number = if (currency.decimals > 0) {
            wholeText + "." + frac.toString().padStart(currency.decimals, '0')
        } else wholeText
        val sign = when {
            negative -> MINUS.toString()
            signed && minor > 0 -> "+"
            else -> ""
        }
        return when (currency) {
            CurrencyCode.UZS -> "$sign$number$NBSP$uzsSuffix"
            else -> "$sign${currency.symbol}$number"
        }
    }

    /** Formats the raw keypad text with grouping while typing ("125000" -> "125 000"). */
    fun formatInput(input: String, currency: CurrencyCode): String {
        if (input.isEmpty()) return "0"
        val parts = input.split('.', limit = 2)
        val whole = parts[0].ifEmpty { "0" }.toLongOrNull() ?: return input
        val groupSep = if (currency == CurrencyCode.UZS) NBSP else ','
        val grouped = group(whole, groupSep)
        return if (parts.size == 2) "$grouped.${parts[1]}" else grouped
    }

    /**
     * Parses keypad text into minor units. Returns null when the text is not a valid amount
     * for this currency (too many decimals, too many digits, empty). Zero is returned as 0;
     * callers must reject it explicitly.
     */
    fun parseInput(input: String, currency: CurrencyCode): Long? {
        if (input.isEmpty()) return null
        val parts = input.split('.')
        if (parts.size > 2) return null
        val wholePart = parts[0].ifEmpty { "0" }
        if (!wholePart.all { it.isDigit() }) return null
        if (wholePart.trimStart('0').length > MAX_INPUT_WHOLE_DIGITS) return null
        val fracPart = if (parts.size == 2) parts[1] else ""
        if (!fracPart.all { it.isDigit() }) return null
        if (fracPart.length > currency.decimals) return null
        val whole = wholePart.toLong()
        val frac = if (currency.decimals == 0) 0L else fracPart.padEnd(currency.decimals, '0').toLong()
        return whole * currency.factor + frac
    }

    /** Applies one keypad press to the current input text, enforcing currency rules. */
    fun applyKey(input: String, key: Char, currency: CurrencyCode): String {
        return when {
            key == '⌫' -> input.dropLast(1)
            key == '.' -> when {
                currency.decimals == 0 || input.contains('.') -> input
                input.isEmpty() -> "0."
                else -> "$input."
            }
            key.isDigit() -> {
                val candidate = if (input == "0") key.toString() else input + key
                val parts = candidate.split('.')
                when {
                    parts[0].length > MAX_INPUT_WHOLE_DIGITS -> input
                    parts.size == 2 && parts[1].length > currency.decimals -> input
                    else -> candidate
                }
            }
            else -> input
        }
    }

    private fun group(value: Long, sep: Char): String {
        val digits = value.toString()
        val sb = StringBuilder(digits.length + digits.length / 3)
        digits.forEachIndexed { index, c ->
            if (index > 0 && (digits.length - index) % 3 == 0) sb.append(sep)
            sb.append(c)
        }
        return sb.toString()
    }
}

internal fun pow10(n: Int): Long {
    var r = 1L
    repeat(n) { r *= 10 }
    return r
}
