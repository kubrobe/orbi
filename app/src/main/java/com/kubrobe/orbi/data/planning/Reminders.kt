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
import com.kubrobe.orbi.data.prefs.AppSettings
import com.kubrobe.orbi.domain.InsightMath
import com.kubrobe.orbi.domain.Money
import com.kubrobe.orbi.ui.components.categoryNameRes
import com.kubrobe.orbi.ui.components.startMillis
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

/** The evening "did you log today?" nudge and the Sunday weekly summary. Both are off until the user turns them on. */
object ReminderNotifier {
    private const val CHANNEL = "reminders"
    private const val DAILY_ID = 5100
    private const val WEEKLY_ID = 5200

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.reminder_channel), NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = context.getString(R.string.reminder_channel_help) }
        )
    }

    private fun post(context: Context, id: Int, title: String, text: String, action: LaunchAction) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val nm = NotificationManagerCompat.from(context)
        if (!nm.areNotificationsEnabled()) return
        val open = PendingIntent.getActivity(
            context, 100 + action.ordinal, MainActivity.intentFor(context, action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(
                NotificationCompat.Builder(context, CHANNEL)
                    .setSmallIcon(R.drawable.ic_notification)
                    .setContentTitle(context.getString(R.string.app_name))
                    .build()
            )
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            nm.notify(id, notification)
        } catch (e: SecurityException) {
            // Permission revoked between the check and the call: nothing to show.
        }
    }

    fun daily(context: Context) =
        post(context, DAILY_ID, context.getString(R.string.reminder_notif_title), context.getString(R.string.reminder_notif_body), LaunchAction.ADD_EXPENSE)

    fun weekly(context: Context, text: String) =
        post(context, WEEKLY_ID, context.getString(R.string.weekly_notif_title), text, LaunchAction.HOME)
}

class DailyReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as OrbiApp).container
        return try {
            if (!container.settings.settings.first().reminderEnabled) return Result.success()
            // Nothing to remind about when something was already logged today.
            val today = LocalDate.now()
            val logged = container.repository.expensesBetween(today.startMillis(), today.plusDays(1).startMillis()).first()
            if (logged.isEmpty()) ReminderNotifier.daily(applicationContext)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.retry()
        }
    }
}

class WeeklySummaryWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as OrbiApp).container
        return try {
            val settings = container.settings.settings.first()
            val today = LocalDate.now()
            if (!settings.weeklySummaryEnabled || today.dayOfWeek != DayOfWeek.SUNDAY) return Result.success()
            val rates = container.rates.rates.first()
            val expenses = container.repository.expensesBetween(today.minusDays(13).startMillis(), today.plusDays(1).startMillis()).first()
            val insights = InsightMath.weekly(expenses, rates, settings.mainCurrency, today)
            val ctx = applicationContext
            val som = ctx.getString(R.string.currency_uzs)
            val lines = mutableListOf(ctx.getString(R.string.weekly_total, Money.format(insights.thisWeekTotal, settings.mainCurrency, som)))
            insights.totalPercent?.let { p ->
                lines += if (p >= 0) ctx.getString(R.string.weekly_total_more, p) else ctx.getString(R.string.weekly_total_less, -p)
            }
            insights.top?.let { top ->
                val category = container.repository.allCategories.first().firstOrNull { it.id == top.categoryId }
                val name = category?.customName ?: ctx.getString(categoryNameRes(category?.seedKey))
                lines += if (top.percent >= 0) ctx.getString(R.string.insight_more, top.percent, name) else ctx.getString(R.string.insight_less, -top.percent, name)
            }
            if (insights.thisWeekTotal > 0) ReminderNotifier.weekly(ctx, lines.joinToString("\n"))
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.retry()
        }
    }
}

object ReminderScheduler {
    private const val DAILY = "orbi-daily-reminder"
    private const val WEEKLY = "orbi-weekly-summary"

    /** Called whenever the reminder settings change (and at launch): schedules or cancels both jobs. */
    fun apply(context: Context, settings: AppSettings) {
        val wm = WorkManager.getInstance(context)
        if (settings.reminderEnabled) {
            wm.enqueueUniquePeriodicWork(DAILY, ExistingPeriodicWorkPolicy.UPDATE, request<DailyReminderWorker>(settings.reminderMinuteOfDay))
        } else {
            wm.cancelUniqueWork(DAILY)
        }
        if (settings.weeklySummaryEnabled) {
            // Checked daily at 18:00, it only speaks on Sundays.
            wm.enqueueUniquePeriodicWork(WEEKLY, ExistingPeriodicWorkPolicy.UPDATE, request<WeeklySummaryWorker>(18 * 60))
        } else {
            wm.cancelUniqueWork(WEEKLY)
        }
    }

    private inline fun <reified W : androidx.work.ListenableWorker> request(minuteOfDay: Int): androidx.work.PeriodicWorkRequest {
        val now = LocalDateTime.now()
        var first = now.toLocalDate().atTime(LocalTime.of(minuteOfDay / 60, minuteOfDay % 60))
        if (!first.isAfter(now)) first = first.plusDays(1)
        return PeriodicWorkRequestBuilder<W>(24, TimeUnit.HOURS)
            .setInitialDelay(Duration.between(now, first).toMinutes(), TimeUnit.MINUTES)
            .build()
    }
}
