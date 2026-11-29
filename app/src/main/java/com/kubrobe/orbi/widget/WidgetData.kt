package com.kubrobe.orbi.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.kubrobe.orbi.OrbiApp
import com.kubrobe.orbi.R
import com.kubrobe.orbi.data.OverviewMath
import com.kubrobe.orbi.data.db.CategoryEntity
import com.kubrobe.orbi.data.db.TxType
import com.kubrobe.orbi.data.db.WalletEntity
import com.kubrobe.orbi.domain.BudgetMath
import com.kubrobe.orbi.domain.Money
import com.kubrobe.orbi.ui.components.categoryNameRes
import com.kubrobe.orbi.ui.theme.glassColorsFor
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.ZoneId

/** Colours for the widget, taken from the app's accent theme (dark or light follows the phone). */
data class WidgetColors(
    val accent: Color,
    val onAccent: Color,
    val text: Color,
    val textSecondary: Color,
    val warning: Color,
)

data class QuickCategory(val id: Long, val label: String)

/** Ready-to-show text for the widget. Amounts are already "••••" when hidden. */
data class WidgetSnapshot(
    val colors: WidgetColors,
    val totalLabel: String,
    val total: String,
    val spentLabel: String,
    val spentToday: String,
    val safeLabel: String,
    /** Null when no budget is set. */
    val safeToday: String?,
    val overToday: Boolean,
    /** Ring picture of how much of the period's budget is used; null when no budget or amounts are hidden. */
    val ring: Bitmap?,
    val wallets: List<Pair<String, String>>,
    val quickCategories: List<QuickCategory>,
    /** Last expenses: category name to amount. */
    val recent: List<Pair<String, String>>,
    val noExpensesLabel: String,
    val tapHideHint: String,
)

object WidgetData {
    private const val HIDDEN = "••••"
    private const val RING_DP = 48

    suspend fun load(context: Context): WidgetSnapshot {
        val c = (context.applicationContext as OrbiApp).container
        val settings = c.settings.settings.first()
        val wallets = c.repository.walletsWithBalance.first()
        val rates = c.rates.rates.first()
        val categories = c.repository.activeCategories.first()
        val recentTx = c.repository.recentTransactions(200).first()
        val today = LocalDate.now()
        val zone = ZoneId.systemDefault()
        val period = BudgetMath.periodFor(today, settings.budgetStartDay)
        val expenses = c.repository.expensesBetween(
            period.start.atStartOfDay(zone).toInstant().toEpochMilli(),
            period.endExclusive.atStartOfDay(zone).toInstant().toEpochMilli(),
        ).first()
        val o = OverviewMath.compute(wallets, expenses, settings, rates, today, zone)

        val dark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val g = glassColorsFor(settings.accent, dark)
        val colors = WidgetColors(g.accent, g.onAccent, g.textPrimary, g.textSecondary, g.expense)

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

        // The three categories used most in recent entries; filled up from the normal order so there are always three.
        val usage = recentTx.filter { it.type == TxType.EXPENSE }.mapNotNull { it.categoryId }.groupingBy { it }.eachCount()
        val quick = (categories.sortedByDescending { usage[it.id] ?: 0 }).take(3)
            .map { QuickCategory(it.id, categoryLabel(context, it)) }

        val byId = categories.associateBy { it.id }
        val recent = recentTx.filter { it.type == TxType.EXPENSE }.take(3).map { tx ->
            val name = tx.categoryId?.let { byId[it] }?.let { categoryLabel(context, it) } ?: context.getString(R.string.cat_other)
            name to fmt(tx.amountMinor, tx.currency)
        }

        val ring = if (budget != null && !hide) drawRing(context, budget.usedFraction, colors) else null

        return WidgetSnapshot(
            colors = colors,
            totalLabel = context.getString(R.string.home_total_balance),
            total = fmt(o.totalMain, settings.mainCurrency),
            spentLabel = context.getString(R.string.widget_spent_today),
            spentToday = fmt(o.spentTodayMain, settings.mainCurrency),
            safeLabel = context.getString(R.string.home_safe_today),
            safeToday = safeText,
            overToday = overToday,
            ring = ring,
            wallets = wallets.map { walletLabel(context, it.wallet) to fmt(it.balanceMinor, it.wallet.currency) },
            quickCategories = quick,
            recent = recent,
            noExpensesLabel = context.getString(R.string.widget_no_expenses),
            tapHideHint = context.getString(R.string.widget_tap_hide),
        )
    }

    /** Glance can't draw arcs, so the ring is a small picture: a faint track plus an arc and the percentage. */
    private fun drawRing(context: Context, used: Float, colors: WidgetColors): Bitmap {
        val density = context.resources.displayMetrics.density
        val size = (RING_DP * density).toInt().coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val stroke = 5f * density
        val rect = RectF(stroke / 2, stroke / 2, size - stroke / 2, size - stroke / 2)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            strokeCap = Paint.Cap.ROUND
        }
        paint.color = colors.textSecondary.copy(alpha = 0.28f).toArgb()
        canvas.drawArc(rect, 0f, 360f, false, paint)
        val over = used >= 1f
        paint.color = (if (over) colors.warning else colors.accent).toArgb()
        canvas.drawArc(rect, -90f, 360f * used.coerceIn(0.02f, 1f), false, paint)
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colors.text.toArgb()
            textSize = 12f * density
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        val pct = "${(used * 100).toInt().coerceAtMost(999)}%"
        canvas.drawText(pct, size / 2f, size / 2f - (text.ascent() + text.descent()) / 2f, text)
        return bmp
    }

    private fun categoryLabel(context: Context, c: CategoryEntity): String =
        c.customName ?: context.getString(categoryNameRes(c.seedKey))

    private fun walletLabel(context: Context, w: WalletEntity): String = w.customName ?: context.getString(
        when (w.seedKey) {
            "card" -> R.string.seed_wallet_card
            "ewallet" -> R.string.seed_wallet_ewallet
            else -> R.string.seed_wallet_cash
        }
    )
}
