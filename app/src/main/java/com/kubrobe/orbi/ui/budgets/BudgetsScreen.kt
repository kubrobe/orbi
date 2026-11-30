package com.kubrobe.orbi.ui.budgets

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.kubrobe.orbi.ui.components.IconBadge
import com.kubrobe.orbi.ui.theme.GlassShapeLarge
import com.kubrobe.orbi.ui.theme.LocalReducedMotion
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DonutLarge
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kubrobe.orbi.R
import com.kubrobe.orbi.data.planning.CategoryBudgetProgress
import com.kubrobe.orbi.domain.CategoryBudgetMath
import com.kubrobe.orbi.domain.CurrencyCode
import com.kubrobe.orbi.domain.LimitStatus
import com.kubrobe.orbi.domain.Money
import com.kubrobe.orbi.ui.AppViewModelProvider
import com.kubrobe.orbi.ui.components.AmountField
import com.kubrobe.orbi.ui.components.BackTopBar
import com.kubrobe.orbi.ui.components.EmptyState
import com.kubrobe.orbi.ui.components.GlassChip
import com.kubrobe.orbi.ui.components.categoryIcon
import com.kubrobe.orbi.ui.components.categoryName
import com.kubrobe.orbi.ui.components.dateLabel
import com.kubrobe.orbi.ui.components.enterAnimation
import com.kubrobe.orbi.ui.components.money
import com.kubrobe.orbi.ui.components.plainAmount
import com.kubrobe.orbi.ui.theme.GlassCard
import com.kubrobe.orbi.ui.theme.LocalGlass
import com.kubrobe.orbi.ui.theme.accentFor
import com.kubrobe.orbi.ui.theme.tabular

private val Amber = Color(0xFFF59E0B)

@Composable
fun BudgetsScreen(
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    viewModel: BudgetsViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val g = LocalGlass.current
    var editingCategoryId by rememberSaveable { mutableStateOf(-1L) }
    var editingTotal by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "top") { BackTopBar(stringResource(R.string.budgets_title), onBack) }
        item(key = "period") {
            Text(
                stringResource(R.string.budgets_period, dateLabel(state.periodStart), dateLabel(state.periodEnd)),
                style = MaterialTheme.typography.bodyMedium,
                color = g.textSecondary,
            )
        }
        if (state.loaded) {
            item(key = "total") {
                TotalBudgetCard(state.overall, state.mainCurrency, onClick = { editingTotal = true }, modifier = Modifier.enterAnimation(0))
            }
        }
        if (state.loaded && state.rows.none { it.item != null }) {
            item(key = "empty") {
                EmptyState(
                    icon = Icons.Rounded.DonutLarge,
                    title = stringResource(R.string.budgets_empty_title),
                    body = stringResource(R.string.budgets_empty_body),
                    modifier = Modifier.enterAnimation(1),
                )
            }
        }
        items(state.rows, key = { it.category.id }) { row ->
            val index = state.rows.indexOf(row)
            BudgetRowCard(row, onClick = { editingCategoryId = row.category.id }, modifier = Modifier.enterAnimation(index + 1).animateItem())
        }
    }

    if (editingTotal) {
        TotalBudgetDialog(
            currency = state.mainCurrency,
            currentMinor = state.overall?.progress?.limitMinor,
            onDismiss = { editingTotal = false },
            onSave = { minor, showError ->
                viewModel.setOverall(minor, state.mainCurrency) { ok -> if (ok) editingTotal = false else showError() }
            },
        )
    }

    val editing = state.rows.firstOrNull { it.category.id == editingCategoryId }
    if (editing != null) {
        BudgetEditorDialog(
            row = editing,
            onDismiss = { editingCategoryId = -1L },
            onSave = { minor, currency, showError ->
                viewModel.setLimit(editing.category.id, minor, currency) { ok -> if (ok) editingCategoryId = -1L else showError() }
            },
            onClear = editing.item?.let { { viewModel.clear(editing.category.id); editingCategoryId = -1L } },
        )
    }
}

@Composable
private fun statusColor(status: LimitStatus): Color {
    val g = LocalGlass.current
    return when (status) {
        LimitStatus.OK -> g.accent
        LimitStatus.WARN -> Amber
        LimitStatus.OVER -> g.expense
    }
}

@Composable
private fun TotalBudgetCard(overall: OverallBudget?, currency: CurrencyCode, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val g = LocalGlass.current
    GlassCard(modifier.fillMaxWidth(), shape = GlassShapeLarge, onClick = onClick) {
        if (overall == null) {
            Column(Modifier.padding(20.dp)) {
                Text(stringResource(R.string.budget_total_title), style = MaterialTheme.typography.titleSmall, color = g.textPrimary)
                Text(stringResource(R.string.budget_total_empty), style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
                Text(stringResource(R.string.budget_set), style = MaterialTheme.typography.labelLarge, color = g.accent, modifier = Modifier.padding(top = 8.dp))
            }
        } else {
            val p = overall.progress
            val color = statusColor(p.status)
            val percent = (p.fraction * 100).toInt()
            Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                BudgetRing(p.fraction, color, g.glassBorderBottom, stringResource(R.string.budget_cd_used, percent)) {
                    Text("$percent%", style = MaterialTheme.typography.headlineSmall.tabular(), color = g.textPrimary)
                }
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.budget_total_title), style = MaterialTheme.typography.labelLarge, color = g.textSecondary)
                Text(
                    stringResource(R.string.budget_spent_of, money(p.spentMinor, currency), money(p.limitMinor, currency)),
                    style = MaterialTheme.typography.titleMedium.tabular(),
                    color = g.textPrimary,
                )
                val note = when (p.status) {
                    LimitStatus.OK -> stringResource(R.string.budget_left, money(p.remainingMinor, currency))
                    LimitStatus.WARN -> stringResource(R.string.budget_warn_left, CategoryBudgetMath.WARN_PERCENT, money(p.remainingMinor, currency))
                    LimitStatus.OVER -> stringResource(R.string.budget_over_by, money(-p.remainingMinor, currency))
                }
                Text(note, style = MaterialTheme.typography.labelMedium, color = color)
                if (overall.missingRates) {
                    Text(stringResource(R.string.budget_missing_rates), style = MaterialTheme.typography.labelSmall, color = g.textSecondary)
                }
            }
        }
    }
}

/** Big progress ring; [center] is drawn in the middle. [description] is read by TalkBack. */
@Composable
private fun BudgetRing(fraction: Float, color: Color, track: Color, description: String, center: @Composable () -> Unit) {
    val reduced = LocalReducedMotion.current
    val animated by animateColorAsState(color, label = "ringColor")
    val progress by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = if (reduced) spring(stiffness = 10_000f) else spring(dampingRatio = 0.85f, stiffness = 50f),
        label = "totalRing",
    )
    Box(Modifier.size(132.dp).semantics { contentDescription = description }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(132.dp)) {
            val w = 12.dp.toPx()
            val inset = w / 2
            val arc = Size(size.width - w, size.height - w)
            drawArc(track, -90f, 360f, false, Offset(inset, inset), arc, style = Stroke(w, cap = StrokeCap.Round))
            if (progress > 0f) {
                drawArc(animated, -90f, 360f * progress, false, Offset(inset, inset), arc, style = Stroke(w, cap = StrokeCap.Round))
            }
        }
        center()
    }
}

/** Slim progress bar; the colour never carries the status alone (the row also says it in words). */
@Composable
private fun SlimBar(fraction: Float, color: Color, track: Color, modifier: Modifier = Modifier) {
    val reduced = LocalReducedMotion.current
    val animatedColor by animateColorAsState(color, label = "barColor")
    val progress by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = if (reduced) spring(stiffness = 10_000f) else spring(dampingRatio = 0.9f, stiffness = 80f),
        label = "slimBar",
    )
    Box(modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(track)) {
        Box(Modifier.fillMaxWidth(progress).height(6.dp).clip(RoundedCornerShape(3.dp)).background(animatedColor))
    }
}

@Composable
private fun BudgetRowCard(row: BudgetRow, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val g = LocalGlass.current
    val item = row.item
    GlassCard(modifier.fillMaxWidth(), onClick = onClick) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(categoryIcon(row.category.iconKey), if (item != null) statusColor(item.progress.status) else g.textSecondary)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(categoryName(row.category), style = MaterialTheme.typography.titleSmall, color = g.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (item != null) {
                        Text(
                            stringResource(R.string.budget_spent_of, money(item.progress.spentMinor, item.budget.currency), money(item.progress.limitMinor, item.budget.currency)),
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = g.textSecondary,
                        )
                    } else {
                        Text(stringResource(R.string.budget_no_limit), style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
                    }
                }
                if (item != null) {
                    Text("${(item.progress.fraction * 100).toInt()}%", style = MaterialTheme.typography.titleMedium.tabular(), color = statusColor(item.progress.status))
                } else {
                    Text(stringResource(R.string.budget_set), style = MaterialTheme.typography.labelLarge, color = g.accent)
                }
            }
            if (item != null) {
                val p = item.progress
                val color = statusColor(p.status)
                SlimBar(p.fraction, color, g.glassBorderBottom, Modifier.padding(top = 12.dp))
                // Status is also said in words, never by colour alone.
                val note = when (p.status) {
                    LimitStatus.OK -> stringResource(R.string.budget_left, money(p.remainingMinor, item.budget.currency))
                    LimitStatus.WARN -> stringResource(R.string.budget_warn_left, CategoryBudgetMath.WARN_PERCENT, money(p.remainingMinor, item.budget.currency))
                    LimitStatus.OVER -> stringResource(R.string.budget_over_by, money(-p.remainingMinor, item.budget.currency))
                }
                Text(note, style = MaterialTheme.typography.labelMedium, color = color, modifier = Modifier.padding(top = 6.dp))
                if (item.missingRates) {
                    Text(stringResource(R.string.budget_missing_rates), style = MaterialTheme.typography.labelSmall, color = g.textSecondary)
                }
            }
        }
    }
}

@Composable
private fun TotalBudgetDialog(
    currency: CurrencyCode,
    currentMinor: Long?,
    onDismiss: () -> Unit,
    onSave: (Long, showError: () -> Unit) -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(currentMinor?.let { plainAmount(it, currency) } ?: "") }
    var error by remember { mutableStateOf<String?>(null) }
    val errAmount = stringResource(R.string.error_amount)
    val errSave = stringResource(R.string.budget_error_save)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.budget_total_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AmountField(
                    value = text,
                    onValueChange = { text = it; error = null },
                    label = stringResource(R.string.budget_monthly_limit),
                    currency = currency,
                    error = error,
                    helper = stringResource(R.string.budget_total_help, CategoryBudgetMath.WARN_PERCENT),
                )
                if (currentMinor != null) {
                    TextButton(onClick = { onSave(0L) { error = errSave } }) {
                        Text(stringResource(R.string.budget_remove), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val minor = Money.parseInput(text, currency)
                if (minor == null || minor <= 0L) error = errAmount else onSave(minor) { error = errSave }
            }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun BudgetEditorDialog(
    row: BudgetRow,
    onDismiss: () -> Unit,
    onSave: (Long, CurrencyCode, showError: () -> Unit) -> Unit,
    onClear: (() -> Unit)?,
) {
    val g = LocalGlass.current
    val existing = row.item?.budget
    var currency by rememberSaveable { mutableStateOf(existing?.currency ?: CurrencyCode.UZS) }
    var text by rememberSaveable { mutableStateOf(existing?.let { plainAmount(it.limitMinor, it.currency) } ?: "") }
    var error by remember { mutableStateOf<String?>(null) }
    val errAmount = stringResource(R.string.error_amount)
    val errSave = stringResource(R.string.budget_error_save)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.budget_for, categoryName(row.category))) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.wallet_currency), style = MaterialTheme.typography.labelLarge, color = g.textSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CurrencyCode.entries.forEach { c ->
                        GlassChip(c.name, selected = c == currency, onClick = { currency = c; error = null })
                    }
                }
                AmountField(
                    value = text,
                    onValueChange = { text = it; error = null },
                    label = stringResource(R.string.budget_monthly_limit),
                    currency = currency,
                    error = error,
                    helper = stringResource(R.string.budget_limit_help, CategoryBudgetMath.WARN_PERCENT),
                )
                if (onClear != null) {
                    TextButton(onClick = onClear) { Text(stringResource(R.string.budget_remove), color = MaterialTheme.colorScheme.error) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val minor = Money.parseInput(text, currency)
                if (minor == null || minor <= 0L) error = errAmount else onSave(minor, currency) { error = errSave }
            }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
