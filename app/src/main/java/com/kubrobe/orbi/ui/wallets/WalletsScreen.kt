package com.kubrobe.orbi.ui.wallets

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import com.kubrobe.orbi.ui.components.sharedWalletCard
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import com.kubrobe.orbi.data.db.TransferEntity
import androidx.compose.foundation.layout.heightIn
import com.kubrobe.orbi.domain.Money
import com.kubrobe.orbi.domain.RateTable
import com.kubrobe.orbi.ui.LocalSnackbarHost
import com.kubrobe.orbi.ui.components.AmountField
import com.kubrobe.orbi.ui.components.GlassChip
import com.kubrobe.orbi.ui.components.SectionHeader
import com.kubrobe.orbi.ui.components.epochToLocalDate
import com.kubrobe.orbi.ui.components.dateLabel
import kotlinx.coroutines.launch

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kubrobe.orbi.R
import com.kubrobe.orbi.data.db.WalletType
import com.kubrobe.orbi.data.db.WalletWithBalance
import com.kubrobe.orbi.domain.CurrencyCode
import com.kubrobe.orbi.ui.AppViewModelProvider
import com.kubrobe.orbi.ui.components.IconBadge
import com.kubrobe.orbi.ui.components.ScreenTitle
import com.kubrobe.orbi.ui.components.enterAnimation
import com.kubrobe.orbi.ui.components.money
import com.kubrobe.orbi.ui.components.walletIcon
import com.kubrobe.orbi.ui.components.walletName
import com.kubrobe.orbi.ui.components.walletTypeLabel
import com.kubrobe.orbi.ui.theme.GlassCard
import com.kubrobe.orbi.ui.theme.LocalGlass
import com.kubrobe.orbi.ui.theme.accentFor
import com.kubrobe.orbi.ui.theme.tabular

@Composable
fun WalletsScreen(
    contentPadding: PaddingValues,
    onOpenWallet: (Long) -> Unit,
    visibilityScope: androidx.compose.animation.AnimatedVisibilityScope?,
    viewModel: WalletsViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val g = LocalGlass.current
    // -1 = closed, 0 = new wallet, >0 = editing that wallet id
    var editingId by rememberSaveable { mutableStateOf(-1L) }
    var transferring by rememberSaveable { mutableStateOf(false) }
    val snackbar = LocalSnackbarHost.current
    val scope = rememberCoroutineScope()
    val transferSaved = stringResource(R.string.transfer_saved)
    val transferDeleted = stringResource(R.string.transfer_deleted)
    val undoLabel = stringResource(R.string.action_undo)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "title") {
            ScreenTitle(stringResource(R.string.wallets_title)) {
                TextButton(onClick = { editingId = 0L }) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = g.accent)
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.wallets_add), color = g.accent)
                }
            }
        }
        items(state.wallets, key = { it.wallet.id }) { item ->
            val index = state.wallets.indexOf(item)
            WalletRow(
                item,
                onClick = { onOpenWallet(item.wallet.id) },
                onEdit = { editingId = item.wallet.id },
                modifier = Modifier.enterAnimation(index + 1).animateItem().sharedWalletCard(item.wallet.id, visibilityScope),
            )
        }
        if (state.wallets.size >= 2) {
            item(key = "transferButton") {
                androidx.compose.material3.OutlinedButton(
                    onClick = { transferring = true },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) {
                    Icon(Icons.Rounded.SwapHoriz, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.transfer_button))
                }
            }
        }
        if (state.transfers.isNotEmpty()) {
            item(key = "transfersHeader") { SectionHeader(stringResource(R.string.transfers_title)) }
            items(state.transfers.take(10), key = { "t${it.id}" }) { t ->
                TransferRow(
                    transfer = t,
                    wallets = state.wallets,
                    onDelete = {
                        viewModel.deleteTransfer(t.id) { removed ->
                            if (removed != null) scope.launch {
                                val result = snackbar.showSnackbar(transferDeleted, actionLabel = undoLabel, duration = SnackbarDuration.Short)
                                if (result == SnackbarResult.ActionPerformed) viewModel.restoreTransfer(removed)
                            }
                        }
                    },
                    modifier = Modifier.animateItem(),
                )
            }
        }
    }

    if (transferring) {
        TransferDialog(
            wallets = state.wallets,
            rates = state.rates,
            onDismiss = { transferring = false },
            onConfirm = { from, to, amount, arriving, showError ->
                viewModel.transfer(from, to, amount, arriving) { ok ->
                    if (ok) {
                        transferring = false
                        scope.launch { snackbar.showSnackbar(transferSaved) }
                    } else showError()
                }
            },
        )
    }

    if (editingId >= 0L) {
        val existing = state.wallets.firstOrNull { it.wallet.id == editingId }
        WalletEditorDialog(
            existing = existing,
            currencyLocked = existing != null && existing.wallet.id in state.currencyLocked,
            onDismiss = { editingId = -1L },
            onSave = { name, type, currency, initial ->
                viewModel.save(existing?.wallet?.id, name, type, currency, initial) { ok -> if (ok) editingId = -1L }
            },
            onArchive = existing?.let { e -> { viewModel.archive(e.wallet.id); editingId = -1L } },
        )
    }
}

@Composable
private fun WalletRow(item: WalletWithBalance, onClick: () -> Unit, onEdit: () -> Unit, modifier: Modifier = Modifier) {
    val g = LocalGlass.current
    GlassCard(modifier.fillMaxWidth(), onClick = onClick) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBadge(walletIcon(item.wallet.type), accentFor(item.wallet.colorIndex))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(walletName(item.wallet), style = MaterialTheme.typography.titleSmall, color = g.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${stringResource(walletTypeLabel(item.wallet.type))} · ${item.wallet.currency.name}",
                    style = MaterialTheme.typography.bodySmall,
                    color = g.textSecondary,
                )
            }
            Text(
                money(item.balanceMinor, item.wallet.currency),
                style = MaterialTheme.typography.titleMedium.tabular(),
                color = if (item.balanceMinor < 0) g.expense else g.textPrimary,
            )
            IconButton(onClick = onEdit) {
                Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.wallet_edit), tint = g.textSecondary)
            }
        }
    }
}

@Composable
private fun WalletEditorDialog(
    existing: WalletWithBalance?,
    currencyLocked: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, WalletType, CurrencyCode, Long) -> Unit,
    onArchive: (() -> Unit)?,
) {
    val g = LocalGlass.current
    val initialName = existing?.let { walletName(it.wallet) } ?: ""
    var name by rememberSaveable { mutableStateOf(initialName) }
    var type by rememberSaveable { mutableStateOf(existing?.wallet?.type ?: WalletType.CASH) }
    var currency by rememberSaveable { mutableStateOf(existing?.wallet?.currency ?: CurrencyCode.UZS) }
    // The field shows the wallet's balance right now; saving a different number resets the
    // balance "as of now" (earlier payments then stop affecting it).
    val startText = remember(existing) {
        existing?.let { e ->
            val minor = e.balanceMinor
            val c = e.wallet.currency
            if (minor <= 0L) "" else if (c.decimals == 0) minor.toString()
            else "${minor / c.factor}.${(minor % c.factor).toString().padStart(c.decimals, '0')}"
        } ?: ""
    }
    var balanceText by rememberSaveable { mutableStateOf(startText) }
    var balanceEdited by rememberSaveable { mutableStateOf(false) }
    var nameError by remember { mutableStateOf(false) }
    var amountError by remember { mutableStateOf(false) }
    var confirmArchive by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (existing == null) R.string.wallet_new else R.string.wallet_edit)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(40); nameError = false },
                    label = { Text(stringResource(R.string.wallet_name)) },
                    singleLine = true,
                    isError = nameError,
                    supportingText = { if (nameError) Text(stringResource(R.string.error_wallet_name)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(stringResource(R.string.wallet_type), style = MaterialTheme.typography.labelLarge, color = g.textSecondary)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WalletType.entries.forEach { t ->
                        GlassChip(stringResource(walletTypeLabel(t)), selected = t == type, onClick = { type = t }, icon = walletIcon(t))
                    }
                }
                Text(stringResource(R.string.wallet_currency), style = MaterialTheme.typography.labelLarge, color = g.textSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CurrencyCode.entries.forEach { c ->
                        GlassChip(
                            c.name,
                            selected = c == currency,
                            onClick = { if (!currencyLocked) { currency = c; amountError = false } },
                        )
                    }
                }
                OutlinedTextField(
                    value = balanceText,
                    onValueChange = { raw ->
                        // Forgiving input: ignore spaces/commas people type out of habit.
                        balanceText = raw.filter { it.isDigit() || it == '.' }.take(Money.MAX_INPUT_WHOLE_DIGITS + 3)
                        balanceEdited = true
                        amountError = false
                    },
                    label = { Text(stringResource(R.string.wallet_initial)) },
                    singleLine = true,
                    isError = amountError,
                    supportingText = {
                        Text(stringResource(if (amountError) R.string.error_amount_too_big else R.string.wallet_initial_help))
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (onArchive != null) {
                    TextButton(onClick = { confirmArchive = true }) {
                        Text(stringResource(R.string.wallet_archive), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val trimmed = name.trim()
                val unchanged = existing != null && !balanceEdited && currency == existing.wallet.currency
                val minor = when {
                    unchanged -> existing!!.wallet.initialBalanceMinor // keep the old "as of" moment
                    balanceText.isEmpty() -> 0L
                    else -> Money.parseInput(balanceText, currency)
                }
                nameError = trimmed.isEmpty()
                amountError = minor == null
                if (!nameError && minor != null) onSave(trimmed, type, currency, minor)
            }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )

    if (confirmArchive && onArchive != null) {
        AlertDialog(
            onDismissRequest = { confirmArchive = false },
            title = { Text(stringResource(R.string.wallet_archive)) },
            text = { Text(stringResource(R.string.wallet_archive_body)) },
            confirmButton = {
                TextButton(onClick = { confirmArchive = false; onArchive() }) {
                    Text(stringResource(R.string.wallet_archive), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmArchive = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

@Composable
private fun TransferRow(transfer: TransferEntity, wallets: List<WalletWithBalance>, onDelete: () -> Unit, modifier: Modifier = Modifier) {
    val g = LocalGlass.current
    val from = wallets.firstOrNull { it.wallet.id == transfer.fromWalletId }?.wallet
    val to = wallets.firstOrNull { it.wallet.id == transfer.toWalletId }?.wallet
    GlassCard(modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = g.accent)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "${from?.let { walletName(it) } ?: "?"} → ${to?.let { walletName(it) } ?: "?"}",
                    style = MaterialTheme.typography.titleSmall,
                    color = g.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    dateLabel(epochToLocalDate(transfer.occurredAt)),
                    style = MaterialTheme.typography.bodySmall,
                    color = g.textSecondary,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                val sameAmount = from != null && to != null && from.currency == to.currency
                Text(
                    money(transfer.fromAmountMinor, from?.currency ?: CurrencyCode.UZS),
                    style = MaterialTheme.typography.titleSmall.tabular(),
                    color = g.textPrimary,
                )
                if (!sameAmount && to != null) {
                    Text("→ " + money(transfer.toAmountMinor, to.currency), style = MaterialTheme.typography.bodySmall.tabular(), color = g.textSecondary)
                }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.transfer_delete_cd), tint = g.textSecondary)
            }
        }
    }
}

@Composable
private fun TransferDialog(
    wallets: List<WalletWithBalance>,
    rates: RateTable,
    onDismiss: () -> Unit,
    onConfirm: (from: Long, to: Long, amount: Long, arriving: Long?, showError: () -> Unit) -> Unit,
) {
    val g = LocalGlass.current
    var fromId by rememberSaveable { mutableStateOf(wallets.first().wallet.id) }
    var toId by rememberSaveable { mutableStateOf(wallets.first { it.wallet.id != wallets.first().wallet.id }.wallet.id) }
    var text by rememberSaveable { mutableStateOf("") }
    var arrivingText by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val from = wallets.firstOrNull { it.wallet.id == fromId } ?: wallets.first()
    val to = wallets.firstOrNull { it.wallet.id == toId && it.wallet.id != from.wallet.id } ?: wallets.first { it.wallet.id != from.wallet.id }
    val differentCurrency = from.wallet.currency != to.wallet.currency
    val errAmount = stringResource(R.string.error_amount)
    val errNotEnough = stringResource(R.string.transfer_error_not_enough)
    val errRate = stringResource(R.string.transfer_error_no_rate)
    val errFailed = stringResource(R.string.transfer_error_failed)

    val amountMinor = Money.parseInput(text, from.wallet.currency)
    val converted = if (differentCurrency && amountMinor != null && amountMinor > 0) rates.convert(amountMinor, from.wallet.currency, to.wallet.currency) else null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.transfer_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.transfer_from), style = MaterialTheme.typography.labelLarge, color = g.textSecondary)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    wallets.forEach { w ->
                        GlassChip(walletName(w.wallet), selected = w.wallet.id == from.wallet.id, onClick = { fromId = w.wallet.id; error = null }, icon = walletIcon(w.wallet.type))
                    }
                }
                Text(
                    stringResource(R.string.goal_available, money(from.balanceMinor, from.wallet.currency)),
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = g.textSecondary,
                )
                Text(stringResource(R.string.transfer_to), style = MaterialTheme.typography.labelLarge, color = g.textSecondary)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    wallets.filter { it.wallet.id != from.wallet.id }.forEach { w ->
                        GlassChip(walletName(w.wallet), selected = w.wallet.id == to.wallet.id, onClick = { toId = w.wallet.id; error = null }, icon = walletIcon(w.wallet.type))
                    }
                }
                AmountField(
                    value = text,
                    onValueChange = { text = it; error = null },
                    label = stringResource(R.string.recurring_amount),
                    currency = from.wallet.currency,
                    error = error,
                    helper = stringResource(R.string.transfer_not_spending),
                )
                if (differentCurrency) {
                    AmountField(
                        value = arrivingText,
                        onValueChange = { arrivingText = it },
                        label = stringResource(R.string.transfer_arrives),
                        currency = to.wallet.currency,
                        helper = converted?.let { stringResource(R.string.transfer_rate_hint, money(it, to.wallet.currency)) }
                            ?: stringResource(R.string.transfer_error_no_rate),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val minor = Money.parseInput(text, from.wallet.currency)
                val arriving = if (differentCurrency && arrivingText.isNotBlank()) Money.parseInput(arrivingText, to.wallet.currency) else null
                when {
                    minor == null || minor <= 0L -> error = errAmount
                    minor > from.balanceMinor -> error = errNotEnough
                    differentCurrency && arrivingText.isBlank() && converted == null -> error = errRate
                    differentCurrency && arrivingText.isNotBlank() && (arriving == null || arriving <= 0L) -> error = errAmount
                    else -> onConfirm(from.wallet.id, to.wallet.id, minor, arriving) { error = errFailed }
                }
            }) { Text(stringResource(R.string.transfer_confirm)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
