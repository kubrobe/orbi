package com.kubrobe.orbi.domain

/** An amount and a short description heard from the user ("coffee 15 thousand"). Either may be missing. */
data class VoiceEntry(val amountMinor: Long?, val note: String?)

/**
 * Turns the text from speech recognition into an amount and a note. Recognizers usually write numbers
 * as digits; this also understands "15 thousand", "15 ming", "15 тысяч", "15k" and "2 million".
 * Pure Kotlin so it can be unit-tested.
 */
object VoiceParser {
    private val NUMBER = Regex("""(\d[\d \u00A0]*(?:[.,]\d+)?)(?:\s*(k|тыс\p{L}*|ming|thousand|mln|млн|миллион\p{L}*|million)(?![\p{L}\p{N}]))?""", RegexOption.IGNORE_CASE)
    private const val MAX_NOTE = 60

    fun parse(text: String, currency: CurrencyCode): VoiceEntry {
        val spoken = text.trim()
        if (spoken.isEmpty()) return VoiceEntry(null, null)
        val match = NUMBER.findAll(spoken).mapNotNull { m ->
            val digits = m.groupValues[1].replace(" ", "").replace(" ", "")
            if (digits.count { it.isDigit() } > 12) return@mapNotNull null
            val base = AmountText.parse(digits, currency) ?: return@mapNotNull null
            val factor = when (m.groupValues[2].lowercase()) {
                "" -> 1L
                "k", "ming", "thousand" -> 1_000L
                "mln", "million" -> 1_000_000L
                else -> if (m.groupValues[2].lowercase().startsWith("тыс")) 1_000L else 1_000_000L
            }
            val total = runCatching { Math.multiplyExact(base, factor) }.getOrNull() ?: return@mapNotNull null
            m to total
        }.firstOrNull()
        val note = (if (match != null) spoken.removeRange(match.first.range) else spoken)
            .replace(Regex("\\s+"), " ").trim(' ', ',', '.', '-', ':')
            .takeIf { it.isNotEmpty() }?.take(MAX_NOTE)
        return VoiceEntry(match?.second, note)
    }
}
