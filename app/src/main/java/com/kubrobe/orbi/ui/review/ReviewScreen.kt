package com.kubrobe.orbi.ui.review

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.AutoAwesome
import com.kubrobe.orbi.ui.components.aiProblemRes
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.kubrobe.orbi.data.db.CaptureEntity
import com.kubrobe.orbi.data.db.WalletWithBalance
import com.kubrobe.orbi.domain.CaptureDirection
import com.kubrobe.orbi.ui.AppViewModelProvider
import com.kubrobe.orbi.ui.LocalSnackbarHost
import com.kubrobe.orbi.ui.components.BackTopBar
import com.kubrobe.orbi.ui.components.EmptyState
import com.kubrobe.orbi.ui.components.GlassChip
import com.kubrobe.orbi.ui.components.IconBadge
import com.kubrobe.orbi.ui.components.categoryIcon
import com.kubrobe.orbi.ui.components.categoryName
import com.kubrobe.orbi.ui.components.dayLabel
import com.kubrobe.orbi.ui.components.epochToLocalDate
import com.kubrobe.orbi.ui.components.money
import com.kubrobe.orbi.ui.components.timeLabel
import com.kubrobe.orbi.ui.components.walletIcon
import com.kubrobe.orbi.ui.components.walletName
import com.kubrobe.orbi.ui.theme.GlassCard
import com.kubrobe.orbi.ui.theme.LocalGlass
import com.kubrobe.orbi.ui.theme.tabular
import kotlinx.coroutines.launch

@Composable
fun ReviewScreen(
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    viewModel: ReviewViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val aiMode by viewModel.aiMode.collectAsStateWithLifecycle()
    val asks by viewModel.asks.collectAsStateWithLifecycle()
    val categoryNames = state.categories.map { it.id to categoryName(it) }
    val snackbar = LocalSnackbarHost.current
    val scope = rememberCoroutineScope()
    val msgAdded = stringResource(R.string.review_added)
    val msgDismissed = stringResource(R.string.review_dismissed)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "bar") { BackTopBar(stringResource(R.string.review_title), onBack) }
        if (state.loaded && state.items.isEmpty()) {
            item(key = "empty") {
                EmptyState(Icons.Rounded.DoneAll, stringResource(R.string.review_empty_title), stringResource(R.string.review_empty_body))
            }
        }
        items(state.items, key = { it.capture.id }) { item ->
            ReviewCard(
                item = item,
                state = state,
                aiMode = aiMode,
                ask = asks[item.capture.id],
                onSuggest = { item.capture.merchant?.let { viewModel.suggest(item.capture.id, it, categoryNames) } },
                onAdd = { direction, categoryId, walletId, remember ->
                    viewModel.confirm(item.capture.id, direction, categoryId, walletId, remember) { ok ->
                        if (ok) scope.launch { snackbar.showSnackbar(msgAdded) }
                    }
                },
                onDismiss = {
                    viewModel.dismiss(item.capture.id)
                    scope.launch { snackbar.showSnackbar(msgDismissed) }
                },
                modifier = Modifier.animateItem(),
            )
        }
    }
}

/** Card wallet first: Payme and most apps spend from the bank card. */
private fun defaultWallet(wallets: List<WalletWithBalance>, capture: CaptureEntity): Long? {
    val matching = wallets.filter { it.wallet.currency == capture.currency }
    return (matching.firstOrNull { it.wallet.seedKey == "card" } ?: matching.firstOrNull())?.wallet?.id
}

@Composable
private fun ReviewCard(
    item: ReviewItem,
    state: ReviewUiState,
    aiMode: AiMode,
    ask: AiAsk?,
    onSuggest: () -> Unit,
    onAdd: (CaptureDirection, Long?, Long, Boolean) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val g = LocalGlass.current
    val c = item.capture
    var direction by remember(c.id) { mutableStateOf(item.suggestion.direction) }
    var categoryId by remember(c.id) { mutableStateOf(item.suggestion.categoryId) }
    var walletId by remember(c.id) { mutableStateOf(item.suggestion.walletId ?: defaultWallet(state.wallets, c)) }
    var rememberChoice by remember(c.id) { mutableStateOf(true) }
    var error by remember(c.id) { mutableStateOf<Int?>(null) }
    val wallets = state.wallets.filter { it.wallet.currency == c.currency }
    // A suggestion only fills the choice in; nothing is saved until the person taps Add.
    LaunchedEffect(ask) {
        if (ask is AiAsk.Suggested && categoryId == null) categoryId = ask.categoryId
    }

    GlassCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Header: who, where from, how much
            Row(verticalAlignment = Alignment.CenterVertically) {
                val icon = when (direction) {
                    CaptureDirection.EXPENSE -> Icons.Rounded.ArrowUpward
                    CaptureDirection.INCOME -> Icons.Rounded.ArrowDownward
                    CaptureDirection.UNKNOWN -> Icons.Rounded.HelpOutline
                }
                IconBadge(icon, if (direction == CaptureDirection.INCOME) g.income else g.accent)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(c.merchant ?: c.sourceName, style = MaterialTheme.typography.titleSmall, color = g.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${c.sourceName} · ${dayLabel(epochToLocalDate(c.occurredAt))}, ${timeLabel(c.occurredAt)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = g.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                val signed = when (direction) {
                    CaptureDirection.EXPENSE -> -c.amountMinor
                    else -> c.amountMinor
                }
                Text(
                    money(signed, c.currency, signed = direction == CaptureDirection.INCOME),
                    style = MaterialTheme.typography.titleMedium.tabular(),
                    color = if (direction == CaptureDirection.INCOME) g.income else g.textPrimary,
                )
            }
            Text(c.text, style = MaterialTheme.typography.bodySmall, color = g.textSecondary, maxLines = 3, overflow = TextOverflow.Ellipsis)

            if (item.maybeDuplicate) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(g.expense.copy(alpha = 0.12f)).padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = g.expense, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.review_maybe_duplicate), style = MaterialTheme.typography.bodySmall, color = g.textPrimary)
                }
            }

            // Direction
            if (item.suggestion.direction == CaptureDirection.UNKNOWN) {
                Text(stringResource(R.string.review_which_way), style = MaterialTheme.typography.labelLarge, color = g.textSecondary)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassChip(stringResource(R.string.review_money_out), selected = direction == CaptureDirection.EXPENSE, onClick = { direction = CaptureDirection.EXPENSE; error = null })
                GlassChip(stringResource(R.string.review_money_in), selected = direction == CaptureDirection.INCOME, onClick = { direction = CaptureDirection.INCOME; error = null })
            }

            // Category (expenses only)
            AnimatedVisibility(visible = direction == CaptureDirection.EXPENSE) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.categories.forEach { cat ->
                        GlassChip(
                            label = categoryName(cat),
                            selected = cat.id == categoryId,
                            onClick = { categoryId = cat.id; error = null },
                            icon = categoryIcon(cat.iconKey),
                        )
                    }
                }
            }

            // AI helper: only for expenses without a category and with a merchant name, and only on a tap.
            if (direction == CaptureDirection.EXPENSE && c.merchant != null && aiMode != AiMode.OFF && (categoryId == null || ask != null)) {
                AiSuggestRow(aiMode, ask, state, onSuggest)
            }

            // Wallet
            if (wallets.isEmpty()) {
                Text(stringResource(R.string.review_no_wallet, c.currency.name), style = MaterialTheme.typography.bodySmall, color = g.expense)
            } else {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    wallets.forEach { w ->
                        GlassChip(walletName(w.wallet), selected = w.wallet.id == walletId, onClick = { walletId = w.wallet.id }, icon = walletIcon(w.wallet.type))
                    }
                }
            }

            // Remember (only meaningful when we know the merchant)
            if (c.merchant != null) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Switch) { rememberChoice = !rememberChoice },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.review_remember), style = MaterialTheme.typography.bodyMedium, color = g.textPrimary, modifier = Modifier.weight(1f))
                    Switch(
                        checked = rememberChoice,
                        onCheckedChange = { rememberChoice = it },
                        colors = SwitchDefaults.colors(checkedTrackColor = g.accent, checkedThumbColor = g.onAccent),
                    )
                }
            }

            error?.let { Text(stringResource(it), style = MaterialTheme.typography.bodySmall, color = g.expense) }

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.review_dismiss), color = g.textSecondary) }
                Spacer(Modifier.weight(1f))
                Row(
                    Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(50))
                        .background(g.accent)
                        .clickable(role = Role.Button) {
                            val w = walletId
                            when {
                                direction == CaptureDirection.UNKNOWN -> error = R.string.review_which_way
                                direction == CaptureDirection.EXPENSE && categoryId == null -> error = R.string.review_need_category
                                w == null -> error = R.string.import_no_uzs_wallet
                                else -> onAdd(direction, categoryId, w, rememberChoice)
                            }
                        }
                        .padding(horizontal = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.review_add), style = MaterialTheme.typography.labelLarge, color = g.onAccent)
                }
            }
            Spacer(Modifier.height(2.dp))
        }
    }
}


@Composable
private fun AiSuggestRow(mode: AiMode, ask: AiAsk?, state: ReviewUiState, onSuggest: () -> Unit) {
    val g = LocalGlass.current
    val text: String? = when {
        mode == AiMode.NEEDS_SHARING -> stringResource(R.string.review_ai_needs_sharing)
        ask is AiAsk.Loading -> stringResource(R.string.review_ai_thinking)
        ask is AiAsk.Suggested -> {
            val name = state.categories.firstOrNull { it.id == ask.categoryId }?.let { categoryName(it) }.orEmpty()
            stringResource(R.string.review_ai_suggested, name)
        }
        ask is AiAsk.NoIdea -> stringResource(R.string.review_ai_no_idea)
        ask is AiAsk.Problem -> stringResource(aiProblemRes(ask.problem))
        else -> null
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (mode == AiMode.READY && ask !is AiAsk.Loading) {
            TextButton(onClick = onSuggest) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = g.accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.review_ai_suggest), color = g.accent)
            }
        }
        if (text != null) {
            Text(text, style = MaterialTheme.typography.bodySmall, color = g.textSecondary, modifier = Modifier.weight(1f).padding(horizontal = 4.dp))
        }
    }
}
