package com.kubrobe.orbi.ui.importer

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kubrobe.orbi.R
import com.kubrobe.orbi.data.capture.ImportItem
import com.kubrobe.orbi.data.capture.ImportStatus
import com.kubrobe.orbi.data.db.CategoryEntity
import com.kubrobe.orbi.domain.CaptureDirection
import com.kubrobe.orbi.domain.CurrencyCode
import com.kubrobe.orbi.ui.AppViewModelProvider
import com.kubrobe.orbi.ui.components.BackTopBar
import com.kubrobe.orbi.ui.components.EmptyState
import com.kubrobe.orbi.ui.components.GlassChip
import com.kubrobe.orbi.ui.components.IconBadge
import com.kubrobe.orbi.ui.components.categoryIcon
import com.kubrobe.orbi.ui.components.categoryName
import com.kubrobe.orbi.ui.components.currentLocale
import com.kubrobe.orbi.ui.components.money
import com.kubrobe.orbi.ui.components.walletIcon
import com.kubrobe.orbi.ui.components.walletName
import com.kubrobe.orbi.ui.theme.GlassCard
import com.kubrobe.orbi.ui.theme.GlassShapeSmall
import com.kubrobe.orbi.ui.theme.LocalGlass
import com.kubrobe.orbi.ui.theme.accentFor
import com.kubrobe.orbi.ui.theme.tabular
import java.time.format.DateTimeFormatter

@Composable
fun ImportScreen(
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onImported: (Int) -> Unit,
    viewModel: ImportViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val form = state.form
    val g = LocalGlass.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(viewModel::load) }
    val openPicker = { picker.launch(arrayOf("application/pdf")) }
    var categoryFor by rememberSaveable { mutableStateOf<String?>(null) } // row ref being edited

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "bar") { BackTopBar(stringResource(R.string.import_title), onBack) }

            when (form.phase) {
                ImportPhase.IDLE -> item(key = "how") { HowToCard(onChoose = openPicker) }
                ImportPhase.READING, ImportPhase.SAVING -> item(key = "progress") {
                    Row(Modifier.fillMaxWidth().padding(24.dp), verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(color = g.accent, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(stringResource(R.string.import_reading), color = g.textSecondary)
                    }
                }
                ImportPhase.ERROR -> item(key = "error") {
                    Column {
                        EmptyState(Icons.Rounded.ErrorOutline, stringResource(R.string.import_title), stringResource(R.string.import_error))
                        TextButton(onClick = openPicker) { Text(stringResource(R.string.import_choose_other), color = g.accent) }
                    }
                }
                ImportPhase.READY -> {
                    item(key = "summary") { SummaryCard(state, onChooseOther = openPicker) }
                    item(key = "wallet") {
                        if (state.wallets.isEmpty()) {
                            Text(stringResource(R.string.import_no_uzs_wallet), color = g.expense, style = MaterialTheme.typography.bodyMedium)
                        } else {
                            Column {
                                Text(stringResource(R.string.import_wallet), style = MaterialTheme.typography.labelLarge, color = g.textSecondary)
                                Spacer(Modifier.height(6.dp))
                                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    state.wallets.forEach { w ->
                                        GlassChip(walletName(w.wallet), selected = w.wallet.id == form.walletId, onClick = { viewModel.setWallet(w.wallet.id) }, icon = walletIcon(w.wallet.type))
                                    }
                                }
                            }
                        }
                    }
                    items(form.items, key = { it.row.ref }) { item ->
                        ImportRow(
                            item = item,
                            checked = item.row.ref in form.selected,
                            category = state.categoryFor(item)?.let { id -> state.categories.firstOrNull { it.id == id } },
                            onToggle = { viewModel.toggle(item.row.ref) },
                            onCategory = { categoryFor = item.row.ref },
                        )
                    }
                    item(key = "space") { Spacer(Modifier.height(72.dp)) }
                }
            }
        }

        if (form.phase == ImportPhase.READY && state.wallets.isNotEmpty()) {
            val count = state.selectedCount
            Row(
                Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(16.dp)
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clip(RoundedCornerShape(50))
                    .background(if (count > 0) g.accent else g.glassFillTop)
                    .clickable(enabled = count > 0, role = Role.Button) { viewModel.commit(onImported) }
                    .padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.import_add, count), style = MaterialTheme.typography.titleMedium, color = if (count > 0) g.onAccent else g.textSecondary)
            }
        }
    }

    val editing = categoryFor?.let { ref -> form.items.firstOrNull { it.row.ref == ref } }
    if (editing != null) {
        CategoryDialog(
            title = stringResource(R.string.import_pick_category, editing.row.merchant),
            categories = state.categories,
            selectedId = state.categoryFor(editing),
            onPick = { id -> viewModel.setCategory(editing.row.ref, id); categoryFor = null },
            onDismiss = { categoryFor = null },
        )
    }
}

@Composable
private fun HowToCard(onChoose: () -> Unit) {
    val g = LocalGlass.current
    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp)) {
            IconBadge(Icons.Rounded.Description, g.accent)
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.import_how_title), style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.import_how_body), style = MaterialTheme.typography.bodyMedium, color = g.textSecondary)
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.import_balance_note), style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clip(RoundedCornerShape(50))
                    .background(g.accent)
                    .clickable(role = Role.Button, onClick = onChoose),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.import_choose), style = MaterialTheme.typography.titleMedium, color = g.onAccent)
            }
        }
    }
}

@Composable
private fun SummaryCard(state: ImportUiState, onChooseOther: () -> Unit) {
    val g = LocalGlass.current
    val items = state.form.items
    val fmt = DateTimeFormatter.ofPattern("d MMM", currentLocale())
    val first = items.minOfOrNull { it.row.dateTime }
    val last = items.maxOfOrNull { it.row.dateTime }
    val newCount = items.count { it.status == ImportStatus.NEW }
    val already = items.count { it.status == ImportStatus.ALREADY_IN_ORBI }
    val maybe = items.count { it.status == ImportStatus.MAYBE_DUPLICATE }
    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp)) {
            Text(
                stringResource(R.string.import_summary, items.size, first?.format(fmt) ?: "", last?.format(fmt) ?: ""),
                style = MaterialTheme.typography.titleMedium,
                color = g.textPrimary,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                listOf(
                    stringResource(R.string.import_new, newCount),
                    stringResource(R.string.import_already, already),
                    stringResource(R.string.import_maybe, maybe),
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = g.textSecondary,
            )
            if (maybe > 0) {
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.import_maybe_hint), style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
            }
            TextButton(onClick = onChooseOther, contentPadding = PaddingValues(0.dp)) {
                Text(stringResource(R.string.import_choose_other), color = g.accent)
            }
        }
    }
}

@Composable
private fun ImportRow(
    item: ImportItem,
    checked: Boolean,
    category: CategoryEntity?,
    onToggle: () -> Unit,
    onCategory: () -> Unit,
) {
    val g = LocalGlass.current
    val row = item.row
    val isIncome = row.direction == CaptureDirection.INCOME
    val already = item.status == ImportStatus.ALREADY_IN_ORBI
    val fmt = DateTimeFormatter.ofPattern("d MMM, HH:mm", currentLocale())
    GlassCard(Modifier.fillMaxWidth(), shape = GlassShapeSmall) {
        Row(Modifier.padding(start = 4.dp, end = 12.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = checked,
                onCheckedChange = { onToggle() },
                enabled = !already,
                colors = CheckboxDefaults.colors(checkedColor = g.accent, checkmarkColor = g.onAccent, uncheckedColor = g.textSecondary),
            )
            Column(Modifier.weight(1f)) {
                Text(row.merchant, style = MaterialTheme.typography.titleSmall, color = if (already) g.textSecondary else g.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (already) "${row.dateTime.format(fmt)} · ${stringResource(R.string.import_already_label)}" else row.dateTime.format(fmt),
                    style = MaterialTheme.typography.bodySmall,
                    color = g.textSecondary,
                )
                if (!isIncome && !already) {
                    // Category: tap to change.
                    Row(
                        Modifier
                            .padding(top = 6.dp)
                            .heightIn(min = 36.dp)
                            .clip(RoundedCornerShape(50))
                            .background(g.glassFillTop)
                            .clickable(role = Role.Button, onClick = onCategory)
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (category != null) {
                            androidx.compose.material3.Icon(categoryIcon(category.iconKey), contentDescription = null, tint = accentFor(category.colorIndex), modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(categoryName(category), style = MaterialTheme.typography.labelMedium, color = g.textPrimary)
                        } else {
                            Text(stringResource(R.string.field_category), style = MaterialTheme.typography.labelMedium, color = g.textPrimary)
                        }
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    money(if (isIncome) row.amountMinor else -row.amountMinor, CurrencyCode.UZS, signed = isIncome),
                    style = MaterialTheme.typography.titleSmall.tabular(),
                    color = if (isIncome) g.income else g.textPrimary,
                )
                if (isIncome) {
                    androidx.compose.material3.Icon(Icons.Rounded.ArrowDownward, contentDescription = null, tint = g.income, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun CategoryDialog(
    title: String,
    categories: List<CategoryEntity>,
    selectedId: Long?,
    onPick: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val g = LocalGlass.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                categories.forEach { cat ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (cat.id == selectedId) g.accent.copy(alpha = 0.16f) else androidx.compose.ui.graphics.Color.Transparent)
                            .clickable(role = Role.RadioButton) { onPick(cat.id) }
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconBadge(categoryIcon(cat.iconKey), accentFor(cat.colorIndex), size = 32.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(categoryName(cat), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
