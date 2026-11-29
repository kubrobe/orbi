package com.kubrobe.orbi.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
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
    viewModel: HistoryViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val g = LocalGlass.current
    val snackbar = LocalSnackbarHost.current
    val scope = rememberCoroutineScope()
    var pendingDeleteId by rememberSaveable { mutableStateOf<Long?>(null) }
    var viewingReceipt by rememberSaveable { mutableStateOf<String?>(null) }

    val deletedMessage = stringResource(R.string.history_deleted)
    val undoLabel = stringResource(R.string.action_undo)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "title") { ScreenTitle(stringResource(R.string.history_title)) }
        if (state.loaded && state.days.isEmpty()) {
            item(key = "empty") {
                EmptyState(
                    icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                    title = stringResource(R.string.history_empty_title),
                    body = stringResource(R.string.history_empty_body),
                    modifier = Modifier.enterAnimation(1),
                )
            }
        } else if (state.days.isNotEmpty()) {
            item(key = "hint") {
                Text(stringResource(R.string.history_hint_long_press), style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
            }
        }
        state.days.forEach { day ->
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
                TransactionRow(
                    tx = tx,
                    category = tx.categoryId?.let(state.categoriesById::get),
                    wallet = state.walletsById[tx.walletId],
                    onLongClick = { pendingDeleteId = tx.id },
                    onClick = tx.receiptPath?.let { name -> { viewingReceipt = name } },
                    modifier = Modifier.animateItem(),
                )
            }
        }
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
                }) { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteId = null }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}
