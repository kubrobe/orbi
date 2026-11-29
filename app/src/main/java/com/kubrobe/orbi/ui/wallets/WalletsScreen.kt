package com.kubrobe.orbi.ui.wallets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.kubrobe.orbi.domain.Money
import com.kubrobe.orbi.ui.AppViewModelProvider
import com.kubrobe.orbi.ui.components.GlassChip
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
    viewModel: WalletsViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val g = LocalGlass.current
    // -1 = closed, 0 = new wallet, >0 = editing that wallet id
    var editingId by rememberSaveable { mutableStateOf(-1L) }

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
            WalletRow(item, onClick = { editingId = item.wallet.id }, modifier = Modifier.enterAnimation(index + 1).animateItem())
        }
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
private fun WalletRow(item: WalletWithBalance, onClick: () -> Unit, modifier: Modifier = Modifier) {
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
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = g.textSecondary)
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
