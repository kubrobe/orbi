package com.kubrobe.orbi.data.planning

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.kubrobe.orbi.LaunchAction
import com.kubrobe.orbi.MainActivity
import com.kubrobe.orbi.OrbiApp
import com.kubrobe.orbi.R
import com.kubrobe.orbi.data.OrbiRepository
import com.kubrobe.orbi.data.db.CategoryEntity
import com.kubrobe.orbi.data.prefs.SettingsStore
import com.kubrobe.orbi.data.rates.RatesRepository
import com.kubrobe.orbi.domain.BudgetMath
import com.kubrobe.orbi.domain.CategoryBudgetMath
import com.kubrobe.orbi.domain.CurrencyCode
import com.kubrobe.orbi.domain.LimitProgress
import com.kubrobe.orbi.domain.LimitStatus
import com.kubrobe.orbi.domain.Money
import com.kubrobe.orbi.domain.sumInto
import com.kubrobe.orbi.ui.components.categoryNameRes
import com.kubrobe.orbi.ui.components.startMillis
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

/** Notification plumbing shared by the 80% budget warning and the debt reminders. */
object PlanningNotifier {
    private const val BUDGET_CHANNEL = "budget_alerts"
    private const val DEBT_CHANNEL = "debt_reminders"

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel(BUDGET_CHANNEL, context.getString(R.string.budget_channel), NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = context.getString(R.string.budget_channel_help) }
        )
        nm.createNotificationChannel(
            NotificationChannel(DEBT_CHANNEL, context.getString(R.string.debt_channel), NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = context.getString(R.string.debt_channel_help) }
        )
    }

    private fun canNotify(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    private fun post(context: Context, channel: String, id: Int, title: String, text: String, action: LaunchAction) {
        if (!canNotify(context)) return
        val open = PendingIntent.getActivity(
            context, action.ordinal, MainActivity.intentFor(context, action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            // Amounts are private: the lock screen only shows a generic title.
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(
                NotificationCompat.Builder(context, channel)
                    .setSmallIcon(R.drawable.ic_notification)
                    .setContentTitle(context.getString(R.string.app_name))
                    .build()
            )
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (e: SecurityException) {
            // Permission revoked between the check and the call: nothing to show.
        }
    }

    fun budgetAlert(context: Context, category: CategoryEntity, status: LimitStatus, percent: Int, leftText: String) {
        val name = category.customName ?: context.getString(categoryNameRes(category.seedKey))
        val title = if (status == LimitStatus.OVER) {
            context.getString(R.string.budget_notif_over, name)
        } else {
            context.getString(R.string.budget_notif_warn, name, percent)
        }
        post(context, BUDGET_CHANNEL, 5000 + category.id.toInt(), title, leftText, LaunchAction.BUDGETS)
    }

    /** Warning for the whole monthly budget (not one category). */
    fun overallBudgetAlert(context: Context, status: LimitStatus, percent: Int, leftText: String) {
        val title = if (status == LimitStatus.OVER) {
            context.getString(R.string.budget_notif_total_over)
        } else {
            context.getString(R.string.budget_notif_total_warn, percent)
        }
        post(context, BUDGET_CHANNEL, 5899, title, leftText, LaunchAction.BUDGETS)
    }

    fun debtsDue(context: Context, count: Int, lines: String) {
        val title = context.resources.getQuantityString(R.plurals.debt_notif_title, count, count)
        post(context, DEBT_CHANNEL, 5900, title, lines, LaunchAction.DEBTS)
    }
}

/**
 * Watches category budgets while Orbi's process runs and warns once when a category reaches 80% and
 * once more when it goes over. The last warned level is remembered per category and month, so a
 * restart never repeats a warning.
 */
private data class WatchState(
    val periodKey: Long,
    val progress: List<CategoryBudgetProgress>,
    val categories: List<CategoryEntity>,
    val overall: Pair<LimitProgress, CurrencyCode>?,
)

object BudgetWatcher {
    private const val PREFS = "orbi_budget_alerts"

    @OptIn(ExperimentalCoroutinesApi::class)
    fun start(
        context: Context,
        scope: CoroutineScope,
        repository: OrbiRepository,
        budgets: CategoryBudgetRepository,
        settings: SettingsStore,
        rates: RatesRepository,
    ) {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        scope.launch {
            try {
                settings.settings.distinctUntilChanged().flatMapLatest { s ->
                    val period = BudgetMath.periodFor(LocalDate.now(), s.budgetStartDay)
                    combine(
                        budgets.budgets,
                        repository.expensesBetween(period.start.startMillis(), period.endExclusive.startMillis()),
                        rates.rates,
                        repository.allCategories,
                    ) { b, e, r, c ->
                        val overall = if (s.hasBudget) {
                            r.convert(s.budgetMinor, s.budgetCurrency, s.mainCurrency)?.takeIf { it > 0 }?.let { limit ->
                                val spent = r.sumInto(s.mainCurrency, e.map { it.amountMinor to it.currency }).total
                                CategoryBudgetMath.progress(limit, spent.coerceAtLeast(0)) to s.mainCurrency
                            }
                        } else null
                        WatchState(period.start.toEpochDay(), computeCategoryProgress(b, e, r), c, overall)
                    }
                }.collect { (periodKey, progress, categories, overall) ->
                    val byId = categories.associateBy { it.id }
                    for (p in progress) {
                        val level = when (p.progress.status) { LimitStatus.OK -> 0; LimitStatus.WARN -> 1; LimitStatus.OVER -> 2 }
                        val key = "${p.budget.categoryId}_$periodKey"
                        val notified = prefs.getInt(key, 0)
                        if (level > notified) {
                            prefs.edit().putInt(key, level).apply()
                            val category = byId[p.budget.categoryId] ?: continue
                            val left = Money.format(p.progress.remainingMinor, p.budget.currency, app.getString(R.string.currency_uzs))
                            PlanningNotifier.budgetAlert(
                                app, category, p.progress.status,
                                percent = (p.progress.fraction * 100).toInt().coerceAtMost(999),
                                leftText = app.getString(R.string.budget_notif_left, left),
                            )
                        }
                    }
                    if (overall != null) {
                        val (p, currency) = overall
                        val level = when (p.status) { LimitStatus.OK -> 0; LimitStatus.WARN -> 1; LimitStatus.OVER -> 2 }
                        val key = "total_$periodKey"
                        if (level > prefs.getInt(key, 0)) {
                            prefs.edit().putInt(key, level).apply()
                            val left = Money.format(p.remainingMinor, currency, app.getString(R.string.currency_uzs))
                            PlanningNotifier.overallBudgetAlert(
                                app, p.status,
                                percent = (p.fraction * 100).toInt().coerceAtMost(999),
                                leftText = app.getString(R.string.budget_notif_left, left),
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("Orbi", "budget watcher stopped", e)
            }
        }
    }
}

/** Once a day (about 9:00): lists debts that are due today or overdue. */
class DebtReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as OrbiApp).container
        return try {
            val due = container.debtRepository.dueOnOrBefore(LocalDate.now())
            if (due.isNotEmpty()) {
                val som = applicationContext.getString(R.string.currency_uzs)
                val lines = due.take(5).joinToString("\n") { d ->
                    val key = if (d.direction == com.kubrobe.orbi.data.db.DebtDirection.THEY_OWE_ME) R.string.debt_line_they_owe else R.string.debt_line_i_owe
                    applicationContext.getString(key, d.person, Money.format(d.remainingMinor, d.currency, som))
                }
                PlanningNotifier.debtsDue(applicationContext, due.size, lines)
            }
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.retry()
        }
    }
}

object DebtReminderScheduler {
    private const val WORK_NAME = "orbi-debts"

    fun schedule(context: Context) {
        val now = LocalDateTime.now()
        var first = now.toLocalDate().atTime(LocalTime.of(9, 0))
        if (!first.isAfter(now)) first = first.plusDays(1)
        val request = PeriodicWorkRequestBuilder<DebtReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(Duration.between(now, first).toMinutes(), TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }
}
