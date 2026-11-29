package com.kubrobe.orbi.widget

import android.content.Context
import android.util.Log
import androidx.glance.appwidget.updateAll
import com.kubrobe.orbi.data.OrbiRepository
import com.kubrobe.orbi.data.prefs.SettingsStore
import com.kubrobe.orbi.data.rates.RatesRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch

/**
 * Redraws the widget whenever balances, spending, settings (hide amounts, budget, currency) or
 * rates change while Orbi's process is alive. The widget's own 30-minute update covers the
 * day changing (new "safe to spend") when Orbi isn't running.
 */
object WidgetUpdater {
    @OptIn(FlowPreview::class)
    fun start(context: Context, scope: CoroutineScope, repository: OrbiRepository, settings: SettingsStore, rates: RatesRepository) {
        val app = context.applicationContext
        scope.launch {
            combine(
                repository.walletsWithBalance,
                repository.transactionCount,
                repository.recentTransactions(1),
                settings.settings,
                rates.rates,
            ) { _, _, _, _, _ -> Unit }
                .debounce(1_000)
                .collect { refresh(app) }
        }
    }

    suspend fun refresh(context: Context) {
        try {
            OrbiWidget().updateAll(context)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Orbi", "widget update failed", e)
        }
    }
}
