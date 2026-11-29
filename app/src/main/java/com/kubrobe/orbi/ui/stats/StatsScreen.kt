package com.kubrobe.orbi.ui.stats

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kubrobe.orbi.R
import com.kubrobe.orbi.domain.BudgetPeriod
import com.kubrobe.orbi.domain.CurrencyCode
import com.kubrobe.orbi.ui.AppViewModelProvider
import com.kubrobe.orbi.ui.components.EmptyState
import com.kubrobe.orbi.ui.components.IconBadge
import com.kubrobe.orbi.ui.components.ScreenTitle
import com.kubrobe.orbi.ui.components.categoryIcon
import com.kubrobe.orbi.ui.components.categoryName
import com.kubrobe.orbi.ui.components.currentLocale
import com.kubrobe.orbi.ui.components.enterAnimation
import com.kubrobe.orbi.ui.components.animatedLong
import com.kubrobe.orbi.ui.theme.display
import com.kubrobe.orbi.ui.components.money
import com.kubrobe.orbi.ui.theme.GlassCard
import com.kubrobe.orbi.ui.theme.GlassShapeLarge
import com.kubrobe.orbi.ui.theme.LocalGlass
import com.kubrobe.orbi.ui.theme.LocalReducedMotion
import com.kubrobe.orbi.ui.theme.accentFor
import com.kubrobe.orbi.ui.theme.tabular
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

@Composable
fun StatsScreen(
    contentPadding: PaddingValues,
    viewModel: StatsViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val g = LocalGlass.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "title") { ScreenTitle(stringResource(R.string.stats_title)) }
        item(key = "period") {
            PeriodSwitcher(state.period, canGoNext = !state.isCurrentPeriod, onPrev = viewModel::previous, onNext = viewModel::next)
        }
        item(key = "summary") {
            GlassCard(Modifier.fillMaxWidth().enterAnimation(1), shape = GlassShapeLarge) {
                Column(Modifier.padding(20.dp)) {
                    Text(stringResource(R.string.stats_spent), style = MaterialTheme.typography.labelLarge, color = g.textSecondary)
                    Text(money(animatedLong(state.total), state.currency), style = MaterialTheme.typography.displaySmall.display(), color = g.textPrimary, maxLines = 1)
                    state.budget?.let {
                        Text(stringResource(R.string.stats_budget_of, money(it, state.currency)), style = MaterialTheme.typography.bodyMedium, color = g.textSecondary)
                    }
                    if (state.missingRates) {
                        Spacer(Modifier.height(8.dp))
                        Text(stringResource(R.string.home_rates_missing), style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
                    }
                }
            }
        }

        if (state.loaded && state.total == 0L) {
            item(key = "empty") {
                EmptyState(
                    icon = Icons.Rounded.PieChart,
                    title = stringResource(R.string.stats_empty_title),
                    body = stringResource(R.string.stats_empty_body),
                    modifier = Modifier.enterAnimation(2),
                )
            }
        } else if (state.total > 0L) {
            item(key = "donut") { DonutCard(state, Modifier.enterAnimation(2)) }
            item(key = "daily") { DailyCard(state, Modifier.enterAnimation(3)) }
        }
    }
}

@Composable
private fun PeriodSwitcher(period: BudgetPeriod, canGoNext: Boolean, onPrev: () -> Unit, onNext: () -> Unit) {
    val g = LocalGlass.current
    val locale = currentLocale()
    val fmt = remember(locale) { DateTimeFormatter.ofPattern("d MMM", locale) }
    val label = "${period.start.format(fmt)} – ${period.endExclusive.minusDays(1).format(fmt)}"
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onPrev) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = stringResource(R.string.stats_prev), tint = g.textPrimary)
        }
        Text(label, style = MaterialTheme.typography.titleMedium, color = g.textPrimary, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
        IconButton(onClick = onNext, enabled = canGoNext) {
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = stringResource(R.string.stats_next),
                tint = if (canGoNext) g.textPrimary else g.textSecondary.copy(alpha = 0.4f),
            )
        }
    }
}

@Composable
private fun sliceColor(slice: CategorySlice): Color =
    if (slice.isRest || slice.category == null) LocalGlass.current.textSecondary else accentFor(slice.category.colorIndex)

@Composable
private fun DonutCard(state: StatsUiState, modifier: Modifier = Modifier) {
    val g = LocalGlass.current
    val reduced = LocalReducedMotion.current
    val sweep = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(state.period, state.total) {
        if (!reduced) {
            sweep.snapTo(0f)
            sweep.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
        }
    }
    val colors = state.slices.map { sliceColor(it) }
    val totalText = money(state.total, state.currency)
    val description = stringResource(R.string.cd_donut, totalText)
    val track = g.glassBorderBottom

    GlassCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp)) {
            Text(stringResource(R.string.stats_by_category), style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
            Spacer(Modifier.height(16.dp))
            Box(Modifier.fillMaxWidth().semantics { contentDescription = description }, contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(190.dp)) {
                    val stroke = 26.dp.toPx()
                    val inset = stroke / 2
                    val arcSize = Size(size.width - stroke, size.height - stroke)
                    drawArc(track, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
                    var start = -90f
                    val gap = if (state.slices.size > 1) 2.5f else 0f
                    state.slices.forEachIndexed { i, slice ->
                        val full = 360f * slice.share
                        val angle = (full * sweep.value - gap).coerceAtLeast(0f)
                        if (angle > 0f) {
                            drawArc(colors[i], start + gap / 2, angle, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Butt))
                        }
                        start += full * sweep.value
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(R.string.stats_spent), style = MaterialTheme.typography.labelMedium, color = g.textSecondary)
                    Text(totalText, style = MaterialTheme.typography.titleMedium.tabular(), color = g.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(120.dp), textAlign = TextAlign.Center)
                }
            }
            Spacer(Modifier.height(18.dp))
            // Table version of the chart: every category with amount and share (readable without color).
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                state.allCategories.forEach { slice -> LegendRow(slice, state.currency) }
            }
        }
    }
}

@Composable
private fun LegendRow(slice: CategorySlice, currency: CurrencyCode) {
    val g = LocalGlass.current
    val color = sliceColor(slice)
    val reduced = LocalReducedMotion.current
    val fill by animateFloatAsState(
        targetValue = slice.share.coerceIn(0.02f, 1f),
        animationSpec = if (reduced) snap() else tween(700, easing = FastOutSlowInEasing),
        label = "legend-share",
    )
    val name = when {
        slice.category != null -> categoryName(slice.category)
        else -> stringResource(R.string.cat_other)
    }
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        IconBadge(slice.category?.let { categoryIcon(it.iconKey) } ?: Icons.Rounded.MoreHoriz, color, size = 36.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.titleSmall, color = g.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            // Share bar
            Box(Modifier.padding(top = 6.dp).fillMaxWidth().height(6.dp).clip(CircleShape).background(g.glassBorderBottom)) {
                Box(Modifier.fillMaxWidth(fill).height(6.dp).clip(CircleShape).background(color))
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(money(slice.amount, currency), style = MaterialTheme.typography.titleSmall.tabular(), color = g.textPrimary)
            Text("${(slice.share * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall.tabular(), color = g.textSecondary)
        }
    }
}

@Composable
private fun DailyCard(state: StatsUiState, modifier: Modifier = Modifier) {
    val g = LocalGlass.current
    val reduced = LocalReducedMotion.current
    val grow = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(state.period, state.total) {
        if (!reduced) {
            grow.snapTo(0f)
            grow.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
        }
    }
    var selected by remember(state.period, state.total) { mutableStateOf<Int?>(null) }
    val today = LocalDate.now()
    val locale = currentLocale()
    val dayFmt = remember(locale) { DateTimeFormatter.ofPattern("d MMM", locale) }
    val maxDay = state.days.maxByOrNull { it.amount }
    val maxValue = maxOf(maxDay?.amount ?: 0L, state.dailyLimit ?: 0L, 1L)
    val activeDays = state.days.count { !it.date.isAfter(today) }.coerceAtLeast(1)
    val average = state.total / activeDays
    val highestText = maxDay?.let { money(it.amount, state.currency) } ?: ""
    val chartDescription = stringResource(R.string.cd_daily_chart, highestText)
    val barColor = g.accent
    val futureColor = g.glassBorderBottom
    val pastColor = g.accent.copy(alpha = 0.55f)
    val limitColor = g.expense

    GlassCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp)) {
            Text(stringResource(R.string.stats_daily), style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
            Spacer(Modifier.height(14.dp))
            Canvas(
                Modifier.fillMaxWidth().height(150.dp)
                    .semantics { contentDescription = chartDescription }
                    // Tap a bar to read its day and amount; tap again to clear.
                    .pointerInput(state.days) {
                        detectTapGestures { pos ->
                            val n = state.days.size.coerceAtLeast(1)
                            val index = (pos.x / (size.width.toFloat() / n)).toInt().coerceIn(0, n - 1)
                            selected = if (selected == index) null else index
                        }
                    },
            ) {
                val n = state.days.size.coerceAtLeast(1)
                val slot = size.width / n
                val barWidth = (slot * 0.62f).coerceAtLeast(2f)
                val radius = CornerRadius(barWidth / 2, barWidth / 2)
                state.days.forEachIndexed { i, day ->
                    // Bars rise one after another: each starts a little after the one before it.
                    val spread = 0.6f
                    val own = ((grow.value * (1f + spread)) - spread * i / n).coerceIn(0f, 1f)
                    val h = (day.amount.toFloat() / maxValue) * size.height * own
                    val color = when {
                        i == selected -> barColor
                        day.date == today -> barColor
                        day.date.isAfter(today) -> futureColor
                        selected != null -> pastColor.copy(alpha = 0.35f)
                        else -> pastColor
                    }
                    val x = i * slot + (slot - barWidth) / 2
                    if (day.amount > 0) {
                        val top = size.height - h.coerceAtLeast(barWidth)
                        if (color == barColor) {
                            // Highlighted bars fade from the accent into a second hue instead of one flat color.
                            drawRoundRect(
                                Brush.verticalGradient(listOf(g.accent, g.accent2), startY = top, endY = size.height),
                                Offset(x, top), Size(barWidth, h.coerceAtLeast(barWidth)), radius,
                            )
                        } else {
                            drawRoundRect(color, Offset(x, top), Size(barWidth, h.coerceAtLeast(barWidth)), radius)
                        }
                    } else {
                        drawRoundRect(futureColor, Offset(x, size.height - 3f), Size(barWidth, 3f), CornerRadius(1.5f, 1.5f))
                    }
                }
                state.dailyLimit?.let { limit ->
                    val y = size.height - (limit.toFloat() / maxValue) * size.height
                    drawLine(
                        limitColor,
                        Offset(0f, y),
                        Offset(size.width, y),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth()) {
                val days = state.days
                if (days.isNotEmpty()) {
                    Text(days.first().date.format(dayFmt), style = MaterialTheme.typography.labelSmall, color = g.textSecondary)
                    Spacer(Modifier.weight(1f))
                    Text(days[days.size / 2].date.format(dayFmt), style = MaterialTheme.typography.labelSmall, color = g.textSecondary)
                    Spacer(Modifier.weight(1f))
                    Text(days.last().date.format(dayFmt), style = MaterialTheme.typography.labelSmall, color = g.textSecondary)
                }
            }
            selected?.let { i ->
                state.days.getOrNull(i)?.let { day ->
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "${day.date.format(dayFmt)} · ${money(day.amount, state.currency)}",
                        style = MaterialTheme.typography.titleSmall.tabular(),
                        color = g.accent,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            state.dailyLimit?.let { limit ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(width = 16.dp, height = 2.dp).background(limitColor))
                    Spacer(Modifier.width(8.dp))
                    Text("${stringResource(R.string.stats_daily_limit)}: ${money(limit, state.currency)}", style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
                }
                Spacer(Modifier.height(4.dp))
            }
            Text(stringResource(R.string.stats_average, money(average, state.currency)), style = MaterialTheme.typography.bodySmall, color = g.textPrimary)
            if (maxDay != null && maxDay.amount > 0) {
                Text(
                    stringResource(R.string.stats_highest, maxDay.date.format(dayFmt), highestText),
                    style = MaterialTheme.typography.bodySmall,
                    color = g.textPrimary,
                )
            }
        }
    }
}
