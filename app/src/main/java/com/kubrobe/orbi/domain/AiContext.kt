package com.kubrobe.orbi.domain

import java.net.URI

/** Checks the address of the user's AI proxy. Only https, a real host, nothing hidden in the address. */
object AiUrl {
    /** The cleaned address without a trailing slash, or null when it can't be used. */
    fun normalize(input: String): String? {
        val text = input.trim().trimEnd('/')
        if (text.isEmpty() || text.length > 200) return null
        val uri = runCatching { URI(text) }.getOrNull() ?: return null
        if (uri.scheme != "https") return null
        if (uri.userInfo != null || uri.rawQuery != null || uri.rawFragment != null) return null
        val host = uri.host ?: return null
        if (!host.contains('.')) return null
        return text
    }

    const val MAX_TOKEN_LENGTH = 200
}

/**
 * Builds the text the AI gets to see for a chat question. Plain data only. By default that is category
 * totals; notes and amounts of single payments are added only when the user allowed it ([details] not null).
 */
object AiContext {
    const val MAX_LENGTH = 6000
    const val MAX_DETAIL_LINES = 40
    const val MAX_BALANCE_LINES = 12
    const val MAX_LIMIT_LINES = 20
    const val MAX_GOAL_LINES = 10

    /** Control characters and line breaks in notes could fake extra lines of "data", so they become spaces. */
    fun clean(text: String, max: Int = 80): String =
        text.replace(Regex("[\\u0000-\\u001f\\u007f]+"), " ").trim().take(max)

    fun build(
        periodLabel: String,
        totals: List<Pair<String, String>>,
        budgetLine: String?,
        details: List<Pair<String, String>>?,
        balances: List<Pair<String, String>> = emptyList(),
        totalBalance: String? = null,
        categoryLimits: List<Pair<String, String>> = emptyList(),
        goals: List<String> = emptyList(),
    ): String {
        val out = StringBuilder()
        out.append("Spending period: ").append(clean(periodLabel)).append('\n')
        if (budgetLine != null) out.append("Budget: ").append(clean(budgetLine)).append('\n')
        if (balances.isNotEmpty()) {
            out.append("Money on hand now (balance by kind of wallet, no names):\n")
            balances.take(MAX_BALANCE_LINES).forEach { (kind, amount) ->
                out.append("- ").append(clean(kind, 40)).append(": ").append(clean(amount, 40)).append('\n')
            }
            if (totalBalance != null) out.append("Total balance: ").append(clean(totalBalance, 40)).append('\n')
        }
        if (goals.isNotEmpty()) {
            out.append("Savings goals (read-only):\n")
            goals.take(MAX_GOAL_LINES).forEach { out.append("- ").append(clean(it, 160)).append('\n') }
        }
        out.append("Spent by category:\n")
        if (totals.isEmpty()) out.append("- nothing yet\n")
        totals.forEach { (name, amount) -> out.append("- ").append(clean(name, 40)).append(": ").append(clean(amount, 40)).append('\n') }
        if (categoryLimits.isNotEmpty()) {
            out.append("Category budget limits this period (spent of limit):\n")
            categoryLimits.take(MAX_LIMIT_LINES).forEach { (name, text) ->
                out.append("- ").append(clean(name, 40)).append(": ").append(clean(text, 80)).append('\n')
            }
        }
        if (details != null) {
            out.append("Recent payments (note: amount):\n")
            details.take(MAX_DETAIL_LINES).forEach { (note, amount) ->
                out.append("- ").append(clean(note)).append(": ").append(clean(amount, 40)).append('\n')
            }
        }
        return out.toString().take(MAX_LENGTH)
    }
}
