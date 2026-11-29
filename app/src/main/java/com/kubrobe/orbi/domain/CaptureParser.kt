package com.kubrobe.orbi.domain

import java.math.BigDecimal
import java.math.RoundingMode

/** Which way money moved, as far as a notification or statement row can tell. */
enum class CaptureDirection { EXPENSE, INCOME, UNKNOWN }

data class ParsedPayment(
    val amountMinor: Long,
    val currency: CurrencyCode,
    val direction: CaptureDirection,
    /** Shop or person, when the notification names one. */
    val merchant: String?,
)

/** Turns written amounts ("62 682.00", "45387,00", "1,234,567.89", "10.000") into minor units. */
object AmountText {
    private val LIMIT = BigDecimal.valueOf(Long.MAX_VALUE / 1_000)

    fun parse(raw: String, currency: CurrencyCode): Long? {
        val s = raw.filter { it.isDigit() || it == '.' || it == ',' }
        if (s.isEmpty() || !s.first().isDigit()) return null
        val lastDot = s.lastIndexOf('.')
        val lastComma = s.lastIndexOf(',')
        val normalized = when {
            lastDot >= 0 && lastComma >= 0 ->
                if (lastDot > lastComma) s.replace(",", "") else s.replace(".", "").replace(',', '.')
            lastDot >= 0 || lastComma >= 0 -> {
                val sep = if (lastDot >= 0) '.' else ','
                val count = s.count { it == sep }
                val digitsAfter = s.length - s.lastIndexOf(sep) - 1
                // One separator followed by 1–2 digits is a decimal point; anything else groups thousands.
                if (count == 1 && digitsAfter in 1..2) s.replace(sep, '.') else s.replace(sep.toString(), "")
            }
            else -> s
        }
        val value = normalized.toBigDecimalOrNull() ?: return null
        if (value.signum() <= 0) return null
        val minor = value.movePointRight(currency.decimals).setScale(0, RoundingMode.HALF_UP)
        if (minor > LIMIT) return null
        return minor.toLong()
    }
}

/**
 * Reads payment notifications (Payme, Click, Uzum, ATTO, bank apps) written in Uzbek, Russian,
 * English or Korean. Pure Kotlin so it can be unit-tested.
 *
 * Safety rule: anything that looks like a verification code message is rejected before any
 * other processing, and callers must never store such text.
 */
object CaptureParser {

    fun normalize(s: String): String = s
        .replace(' ', ' ').replace(' ', ' ').replace(' ', ' ')
        .replace('‘', '\'').replace('’', '\'').replace('ʻ', '\'').replace('ʼ', '\'')
        .replace('`', '\'').replace('´', '\'')
        .replace('−', '-').replace('–', '-')
        .replace(Regex("\\s+"), " ")
        .trim()

    /** Word boundaries that also work for Cyrillic (plain \b is ASCII-only on the JVM). */
    private fun word(w: String) = "(?<![\\p{L}\\p{N}])$w(?![\\p{L}\\p{N}])"

    private val strongVerification = listOf(
        "<#>", "hech kimga", "do not share", "don't share", "never share", "никому не", "не сообщайте",
        "firibgar", "scammer", "мошенник",
    )
    private val confirmActions = listOf("confirm the", "tasdiqlash uchun", "для подтверждения", "подтвердите", "tasdiqlang")
    private val codeWord = Regex(listOf("kod", "kodi", "kodni", "code", "код", "кодом", "parol", "пароль", "password", "otp").joinToString("|") { word(it) })
    private val codeNumber = Regex("(?<!\\d)\\d{4,8}(?!\\d)")

    /** True for OTP / confirmation messages. These must be ignored and never stored. */
    fun isVerificationMessage(text: String): Boolean {
        val t = normalize(text).lowercase()
        if (strongVerification.any { it in t }) return true
        if (confirmActions.any { it in t }) return true
        return codeWord.containsMatchIn(t) && codeNumber.containsMatchIn(t)
    }

    private const val NUM = "(\\d{1,3}(?:[ .,]\\d{3})+(?:[.,]\\d{1,2})?|\\d+(?:[.,]\\d{1,2})?)"
    private const val UZS = "(?:so'?m|sum|сум|сўм|uzs)"
    private const val USD = "(?:usd|\\$)"
    private const val KRW = "(?:krw|₩|원|won|вон)"

    // amount followed by currency ("62 682 so'm", "₩" never comes after, but "12 000 원" does)
    private val numberThenCurrency = Regex("([+-]?) ?(?<![\\d.,])$NUM ?($UZS|$USD|$KRW)")
    // currency followed by amount ("$12.50", "₩12,000", "UZS 45 000")
    private val currencyThenNumber = Regex("($USD|$KRW|uzs) ?([+-]?) ?(?<![\\d.,])$NUM")

    private val balanceWords = listOf("balans", "qoldiq", "баланс", "остаток", "доступно", "balance", "available", "mavjud", "잔액")

    private val incomeOverride = listOf("qaytarildi", "возврат", "refund", "cashback", "keshbek", "кешбэк", "кэшбэк")
    private val strongIncome = listOf(
        "kirim", "tushdi", "tushum", "keldi", "sizga", "kartangizga", "hisobingizga", "to'ldirildi",
        "зачислен", "поступ", "пополнен", "получен", "received", "credited", "incoming", "입금",
    )
    private val strongExpense = listOf(
        "to'lov", "tolov", "xarid", "yechildi", "yechib olindi", "chiqim", "списан", "оплат", "покупк",
        "payment", "purchase", "paid", "debited", "spent", "withdraw", "결제", "출금", "승인",
    )
    private val genericTitles = listOf(
        "payme", "click", "uzum", "atto", "humo", "uzcard", "to'lov", "tolov", "payment", "оплата", "платеж", "платёж",
        "bildirishnoma", "уведомление", "notification", "xabar", "o'tkazma", "перевод", "transfer", "kirim", "chiqim",
    )

    private data class Found(val amount: Long, val currency: CurrencyCode, val sign: Char?, val start: Int)

    /**
     * @param appName the label of the app that posted the notification ("Payme", "ATTO").
     * @return null when the message is a verification code, or has no recognizable amount.
     */
    fun parse(title: String?, text: String, appName: String): ParsedPayment? {
        val fullOriginal = listOfNotNull(title, text).joinToString(" \n ")
        if (isVerificationMessage(fullOriginal)) return null
        val body = normalize(text)
        val lower = body.lowercase()
        val found = findAmount(lower) ?: findAmount(normalize(title ?: "").lowercase()) ?: return null

        val all = (normalize(title ?: "") + " " + body + " " + appName).lowercase()
        var direction = when {
            incomeOverride.any { it in all } -> CaptureDirection.INCOME
            found.sign == '-' -> CaptureDirection.EXPENSE
            found.sign == '+' -> CaptureDirection.INCOME
            else -> {
                val inc = strongIncome.any { it in all }
                val exp = strongExpense.any { it in all }
                when {
                    inc && !exp -> CaptureDirection.INCOME
                    exp && !inc -> CaptureDirection.EXPENSE
                    else -> CaptureDirection.UNKNOWN
                }
            }
        }
        // Topping up a transport card is spending money on transport, even if it says "to'ldirildi".
        if ("atto" in all && incomeOverride.none { it in all }) direction = CaptureDirection.EXPENSE

        return ParsedPayment(found.amount, found.currency, direction, merchantFrom(title, appName))
    }

    private fun findAmount(lower: String): Found? {
        val candidates = mutableListOf<Found>()
        numberThenCurrency.findAll(lower).forEach { m ->
            val currency = currencyOf(m.groupValues[3]) ?: return@forEach
            val amount = AmountText.parse(m.groupValues[2], currency) ?: return@forEach
            candidates += Found(amount, currency, m.groupValues[1].firstOrNull(), m.range.first)
        }
        currencyThenNumber.findAll(lower).forEach { m ->
            val currency = currencyOf(m.groupValues[1]) ?: return@forEach
            val amount = AmountText.parse(m.groupValues[3], currency) ?: return@forEach
            candidates += Found(amount, currency, m.groupValues[2].firstOrNull(), m.range.first)
        }
        return candidates
            .sortedBy { it.start }
            .firstOrNull { c ->
                val before = lower.substring((c.start - 30).coerceAtLeast(0), c.start)
                balanceWords.none { it in before }
            }
    }

    private fun currencyOf(token: String): CurrencyCode? = when {
        token.startsWith("so") || token == "sum" || token == "сум" || token == "сўм" || token == "uzs" -> CurrencyCode.UZS
        token == "usd" || token == "$" -> CurrencyCode.USD
        token == "krw" || token == "₩" || token == "원" || token == "won" || token == "вон" -> CurrencyCode.KRW
        else -> null
    }

    private fun merchantFrom(title: String?, appName: String): String? {
        val t = normalize(title ?: "")
        if (t.isEmpty()) return null
        val lower = t.lowercase()
        if (lower == appName.lowercase()) return null
        if (lower.any { it.isDigit() } && Regex("\\d{3}").containsMatchIn(lower)) return null
        val stripped = genericTitles.fold(lower) { acc, w -> acc.replace(w, " ") }.replace(Regex("[^\\p{L}\\p{N}]+"), "")
        if (stripped.isEmpty()) return null
        // "To'lov: Korzinka" → "Korzinka"
        val afterLabel = t.substringAfterLast(':', t).trim().ifEmpty { t }
        return afterLabel.take(60)
    }

    /** Stable key used to remember a category for a merchant ("Korzinka - GO" → "korzinka go"). */
    fun merchantKey(merchant: String): String =
        normalize(merchant).lowercase()
            .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
            .trim()
            .take(40)
}
