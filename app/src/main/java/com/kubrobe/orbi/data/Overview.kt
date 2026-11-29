package com.kubrobe.orbi.data

import com.kubrobe.orbi.data.db.TransactionEntity
import com.kubrobe.orbi.data.db.WalletWithBalance
import com.kubrobe.orbi.data.prefs.AppSettings
import com.kubrobe.orbi.domain.BudgetMath
import com.kubrobe.orbi.domain.BudgetSummary
import com.kubrobe.orbi.domain.RateTable
import com.kubrobe.orbi.domain.sumInto
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Total balance, today's spending and "safe to spend": shared by Home and the widget so they always agree. */
data class Overview(
    val totalMain: Long,
    val spentTodayMain: Long,
    /** Null when no budget is set. */
    val budget: BudgetSummary?,
    /** Some amounts couldn't be converted (no exchange rates yet). */
    val missingRates: Boolean,
)

object OverviewMath {
    /** [periodExpenses] = expenses of the current budget month. */
    fun compute(
        wallets: List<WalletWithBalance>,
        periodExpenses: List<TransactionEntity>,
        s: AppSettings,
        r: RateTable,
        today: LocalDate,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Overview {
        val main = s.mainCurrency
        val totals = r.sumInto(main, wallets.map { it.balanceMinor to it.wallet.currency })
        val (todayRows, earlierRows) = periodExpenses.partition {
            Instant.ofEpochMilli(it.occurredAt).atZone(zone).toLocalDate() == today
        }
        val spentToday = r.sumInto(main, todayRows.map { it.amountMinor to it.currency })
        val spentBefore = r.sumInto(main, earlierRows.map { it.amountMinor to it.currency })
        val budgetMain = if (s.hasBudget) r.convert(s.budgetMinor, s.budgetCurrency, main) else null
        val summary = budgetMain?.let {
            BudgetMath.summary(
                budget = it,
                spentBeforeToday = spentBefore.total,
                spentToday = spentToday.total,
                period = BudgetMath.periodFor(today, s.budgetStartDay),
                today = today,
            )
        }
        return Overview(
            totalMain = totals.total,
            spentTodayMain = spentToday.total,
            budget = summary,
            missingRates = totals.missingRates || spentToday.missingRates || spentBefore.missingRates ||
                (s.hasBudget && budgetMain == null),
        )
    }
}
