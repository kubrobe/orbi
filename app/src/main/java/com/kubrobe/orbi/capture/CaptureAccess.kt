package com.kubrobe.orbi.capture

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import android.service.notification.NotificationListenerService
import androidx.core.app.NotificationManagerCompat

data class InstalledApp(val packageName: String, val label: String, val suggested: Boolean)

/** Helpers for the system settings Orbi needs: notification access and background running. */
object CaptureAccess {

    /** Apps whose names suggest they post payment notifications. Matched on the visible app name. */
    private val suggestedNames = listOf(
        "payme", "click", "uzum", "atto", "humo", "uzcard", "paynet", "apelsin", "anor", "kapital",
        "hamkor", "ipak", "tbc", "xazna", "oson", "agrobank", "asaka", "nbu", "ipoteka", "aloqa", "mkbank",
        "toss", "kakao", "shinhan", "woori", "hana", "kb ", "kbank", "naver",
    )

    fun hasNotificationAccess(context: Context): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

    fun openNotificationAccessSettings(context: Context) {
        context.startSafely(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }

    /** Asks the system to reconnect the listener (helps after the phone's battery saver killed it). */
    fun requestRebind(context: Context) {
        if (hasNotificationAccess(context)) {
            runCatching { NotificationListenerService.requestRebind(ComponentName(context, CaptureService::class.java)) }
        }
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    /** Shows the system "Allow Orbi to run in the background?" dialog. */
    @SuppressLint("BatteryLife") // personal app; it must keep running to catch payments
    fun requestIgnoreBatteryOptimizations(context: Context) {
        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}"))
        if (!context.startSafely(intent)) context.startSafely(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
    }

    /** App info page: on Realme this is where "Battery usage → Allow background activity" lives. */
    fun openAppInfo(context: Context) {
        context.startSafely(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
    }

    /** Launchable apps on the phone, suggested payment apps first. Call off the main thread. */
    fun installedApps(context: Context): List<InstalledApp> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        @Suppress("DEPRECATION")
        val resolved = pm.queryIntentActivities(intent, 0)
        return resolved
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
            .distinctBy { it.first }
            .filter { it.first != context.packageName }
            .map { (pkg, label) ->
                val lower = " ${label.lowercase()} "
                InstalledApp(pkg, label, suggestedNames.any { it in lower })
            }
            .sortedWith(compareByDescending<InstalledApp> { it.suggested }.thenBy { it.label.lowercase() })
    }

    fun appLabel(context: Context, packageName: String): String = try {
        val pm = context.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
    } catch (e: PackageManager.NameNotFoundException) {
        packageName
    }

    private fun Context.startSafely(intent: Intent): Boolean = try {
        startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: ActivityNotFoundException) {
        false
    } catch (e: SecurityException) {
        false
    }
}
