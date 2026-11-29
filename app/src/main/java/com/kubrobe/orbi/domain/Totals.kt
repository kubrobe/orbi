package com.kubrobe.orbi.domain

/** Result of adding up amounts in different currencies into one. */
data class Converted(val total: Long, val missingRates: Boolean)

/**
 * Sums (amount, currency) pairs into [target]. Amounts whose rate is missing are left out
 * and [Converted.missingRates] is set, so the UI can say the total is incomplete.
 */
fun RateTable.sumInto(target: CurrencyCode, items: List<Pair<Long, CurrencyCode>>): Converted {
    var total = 0L
    var missing = false
    for ((amount, currency) in items) {
        val c = convert(amount, currency, target)
        if (c == null) missing = true else total = Math.addExact(total, c)
    }
    return Converted(total, missing)
}
