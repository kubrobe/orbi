package com.kubrobe.orbi.data.recurring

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
import com.kubrobe.orbi.data.db.RecurringEntity
import com.kubrobe.orbi.data.db.TxType
import com.kubrobe.orbi.domain.Money
import kotlinx.coroutines.CancellationException
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

/**
 * Runs about twice a day (WorkManager keeps the schedule across reboots), handles due recurring
 * payments and posts one notification. Missed days are caught up on the next run.
 */
class RecurringWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as OrbiApp).container
        return try {
            RecurringNotifier.notify(applicationContext, container.recurringRepository.processDue())
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.retry()
        }
    }
}

object RecurringScheduler {
    private const val WORK_NAME = "orbi-recurring"

    /** Safe to call on every app start: KEEP leaves an existing schedule alone. */
    fun schedule(context: Context) {
        // First run around 9:00 so "due today" notifications don't arrive at midnight.
        val now = LocalDateTime.now()
        var first = now.toLocalDate().atTime(LocalTime.of(9, 0))
        if (!first.isAfter(now)) first = first.plusDays(1)
        val delay = Duration.between(now, first).toMinutes()
        val request = PeriodicWorkRequestBuilder<RecurringWorker>(12, TimeUnit.HOURS)
            .setInitialDelay(delay, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }
}

object RecurringNotifier {
    private const val CHANNEL_ID = "recurring"
    private const val NOTIFICATION_ID = 4001

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.recurring_channel),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply { description = context.getString(R.string.recurring_channel_help) }
        context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
    }

    fun notify(context: Context, result: ProcessResult) {
        if (result.isEmpty) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val nm = NotificationManagerCompat.from(context)
        if (!nm.areNotificationsEnabled()) return

        val som = context.getString(R.string.currency_uzs)
        fun amount(r: RecurringEntity): String =
            Money.format(if (r.type == TxType.EXPENSE) -r.amountMinor else r.amountMinor, r.currency, som, signed = true)

        val lines = result.added.map { (r, _) -> context.getString(R.string.recurring_notif_added_line, r.title, amount(r)) } +
            result.reminders.map { (r, _) -> context.getString(R.string.recurring_notif_due_line, r.title, amount(r)) }
        val title = when {
            result.reminders.isEmpty() -> context.resources.getQuantityString(R.plurals.recurring_notif_added, result.added.size, result.added.size)
            result.added.isEmpty() -> context.resources.getQuantityString(R.plurals.recurring_notif_due, result.reminders.size, result.reminders.size)
            else -> context.getString(R.string.recurring_notif_mixed)
        }
        // Tapping opens the recurring screen (behind the fingerprint lock if it's on).
        val open = PendingIntent.getActivity(
            context,
            0,
            MainActivity.intentFor(context, LaunchAction.RECURRING),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val style = NotificationCompat.InboxStyle().also { s -> lines.take(6).forEach(s::addLine) }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(lines.first())
            .setStyle(style)
            // Amounts are private: on the lock screen show only the title.
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(
                NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_notification)
                    .setContentTitle(context.getString(R.string.recurring_notif_public))
                    .build()
            )
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            nm.notify(NOTIFICATION_ID, notification)
        } catch (e: SecurityException) {
            // Permission revoked between the check and the call: nothing to show.
        }
    }

}
