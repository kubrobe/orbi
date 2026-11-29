package com.kubrobe.orbi.domain

/** Which text-message senders Orbi may read. Everything else is ignored without looking at the text. */
object SmsFilter {
    const val MAX_SENDER_LENGTH = 20
    const val MAX_SENDERS = 12

    /** Common Uzbek card senders; the user can change the list. */
    val DEFAULT_SENDERS: Set<String> = setOf("HUMOCARD", "UZCARD", "HUMO")

    /** Upper-case, no spaces: "Humo Card " and "HUMOCARD" are the same sender. */
    fun clean(raw: String): String = raw.filter { !it.isWhitespace() }.uppercase().take(MAX_SENDER_LENGTH)

    fun matches(allowed: Set<String>, address: String?): Boolean {
        val a = clean(address ?: return false)
        return a.isNotEmpty() && allowed.any { clean(it) == a }
    }
}
