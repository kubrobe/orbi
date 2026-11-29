package com.kubrobe.orbi.ui.rates

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kubrobe.orbi.R
import com.kubrobe.orbi.domain.CurrencyCode
import com.kubrobe.orbi.domain.Money
import com.kubrobe.orbi.ui.AppViewModelProvider
import com.kubrobe.orbi.ui.components.AmountField
import com.kubrobe.orbi.ui.components.BackTopBar
import com.kubrobe.orbi.ui.components.GlassChip
import com.kubrobe.orbi.ui.components.SectionHeader
import com.kubrobe.orbi.ui.components.enterAnimation
import com.kubrobe.orbi.ui.components.money
import com.kubrobe.orbi.ui.theme.GlassCard
import com.kubrobe.orbi.ui.theme.LocalGlass
import com.kubrobe.orbi.ui.theme.tabular
import java.math.RoundingMode
import java.text.DateFormat
import java.util.Date

@Composable
fun RatesScreen(
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    viewModel: RatesViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val table by viewModel.table.collectAsStateWithLifecycle()
    val refreshing by viewModel.refreshing.collectAsStateWithLifecycle()
    val result by viewModel.result.collectAsStateWithLifecycle()
    val g = LocalGlass.current
    var from by rememberSaveable { mutableStateOf(CurrencyCode.USD) }
    var to by rememberSaveable { mutableStateOf(CurrencyCode.UZS) }
    var text by rememberSaveable { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "top") { BackTopBar(stringResource(R.string.rates_title), onBack) }
        item(key = "rates") {
            GlassCard(Modifier.fillMaxWidth().enterAnimation(0)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (table.uzsPerUnit.isEmpty()) {
                        Text(stringResource(R.string.rates_none), style = MaterialTheme.typography.bodyMedium, color = g.textSecondary)
                    } else {
                        table.uzsPerUnit.entries.sortedBy { it.key.ordinal }.forEach { (code, rate) ->
                            Row {
                                Text("1 ${code.name}", style = MaterialTheme.typography.titleSmall, color = g.textPrimary, modifier = Modifier.weight(1f))
                                Text(
                                    "${rate.setScale(2, RoundingMode.HALF_UP).toPlainString()} ${stringResource(R.string.currency_uzs)}",
                                    style = MaterialTheme.typography.titleSmall.tabular(),
                                    color = g.textPrimary,
                                )
                            }
                        }
                        Text(
                            stringResource(R.string.rates_source, table.rateDate),
                            style = MaterialTheme.typography.bodySmall,
                            color = g.textSecondary,
                        )
                        if (table.fetchedAt > 0) {
                            Text(
                                stringResource(R.string.rates_checked, DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(table.fetchedAt))),
                                style = MaterialTheme.typography.bodySmall,
                                color = g.textSecondary,
                            )
                        }
                    }
                    OutlinedButton(onClick = viewModel::refresh, enabled = !refreshing, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(if (refreshing) R.string.rates_refreshing else R.string.rates_refresh))
                    }
                    when (result) {
                        RefreshResult.UPDATED -> Text(stringResource(R.string.rates_updated), style = MaterialTheme.typography.bodySmall, color = g.income)
                        RefreshResult.FAILED -> Text(stringResource(R.string.rates_failed), style = MaterialTheme.typography.bodySmall, color = g.expense)
                        RefreshResult.NONE -> Unit
                    }
                }
            }
        }
        item(key = "converterHeader") { SectionHeader(stringResource(R.string.rates_converter)) }
        item(key = "converter") {
            GlassCard(Modifier.fillMaxWidth().enterAnimation(1)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CurrencyCode.entries.forEach { c -> GlassChip(c.name, from == c, { from = c }) }
                    }
                    AmountField(text, { text = it }, stringResource(R.string.recurring_amount), from)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CurrencyCode.entries.forEach { c -> GlassChip(c.name, to == c, { to = c }) }
                    }
                    val minor = Money.parseInput(text, from)
                    if (minor != null && minor > 0) {
                        val converted = table.convert(minor, from, to)
                        Text(
                            converted?.let { "≈ " + money(it, to) } ?: stringResource(R.string.rates_none),
                            style = MaterialTheme.typography.headlineSmall.tabular(),
                            color = g.textPrimary,
                        )
                    }
                }
            }
        }
    }
}
