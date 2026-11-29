package com.kubrobe.orbi.widget

import android.content.Context
import com.kubrobe.orbi.OrbiApp
import com.kubrobe.orbi.R
import com.kubrobe.orbi.data.OverviewMath
import com.kubrobe.orbi.data.db.WalletEntity
import com.kubrobe.orbi.domain.BudgetMath
import com.kubrobe.orbi.domain.Money
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.ZoneId

/** Ready-to-show text for the widget. Amounts are already "••••" when hidden. */
data class WidgetSnapshot(
    val totalLabel: String,
    val total: String,
    val safeLabel: String,
    /** Null when no budget is set. */
    val safeToday: String?,
    val overToday: Boolean,
    val wallets: List<Pair<String, String>>,
)

object WidgetData {
    private const val HIDDEN = "••••"

    suspend fun load(context: Context): WidgetSnapshot {
        val c = (context.applicationContext as OrbiApp).container
        val settings = c.settings.settings.first()
        val wallets = c.repository.walletsWithBalance.first()
        val rates = c.rates.rates.first()
        val today = LocalDate.now()
        val zone = ZoneId.systemDefault()
        val period = BudgetMath.periodFor(today, settings.budgetStartDay)
        val expenses = c.repository.expensesBetween(
            period.start.atStartOfDay(zone).toInstant().toEpochMilli(),
            period.endExclusive.atStartOfDay(zone).toInstant().toEpochMilli(),
        ).first()
        val o = OverviewMath.compute(wallets, expenses, settings, rates, today, zone)

        val hide = settings.widgetAmountsHidden
        val som = context.getString(R.string.currency_uzs)
        fun fmt(minor: Long, currency: com.kubrobe.orbi.domain.CurrencyCode) =
            if (hide) HIDDEN else Money.format(minor, currency, som)

        val budget = o.budget
        val overToday = budget != null && budget.safeToday < 0
        val safeText = budget?.let {
            when {
                hide -> HIDDEN
                it.safeToday < 0 -> context.getString(R.string.widget_over_by, Money.format(-it.safeToday, settings.mainCurrency, som))
                else -> Money.format(it.safeToday, settings.mainCurrency, som)
            }
        }
        return WidgetSnapshot(
            totalLabel = context.getString(R.string.home_total_balance),
            total = fmt(o.totalMain, settings.mainCurrency),
            safeLabel = context.getString(R.string.home_safe_today),
            safeToday = safeText,
            overToday = overToday,
            wallets = wallets.map { walletLabel(context, it.wallet) to fmt(it.balanceMinor, it.wallet.currency) },
        )
    }

    private fun walletLabel(context: Context, w: WalletEntity): String = w.customName ?: context.getString(
        when (w.seedKey) {
            "card" -> R.string.seed_wallet_card
            "ewallet" -> R.string.seed_wallet_ewallet
            else -> R.string.seed_wallet_cash
        }
    )
}
