package com.kubrobe.orbi.ui.wallets

import androidx.compose.animation.AnimatedVisibilityScope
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kubrobe.orbi.R
import com.kubrobe.orbi.ui.AppViewModelProvider
import com.kubrobe.orbi.ui.components.BackTopBar
import com.kubrobe.orbi.ui.components.EmptyState
import com.kubrobe.orbi.ui.components.IconBadge
import com.kubrobe.orbi.ui.components.SectionHeader
import com.kubrobe.orbi.ui.components.TransactionRow
import com.kubrobe.orbi.ui.components.animatedLong
import com.kubrobe.orbi.ui.components.money
import com.kubrobe.orbi.ui.components.sharedWalletCard
import com.kubrobe.orbi.ui.components.walletIcon
import com.kubrobe.orbi.ui.components.walletName
import com.kubrobe.orbi.ui.components.walletTypeLabel
import com.kubrobe.orbi.ui.theme.GlassCard
import com.kubrobe.orbi.ui.theme.LocalGlass
import com.kubrobe.orbi.ui.theme.accentFor
import com.kubrobe.orbi.ui.theme.display

/** One wallet: its card (which grew out of the card on the Wallets list) and every transaction in it. */
@Composable
fun WalletDetailScreen(
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    visibilityScope: AnimatedVisibilityScope?,
    viewModel: WalletDetailViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val g = LocalGlass.current
    val wallet = state.wallet

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "top") { BackTopBar(wallet?.let { walletName(it.wallet) } ?: stringResource(R.string.wallets_title), onBack) }
        if (wallet != null) {
            item(key = "card") {
                GlassCard(Modifier.fillMaxWidth().sharedWalletCard(wallet.wallet.id, visibilityScope)) {
                    Column(Modifier.padding(20.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconBadge(walletIcon(wallet.wallet.type), accentFor(wallet.wallet.colorIndex))
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(walletName(wallet.wallet), style = MaterialTheme.typography.titleMedium, color = g.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${stringResource(walletTypeLabel(wallet.wallet.type))} · ${wallet.wallet.currency.name}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = g.textSecondary,
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(
                            money(animatedLong(wallet.balanceMinor), wallet.wallet.currency),
                            style = MaterialTheme.typography.headlineMedium.display(),
                            color = if (wallet.balanceMinor < 0) g.expense else g.textPrimary,
                            maxLines = 1,
                        )
                    }
                }
            }
            item(key = "header") { SectionHeader(stringResource(R.string.wallet_detail_transactions)) }
            if (state.transactions.isEmpty()) {
                item(key = "empty") {
                    EmptyState(
                        icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                        title = stringResource(R.string.history_empty_title),
                        body = stringResource(R.string.wallet_detail_empty),
                    )
                }
            }
            items(state.transactions, key = { "tx-${it.id}" }) { tx ->
                TransactionRow(
                    tx = tx,
                    category = tx.categoryId?.let(state.categoriesById::get),
                    wallet = wallet.wallet,
                    modifier = Modifier.animateItem(),
                )
            }
        } else if (state.loaded) {
            item(key = "gone") {
                Text(stringResource(R.string.wallet_detail_missing), style = MaterialTheme.typography.bodyMedium, color = g.textSecondary)
            }
        }
    }
}
