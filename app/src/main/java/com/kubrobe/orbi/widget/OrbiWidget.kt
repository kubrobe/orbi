package com.kubrobe.orbi.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.kubrobe.orbi.LaunchAction
import com.kubrobe.orbi.MainActivity
import com.kubrobe.orbi.R

/**
 * Home-screen widget: total, safe to spend today and wallet balances, with a "+ Expense" button.
 * Resizable from 2×2 (total + wallets) to 4×2 (adds safe to spend and a bigger button).
 * Glass look comes from drawable backgrounds that follow the phone's light/dark mode.
 */
class OrbiWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(setOf(SMALL, WIDE))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = WidgetData.load(context)
        provideContent { WidgetContent(context, snapshot) }
    }

    companion object {
        val SMALL = DpSize(110.dp, 110.dp)
        val WIDE = DpSize(250.dp, 110.dp)
    }
}

class OrbiWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = OrbiWidget()
}

private val textPrimary = ColorProvider(R.color.widget_text)
private val textSecondary = ColorProvider(R.color.widget_text_secondary)
private val warning = ColorProvider(R.color.widget_warning)
private val onAccent = ColorProvider(R.color.widget_on_accent)

@Composable
private fun WidgetContent(context: Context, s: WidgetSnapshot) {
    val wide = LocalSize.current.width >= OrbiWidget.WIDE.width
    val openApp = actionStartActivity(Intent(context, MainActivity::class.java))
    Box(
        GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(R.drawable.widget_bg))
            .clickable(openApp)
            .padding(12.dp),
    ) {
        if (wide) {
            Row(GlanceModifier.fillMaxSize()) {
                Column(GlanceModifier.defaultWeight()) {
                    Total(s)
                    Spacer(GlanceModifier.height(4.dp))
                    SafeLine(s)
                    Spacer(GlanceModifier.defaultWeight())
                    AddButton(context, wide = true)
                }
                Spacer(GlanceModifier.width(12.dp))
                Column(GlanceModifier.defaultWeight()) { WalletLines(s, max = 4) }
            }
        } else {
            Column(GlanceModifier.fillMaxSize()) {
                Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(GlanceModifier.defaultWeight()) { Total(s) }
                    AddButton(context, wide = false)
                }
                Spacer(GlanceModifier.height(6.dp))
                WalletLines(s, max = 2)
            }
        }
    }
}

@Composable
private fun Total(s: WidgetSnapshot) {
    Text(s.totalLabel, style = TextStyle(color = textSecondary, fontSize = 12.sp), maxLines = 1)
    Text(s.total, style = TextStyle(color = textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold), maxLines = 1)
}

@Composable
private fun SafeLine(s: WidgetSnapshot) {
    val safe = s.safeToday ?: return
    Text(s.safeLabel, style = TextStyle(color = textSecondary, fontSize = 12.sp), maxLines = 1)
    // "Over" is said in words (not by colour alone).
    Text(safe, style = TextStyle(color = if (s.overToday) warning else textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium), maxLines = 1)
}

@Composable
private fun WalletLines(s: WidgetSnapshot, max: Int) {
    s.wallets.take(max).forEach { (name, amount) ->
        Row(GlanceModifier.fillMaxWidth().padding(vertical = 2.dp)) {
            Text(name, style = TextStyle(color = textSecondary, fontSize = 12.sp), maxLines = 1, modifier = GlanceModifier.defaultWeight())
            Spacer(GlanceModifier.width(6.dp))
            Text(amount, style = TextStyle(color = textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium), maxLines = 1)
        }
    }
}

/** At least 48dp tall so it's easy to hit; opens the add-expense screen (behind the lock if it's on). */
@Composable
private fun AddButton(context: Context, wide: Boolean) {
    val label = context.getString(R.string.home_add_expense)
    Box(
        GlanceModifier
            .height(48.dp)
            .then(if (wide) GlanceModifier.fillMaxWidth() else GlanceModifier.width(48.dp))
            .background(ImageProvider(R.drawable.widget_button_bg))
            .clickable(actionStartActivity(MainActivity.intentFor(context, LaunchAction.ADD_EXPENSE)))
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            if (wide) "+  $label" else "+",
            style = TextStyle(color = onAccent, fontSize = if (wide) 14.sp else 22.sp, fontWeight = FontWeight.Bold),
            maxLines = 1,
        )
    }
}
