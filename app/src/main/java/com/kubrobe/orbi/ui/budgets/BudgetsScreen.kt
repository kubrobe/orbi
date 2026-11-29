package com.kubrobe.orbi.ui.budgets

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
import com.kubrobe.orbi.ui.goals.GoalRing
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
private fun BudgetRowCard(row: BudgetRow, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val g = LocalGlass.current
    val item = row.item
    GlassCard(modifier.fillMaxWidth(), onClick = onClick) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            if (item != null) {
                val p = item.progress
                val color = statusColor(p.status)
                val percent = (p.fraction * 100).toInt()
                GoalRing(
                    fraction = p.fraction,
                    color = color,
                    track = g.glassBorderTop,
                    icon = categoryIcon(row.category.iconKey),
                    description = stringResource(R.string.budget_cd_used, percent),
                )
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(categoryName(row.category), style = MaterialTheme.typography.titleSmall, color = g.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        stringResource(R.string.budget_spent_of, money(p.spentMinor, item.budget.currency), money(p.limitMinor, item.budget.currency)),
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = g.textSecondary,
                    )
                    // Status is also said in words, never by colour alone.
                    val note = when (p.status) {
                        LimitStatus.OK -> stringResource(R.string.budget_left, money(p.remainingMinor, item.budget.currency))
                        LimitStatus.WARN -> stringResource(R.string.budget_warn_left, CategoryBudgetMath.WARN_PERCENT, money(p.remainingMinor, item.budget.currency))
                        LimitStatus.OVER -> stringResource(R.string.budget_over_by, money(-p.remainingMinor, item.budget.currency))
                    }
                    Text(note, style = MaterialTheme.typography.labelMedium, color = color)
                    if (item.missingRates) {
                        Text(stringResource(R.string.budget_missing_rates), style = MaterialTheme.typography.labelSmall, color = g.textSecondary)
                    }
                }
                Text("$percent%", style = MaterialTheme.typography.titleMedium.tabular(), color = color)
            } else {
                GoalRing(0f, g.textSecondary, g.glassBorderTop, categoryIcon(row.category.iconKey), categoryName(row.category))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(categoryName(row.category), style = MaterialTheme.typography.titleSmall, color = g.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(stringResource(R.string.budget_no_limit), style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
                }
                Text(stringResource(R.string.budget_set), style = MaterialTheme.typography.labelLarge, color = g.accent)
            }
        }
    }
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
