package com.kubrobe.orbi.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.kubrobe.orbi.LaunchAction
import com.kubrobe.orbi.MainActivity
import com.kubrobe.orbi.OrbiApp
import com.kubrobe.orbi.R
import kotlinx.coroutines.flow.first

/**
 * Home-screen widget. Colours follow the app's accent theme on a quiet black/white glass card.
 *  - 4×1: total, spent today and a + button
 *  - 2×2: total, wallets and a + button
 *  - 4×2: total, today's spend, budget ring, + button and the three most used categories
 *  - 4×4: all of the above plus wallets and the last three expenses
 * Tapping the total hides or shows the amounts.
 */
class OrbiWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(setOf(SLIM, SLIM_WIDE, SMALL, WIDE, TALL))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = WidgetData.load(context)
        provideContent { WidgetContent(context, snapshot) }
    }

    companion object {
        val SLIM = DpSize(110.dp, 40.dp)
        val SLIM_WIDE = DpSize(250.dp, 40.dp)
        val SMALL = DpSize(110.dp, 110.dp)
        val WIDE = DpSize(250.dp, 110.dp)
        val TALL = DpSize(250.dp, 250.dp)
    }
}

class OrbiWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = OrbiWidget()
}

/** Tap on the total: flips "hide amounts" for the widget and redraws it. */
class ToggleMaskAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val store = (context.applicationContext as OrbiApp).container.settings
        val masked = store.settings.first().widgetMasked
        store.setWidgetMasked(!masked)
        WidgetUpdater.refresh(context)
    }
}

/** Tap on the period chip: flips the spending ring between today and the budget month. */
class TogglePeriodAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val store = (context.applicationContext as OrbiApp).container.settings
        store.setWidgetRingMonth(!store.settings.first().widgetRingMonth)
        WidgetUpdater.refresh(context)
    }
}

private fun Color.cp() = ColorProvider(this)

@Composable
private fun WidgetContent(context: Context, s: WidgetSnapshot) {
    val size = LocalSize.current
    val slim = size.height < 100.dp
    val tall = size.height >= OrbiWidget.TALL.height
    val wide = size.width >= OrbiWidget.WIDE.width
    val openApp = actionStartActivity(Intent(context, MainActivity::class.java))
    Box(
        GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(R.drawable.widget_bg))
            .clickable(openApp)
            .padding(if (slim) 6.dp else 10.dp),
    ) {
        when {
            slim -> SlimLayout(context, s, showSpent = wide)
            tall -> TallLayout(context, s)
            wide -> WideLayout(context, s)
            else -> SmallLayout(context, s)
        }
    }
}

@Composable
private fun SlimLayout(context: Context, s: WidgetSnapshot, showSpent: Boolean) {
    Row(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        Column(GlanceModifier.defaultWeight().clickable(actionRunCallback<ToggleMaskAction>()).semantics { contentDescription = s.tapHideHint }) {
            Text(s.total, style = TextStyle(color = s.colors.text.cp(), fontSize = 16.sp, fontWeight = FontWeight.Bold), maxLines = 1)
        }
        if (showSpent) {
            Column(GlanceModifier.defaultWeight()) {
                Text(s.spentLabel, style = TextStyle(color = s.colors.textSecondary.cp(), fontSize = 10.sp), maxLines = 1)
                Text(s.spentToday, style = TextStyle(color = s.colors.text.cp(), fontSize = 13.sp, fontWeight = FontWeight.Medium), maxLines = 1)
            }
        }
        Spacer(GlanceModifier.width(6.dp))
        AddButton(context, s, wide = false, height = 36.dp)
    }
}

@Composable
private fun SmallLayout(context: Context, s: WidgetSnapshot) {
    Column(GlanceModifier.fillMaxSize()) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(GlanceModifier.defaultWeight()) { Total(s) }
            AddButton(context, s, wide = false)
        }
        Spacer(GlanceModifier.height(6.dp))
        WalletLines(s, max = 2)
    }
}

@Composable
private fun WideLayout(context: Context, s: WidgetSnapshot) {
    Column(GlanceModifier.fillMaxSize()) {
        Row(GlanceModifier.fillMaxWidth().defaultWeight(), verticalAlignment = Alignment.CenterVertically) {
            Column(GlanceModifier.defaultWeight()) {
                Total(s)
                SpentLine(s)
            }
            RingOrSafe(context, s)
        }
        Spacer(GlanceModifier.height(4.dp))
        QuickRow(context, s)
    }
}

@Composable
private fun TallLayout(context: Context, s: WidgetSnapshot) {
    Column(GlanceModifier.fillMaxSize()) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(GlanceModifier.defaultWeight()) {
                Total(s)
                SpentLine(s)
            }
            RingOrSafe(context, s)
        }
        Spacer(GlanceModifier.height(4.dp))
        WalletLines(s, max = 2)
        Spacer(GlanceModifier.height(4.dp))
        RecentLines(s)
        Spacer(GlanceModifier.defaultWeight())
        QuickRow(context, s)
    }
}

/** The tap target for hide/show. */
@Composable
private fun Total(s: WidgetSnapshot) {
    Column(GlanceModifier.clickable(actionRunCallback<ToggleMaskAction>()).semantics { contentDescription = s.tapHideHint }) {
        Text(s.totalLabel, style = TextStyle(color = s.colors.textSecondary.cp(), fontSize = 12.sp), maxLines = 1)
        Text(s.total, style = TextStyle(color = s.colors.text.cp(), fontSize = 20.sp, fontWeight = FontWeight.Bold), maxLines = 1)
    }
}

@Composable
private fun SpentLine(s: WidgetSnapshot) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(s.spentLabel, style = TextStyle(color = s.colors.textSecondary.cp(), fontSize = 12.sp), maxLines = 1)
        Spacer(GlanceModifier.width(6.dp))
        Text(s.spentToday, style = TextStyle(color = s.colors.text.cp(), fontSize = 12.sp, fontWeight = FontWeight.Medium), maxLines = 1)
    }
}

/** Where the money went: period chip (toggle) + donut (opens Stats). Shown when there is no budget ring. */
@Composable
private fun SpendRing(context: Context, s: WidgetSnapshot, bmp: android.graphics.Bitmap) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            GlanceModifier
                .height(28.dp)
                .padding(horizontal = 4.dp)
                .clickable(actionRunCallback<TogglePeriodAction>())
                .semantics { contentDescription = s.periodToggleHint },
            contentAlignment = Alignment.Center,
        ) {
            Text(s.periodLabel, style = TextStyle(color = s.colors.textSecondary.cp(), fontSize = 11.sp, fontWeight = FontWeight.Medium), maxLines = 1)
        }
        Image(
            provider = ImageProvider(bmp),
            contentDescription = s.spendRingHint,
            modifier = GlanceModifier.size(52.dp)
                .clickable(actionStartActivity(MainActivity.intentFor(context, LaunchAction.STATS))),
            contentScale = ContentScale.Fit,
        )
    }
}

/** Budget ring when a budget is set; otherwise nothing. "Over" is still said in words (not colour alone). */
@Composable
private fun RingOrSafe(context: Context, s: WidgetSnapshot) {
    val ring = s.ring
    if (ring == null && s.spendRing != null) {
        SpendRing(context, s, s.spendRing)
    } else if (ring != null) {
        Image(
            provider = ImageProvider(ring),
            contentDescription = s.safeToday?.let { "${s.safeLabel}: $it" },
            modifier = GlanceModifier.size(48.dp),
            contentScale = ContentScale.Fit,
        )
    } else if (s.safeToday != null) {
        Column(horizontalAlignment = Alignment.End) {
            Text(s.safeLabel, style = TextStyle(color = s.colors.textSecondary.cp(), fontSize = 11.sp), maxLines = 1)
            Text(
                s.safeToday,
                style = TextStyle(color = (if (s.overToday) s.colors.warning else s.colors.text).cp(), fontSize = 13.sp, fontWeight = FontWeight.Medium),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun WalletLines(s: WidgetSnapshot, max: Int) {
    s.wallets.take(max).forEach { (name, amount) ->
        Row(GlanceModifier.fillMaxWidth().padding(vertical = 1.dp)) {
            Text(name, style = TextStyle(color = s.colors.textSecondary.cp(), fontSize = 12.sp), maxLines = 1, modifier = GlanceModifier.defaultWeight())
            Spacer(GlanceModifier.width(6.dp))
            Text(amount, style = TextStyle(color = s.colors.text.cp(), fontSize = 12.sp, fontWeight = FontWeight.Medium), maxLines = 1)
        }
    }
}

@Composable
private fun RecentLines(s: WidgetSnapshot) {
    if (s.recent.isEmpty()) {
        Text(s.noExpensesLabel, style = TextStyle(color = s.colors.textSecondary.cp(), fontSize = 12.sp), maxLines = 1)
        return
    }
    s.recent.forEach { (name, amount) ->
        Row(GlanceModifier.fillMaxWidth().padding(vertical = 1.dp)) {
            Text(name, style = TextStyle(color = s.colors.text.cp(), fontSize = 12.sp), maxLines = 1, modifier = GlanceModifier.defaultWeight())
            Spacer(GlanceModifier.width(6.dp))
            Text(amount, style = TextStyle(color = s.colors.textSecondary.cp(), fontSize = 12.sp), maxLines = 1)
        }
    }
}

/** "+" then the three most used categories; each opens the add screen with its category already chosen. */
@Composable
private fun QuickRow(context: Context, s: WidgetSnapshot) {
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        AddButton(context, s, wide = false, height = 40.dp)
        s.quickCategories.forEach { cat ->
            Spacer(GlanceModifier.width(6.dp))
            Box(
                GlanceModifier
                    .defaultWeight()
                    .height(40.dp)
                    .background(ImageProvider(R.drawable.widget_chip_bg))
                    .clickable(actionStartActivity(MainActivity.intentFor(context, LaunchAction.ADD_EXPENSE, cat.id)))
                    .semantics { contentDescription = "${context.getString(R.string.home_add_expense)}: ${cat.label}" },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    cat.label,
                    style = TextStyle(color = s.colors.text.cp(), fontSize = 11.sp, fontWeight = FontWeight.Medium),
                    maxLines = 1,
                    modifier = GlanceModifier.padding(horizontal = 4.dp),
                )
            }
        }
    }
}

/** At least 40dp tall; opens the add-expense screen (behind the lock if it's on). Fill follows the app accent. */
@Composable
private fun AddButton(context: Context, s: WidgetSnapshot, wide: Boolean, height: androidx.compose.ui.unit.Dp = 48.dp) {
    val label = context.getString(R.string.home_add_expense)
    Box(
        GlanceModifier
            .height(height)
            .then(if (wide) GlanceModifier.fillMaxWidth() else GlanceModifier.width(height))
            .clickable(actionStartActivity(MainActivity.intentFor(context, LaunchAction.ADD_EXPENSE)))
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Image(
            provider = ImageProvider(R.drawable.widget_button_bg),
            contentDescription = null,
            modifier = GlanceModifier.fillMaxSize(),
            contentScale = ContentScale.FillBounds,
            colorFilter = ColorFilter.tint(s.colors.accent.cp()),
        )
        Text("+", style = TextStyle(color = s.colors.onAccent.cp(), fontSize = 22.sp, fontWeight = FontWeight.Bold), maxLines = 1)
    }
}
