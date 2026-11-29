package com.kubrobe.orbi.domain

import com.kubrobe.orbi.data.db.TransactionEntity
import com.kubrobe.orbi.data.db.TxType
import java.time.LocalDate
import java.time.ZoneId

/** What the History screen is currently narrowed to. All fields optional; empty means "everything". */
data class HistoryFilter(
    val query: String = "",
    val type: TxType? = null,
    val categoryId: Long? = null,
    val walletId: Long? = null,
    val from: LocalDate? = null,
    val to: LocalDate? = null,
) {
    val isActive: Boolean
        get() = query.isNotBlank() || type != null || categoryId != null || walletId != null || from != null || to != null

    /**
     * Pure matching so it can be unit-tested. [categoryText] is the searchable text of the transaction's
     * category (custom name or localized name), supplied by the caller. [zone] turns timestamps into days.
     */
    fun matches(tx: TransactionEntity, categoryText: String?, zone: ZoneId = ZoneId.systemDefault()): Boolean {
        if (type != null && tx.type != type) return false
        if (categoryId != null && tx.categoryId != categoryId) return false
        if (walletId != null && tx.walletId != walletId) return false
        if (from != null || to != null) {
            val day = java.time.Instant.ofEpochMilli(tx.occurredAt).atZone(zone).toLocalDate()
            if (from != null && day.isBefore(from)) return false
            if (to != null && day.isAfter(to)) return false
        }
        val q = query.trim().lowercase()
        if (q.isEmpty()) return true
        if (tx.note?.lowercase()?.contains(q) == true) return true
        if (categoryText?.lowercase()?.contains(q) == true) return true
        // Amount search: "50000" or "12.5" matches the plain amount text.
        val amountText = java.math.BigDecimal.valueOf(tx.amountMinor).movePointLeft(tx.currency.decimals).stripTrailingZeros().toPlainString()
        return amountText.contains(q.replace(",", ".").replace(" ", ""))
    }
}
