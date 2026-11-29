package com.kubrobe.orbi.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.kubrobe.orbi.ui.components.rememberHaptics
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.remember
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import com.kubrobe.orbi.data.db.TxType
import com.kubrobe.orbi.domain.Money
import com.kubrobe.orbi.ui.components.OrbiDateDialog
import com.kubrobe.orbi.ui.components.categoryName
import com.kubrobe.orbi.ui.components.dateLabel
import com.kubrobe.orbi.ui.components.walletName
import java.time.LocalDate
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kubrobe.orbi.R
import com.kubrobe.orbi.ui.AppViewModelProvider
import com.kubrobe.orbi.ui.LocalSnackbarHost
import com.kubrobe.orbi.ui.components.EmptyState
import com.kubrobe.orbi.ui.components.ScreenTitle
import com.kubrobe.orbi.ui.components.TransactionRow
import com.kubrobe.orbi.ui.components.dayLabel
import com.kubrobe.orbi.ui.components.enterAnimation
import com.kubrobe.orbi.ui.components.money
import com.kubrobe.orbi.ui.theme.LocalGlass
import com.kubrobe.orbi.ui.theme.tabular
import kotlinx.coroutines.launch

@Composable
fun HistoryScreen(
    contentPadding: PaddingValues,
    onEdit: (Long) -> Unit,
    viewModel: HistoryViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val g = LocalGlass.current
    val snackbar = LocalSnackbarHost.current
    val scope = rememberCoroutineScope()
    var pendingDeleteId by rememberSaveable { mutableStateOf<Long?>(null) }
    var viewingReceipt by rememberSaveable { mutableStateOf<String?>(null) }

    val uzsLabel = stringResource(R.string.currency_uzs)
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val categoryTexts = state.categoriesById.mapValues { (_, c) -> categoryName(c) }
    val shownDays = remember(state.days, filter, categoryTexts) {
        if (!filter.isActive) state.days
        else state.days.mapNotNull { day ->
            val kept = day.items.filter { filter.matches(it, categoryTexts[it.categoryId]) }
            if (kept.isEmpty()) null else day.withItems(kept)
        }
    }
    val shownCount = shownDays.sumOf { it.items.size }
    val spentByCurrency = remember(shownDays) {
        shownDays.flatMap { it.items }.filter { it.type == TxType.EXPENSE }
            .groupBy { it.currency }.mapValues { (_, l) -> l.sumOf { it.amountMinor } }
    }
    // money() is composable, so resolve the text here and not inside the lazy list scope.
    val spentText = spentByCurrency.entries.joinToString(" · ") { (c, v) -> Money.format(v, c, uzsLabel) }
    var pickingFrom by rememberSaveable { mutableStateOf(false) }
    var pickingTo by rememberSaveable { mutableStateOf(false) }

    val deletedMessage = stringResource(R.string.history_deleted)
    val undoLabel = stringResource(R.string.action_undo)

    fun deleteWithUndo(id: Long) {
        viewModel.delete(id) { removed ->
            scope.launch {
                val result = snackbar.showSnackbar(
                    message = deletedMessage,
                    actionLabel = undoLabel,
                    duration = SnackbarDuration.Long,
                )
                if (result == SnackbarResult.ActionPerformed) viewModel.restore(removed)
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "title") { ScreenTitle(stringResource(R.string.history_title)) }
        if (state.days.isNotEmpty()) {
            item(key = "filters") {
                HistoryFilters(
                    filter = filter,
                    state = state,
                    categoryTexts = categoryTexts,
                    onChange = viewModel::updateFilter,
                    onClear = viewModel::clearFilter,
                    onPickFrom = { pickingFrom = true },
                    onPickTo = { pickingTo = true },
                )
            }
            if (filter.isActive) {
                item(key = "summary") {
                    Text(
                        if (shownCount == 0) stringResource(R.string.history_no_results)
                        else stringResource(R.string.history_results_summary, shownCount) + if (spentText.isNotEmpty()) " · " + stringResource(R.string.history_results_spent, spentText) else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = g.textSecondary,
                    )
                }
            }
        }
        if (state.loaded && state.days.isEmpty()) {
            item(key = "empty") {
                EmptyState(
                    icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                    title = stringResource(R.string.history_empty_title),
                    body = stringResource(R.string.history_empty_body),
                    modifier = Modifier.enterAnimation(1),
                )
            }
        } else if (state.days.isNotEmpty() && !filter.isActive) {
            item(key = "hint") {
                Text(stringResource(R.string.history_hint_swipe), style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
            }
        }
        shownDays.forEach { day ->
            item(key = "day-${day.date}") {
                Row(
                    Modifier.fillMaxWidth().padding(top = 10.dp, start = 4.dp, end = 4.dp).animateItem(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(dayLabel(day.date), style = MaterialTheme.typography.titleSmall, color = g.textPrimary, modifier = Modifier.weight(1f))
                    day.net.forEach { (currency, net) ->
                        Text(
                            money(net, currency, signed = true),
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = g.textSecondary,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
            }
            items(day.items, key = { "tx-${it.id}" }) { tx ->
                SwipeRow(
                    onEdit = { onEdit(tx.id) },
                    onDelete = { deleteWithUndo(tx.id) },
                    modifier = Modifier.animateItem(),
                ) {
                    TransactionRow(
                        tx = tx,
                        category = tx.categoryId?.let(state.categoriesById::get),
                        wallet = state.walletsById[tx.walletId],
                        onLongClick = { pendingDeleteId = tx.id },
                        onClick = tx.receiptPath?.let { name -> { viewingReceipt = name } },
                    )
                }
            }
        }
    }

    if (pickingFrom) {
        OrbiDateDialog(
            initial = filter.from ?: filter.to ?: LocalDate.now(), min = null, max = filter.to,
            onDismiss = { pickingFrom = false },
            onPicked = { d -> pickingFrom = false; viewModel.updateFilter { it.copy(from = d) } },
        )
    }
    if (pickingTo) {
        OrbiDateDialog(
            initial = filter.to ?: filter.from ?: LocalDate.now(), min = filter.from, max = null,
            onDismiss = { pickingTo = false },
            onPicked = { d -> pickingTo = false; viewModel.updateFilter { it.copy(to = d) } },
        )
    }

    viewingReceipt?.let { name ->
        com.kubrobe.orbi.ui.components.ReceiptViewerDialog(name, viewModel::loadReceipt) { viewingReceipt = null }
    }

    pendingDeleteId?.let { id ->
        AlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            title = { Text(stringResource(R.string.delete_confirm_title)) },
            text = { Text(stringResource(R.string.delete_confirm_body)) },
            confirmButton = {
                TextButton(onClick = {
                    pendingDeleteId = null
                    deleteWithUndo(id)
                }) { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteId = null }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}


/** Search box plus a row of filter chips. Every chip toggles; the last chip clears everything. */
@Composable
private fun HistoryFilters(
    filter: com.kubrobe.orbi.domain.HistoryFilter,
    state: HistoryUiState,
    categoryTexts: Map<Long, String>,
    onChange: ((com.kubrobe.orbi.domain.HistoryFilter) -> com.kubrobe.orbi.domain.HistoryFilter) -> Unit,
    onClear: () -> Unit,
    onPickFrom: () -> Unit,
    onPickTo: () -> Unit,
) {
    val walletTexts = state.walletsById.mapValues { (_, w) -> walletName(w) }
    var categoryMenu by remember { mutableStateOf(false) }
    var walletMenu by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = filter.query,
            onValueChange = { v -> onChange { it.copy(query = v.take(60)) } },
            placeholder = { Text(stringResource(R.string.history_search_hint)) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (filter.query.isNotEmpty()) {
                    IconButton(onClick = { onChange { it.copy(query = "") } }) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.history_filter_clear))
                    }
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            modifier = Modifier.fillMaxWidth(),
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item(key = "expenses") {
                FilterChip(
                    selected = filter.type == TxType.EXPENSE,
                    onClick = { onChange { it.copy(type = if (it.type == TxType.EXPENSE) null else TxType.EXPENSE) } },
                    label = { Text(stringResource(R.string.history_filter_expenses)) },
                )
            }
            item(key = "topups") {
                FilterChip(
                    selected = filter.type == TxType.TOP_UP,
                    onClick = { onChange { it.copy(type = if (it.type == TxType.TOP_UP) null else TxType.TOP_UP) } },
                    label = { Text(stringResource(R.string.history_filter_topups)) },
                )
            }
            item(key = "category") {
                Box {
                    FilterChip(
                        selected = filter.categoryId != null,
                        onClick = { categoryMenu = true },
                        label = { Text(filter.categoryId?.let(categoryTexts::get) ?: stringResource(R.string.history_filter_category)) },
                    )
                    DropdownMenu(expanded = categoryMenu, onDismissRequest = { categoryMenu = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.history_filter_any)) },
                            onClick = { categoryMenu = false; onChange { it.copy(categoryId = null) } },
                        )
                        categoryTexts.forEach { (id, name) ->
                            DropdownMenuItem(
                                text = { Text(name) },
                                onClick = { categoryMenu = false; onChange { it.copy(categoryId = id) } },
                            )
                        }
                    }
                }
            }
            item(key = "wallet") {
                Box {
                    FilterChip(
                        selected = filter.walletId != null,
                        onClick = { walletMenu = true },
                        label = { Text(filter.walletId?.let { walletTexts[it] } ?: stringResource(R.string.history_filter_wallet)) },
                    )
                    DropdownMenu(expanded = walletMenu, onDismissRequest = { walletMenu = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.history_filter_any)) },
                            onClick = { walletMenu = false; onChange { it.copy(walletId = null) } },
                        )
                        walletTexts.forEach { (id, name) ->
                            DropdownMenuItem(
                                text = { Text(name) },
                                onClick = { walletMenu = false; onChange { it.copy(walletId = id) } },
                            )
                        }
                    }
                }
            }
            item(key = "from") {
                FilterChip(
                    selected = filter.from != null,
                    onClick = onPickFrom,
                    label = { Text(filter.from?.let { stringResource(R.string.history_filter_from_value, dateLabel(it)) } ?: stringResource(R.string.history_filter_from)) },
                )
            }
            item(key = "to") {
                FilterChip(
                    selected = filter.to != null,
                    onClick = onPickTo,
                    label = { Text(filter.to?.let { stringResource(R.string.history_filter_to_value, dateLabel(it)) } ?: stringResource(R.string.history_filter_to)) },
                )
            }
            if (filter.isActive) {
                item(key = "clear") {
                    TextButton(onClick = onClear) { Text(stringResource(R.string.history_filter_clear)) }
                }
            }
        }
    }
}


/**
 * Swipe right to edit (the row springs back and the edit screen opens), swipe left to delete (the row leaves
 * and the screen offers Undo). The coloured backing carries an icon, so colour is never the only cue.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeRow(
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val g = LocalGlass.current
    val haptics = rememberHaptics()
    val currentEdit by rememberUpdatedState(onEdit)
    val currentDelete by rememberUpdatedState(onDelete)
    val state = rememberSwipeToDismissBoxState(
        positionalThreshold = { total -> total * 0.35f },
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> { haptics.tick(); currentEdit(); false }
                SwipeToDismissBoxValue.EndToStart -> { haptics.confirm(); currentDelete(); true }
                SwipeToDismissBoxValue.Settled -> false
            }
        },
    )
    SwipeToDismissBox(
        state = state,
        modifier = modifier,
        backgroundContent = {
            val direction = state.dismissDirection
            val editing = direction == SwipeToDismissBoxValue.StartToEnd
            val deleting = direction == SwipeToDismissBoxValue.EndToStart
            val tint = when {
                editing -> g.accent
                deleting -> MaterialTheme.colorScheme.error
                else -> Color.Transparent
            }
            Box(
                Modifier.fillMaxSize().clip(RoundedCornerShape(20.dp)).background(tint.copy(alpha = 0.16f)).padding(horizontal = 24.dp),
                contentAlignment = if (editing) Alignment.CenterStart else Alignment.CenterEnd,
            ) {
                if (editing) Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.action_edit), tint = tint)
                if (deleting) Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.action_delete), tint = tint)
            }
        },
    ) { content() }
}
