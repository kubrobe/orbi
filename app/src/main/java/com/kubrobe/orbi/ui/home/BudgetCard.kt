package com.kubrobe.orbi.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kubrobe.orbi.R
import com.kubrobe.orbi.domain.BudgetStatus
import com.kubrobe.orbi.domain.BudgetSummary
import com.kubrobe.orbi.domain.CurrencyCode
import com.kubrobe.orbi.ui.components.IconBadge
import com.kubrobe.orbi.ui.components.animatedLong
import com.kubrobe.orbi.ui.components.money
import com.kubrobe.orbi.ui.theme.GlassCard
import com.kubrobe.orbi.ui.theme.GlassShapeLarge
import com.kubrobe.orbi.ui.theme.LocalGlass
import com.kubrobe.orbi.ui.theme.LocalReducedMotion
import com.kubrobe.orbi.ui.theme.tabular
import kotlin.math.roundToInt

/** "Safe to spend today" with a ring showing how much of the month's budget is used. */
@Composable
fun SafeToSpendCard(summary: BudgetSummary, currency: CurrencyCode, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val g = LocalGlass.current
    val over = summary.status == BudgetStatus.OVER_TODAY || summary.status == BudgetStatus.OVER_BUDGET
    val statusColor = when (summary.status) {
        BudgetStatus.ON_TRACK -> g.accent
        BudgetStatus.CAREFUL -> androidx.compose.ui.graphics.Color(0xFFF59E0B)
        BudgetStatus.OVER_TODAY, BudgetStatus.OVER_BUDGET -> g.expense
    }
    val ringColor by animateColorAsState(statusColor, label = "ringColor")
    val reduced = LocalReducedMotion.current
    val target = summary.usedFraction.coerceIn(0f, 1f)
    val progress by animateFloatAsState(
        targetValue = target,
        animationSpec = if (reduced) spring(stiffness = 10_000f) else spring(dampingRatio = 0.85f, stiffness = 60f),
        label = "ring",
    )
    val percent = (summary.usedFraction * 100).roundToInt()
    val ringDescription = stringResource(R.string.cd_budget_ring, percent)
    val safe = animatedLong(summary.safeToday)

    GlassCard(modifier.fillMaxWidth(), shape = GlassShapeLarge, onClick = onClick) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(84.dp).semantics { contentDescription = ringDescription }, contentAlignment = Alignment.Center) {
                    val track = g.glassBorderBottom
                    Canvas(Modifier.size(84.dp)) {
                        val stroke = 10.dp.toPx()
                        val inset = stroke / 2
                        val arcSize = Size(size.width - stroke, size.height - stroke)
                        drawArc(track, -90f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                        if (progress > 0f) {
                            drawArc(ringColor, -90f, 360f * progress, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                        }
                    }
                    Text("$percent%", style = MaterialTheme.typography.titleSmall.tabular(), color = g.textPrimary)
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.home_safe_today), style = MaterialTheme.typography.labelLarge, color = g.textSecondary)
                    Text(
                        if (safe >= 0) money(safe, currency)
                        else stringResource(R.string.home_over_today, money(-safe, currency)),
                        style = (if (safe >= 0) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleMedium).tabular(),
                        color = if (over) g.expense else g.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        pluralStringResource(R.plurals.days_left, summary.daysLeft, summary.daysLeft) + " · " +
                            if (summary.remaining >= 0) stringResource(R.string.home_left_this_month, money(summary.remaining, currency))
                            else stringResource(R.string.home_over_budget, money(-summary.remaining, currency)),
                        style = MaterialTheme.typography.bodySmall,
                        color = g.textSecondary,
                    )
                }
            }
            val warning = when (summary.status) {
                BudgetStatus.OVER_BUDGET -> R.string.home_warn_over_budget
                BudgetStatus.OVER_TODAY -> R.string.home_warn_over_today
                BudgetStatus.CAREFUL -> R.string.home_careful
                BudgetStatus.ON_TRACK -> null
            }
            AnimatedVisibility(visible = warning != null, enter = fadeIn() + expandVertically()) {
                if (warning != null) {
                    Row(
                        Modifier
                            .padding(top = 14.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(statusColor.copy(alpha = 0.16f))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Icon + text, so the warning never relies on color alone.
                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = statusColor, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(stringResource(warning), style = MaterialTheme.typography.bodySmall, color = g.textPrimary)
                    }
                }
            }
        }
    }
}

@Composable
fun SetBudgetCard(onSetBudget: () -> Unit, modifier: Modifier = Modifier) {
    val g = LocalGlass.current
    GlassCard(modifier.fillMaxWidth(), onClick = onSetBudget) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
            IconBadge(Icons.Rounded.Savings, g.accent)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.home_set_budget_title), style = MaterialTheme.typography.titleSmall, color = g.textPrimary)
                Spacer(Modifier.height(4.dp))
                Text(stringResource(R.string.home_set_budget_body), style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
                TextButton(onClick = onSetBudget, contentPadding = PaddingValues(0.dp)) {
                    Text(stringResource(R.string.home_set_budget_action), color = g.accent)
                }
            }
        }
    }
}
