package com.kubrobe.orbi.capture

import android.app.Notification
import android.content.pm.PackageManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.kubrobe.orbi.OrbiApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Receives notifications from the system (only after the user grants Notification access).
 *
 * Privacy rules enforced here:
 * - Notifications from apps the user did NOT pick are ignored without reading their text.
 * - Orbi's own notifications are ignored.
 * - Text is handed to the parser, which drops verification codes; nothing else is stored.
 */
class CaptureService : NotificationListenerService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val pkg = sbn.packageName ?: return
        if (pkg == packageName) return
        val container = (application as OrbiApp).container
        scope.launch {
            if (pkg !in container.captureSettings.enabledPackages.first()) return@launch
            val notification = sbn.notification ?: return@launch
            if (notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return@launch
            val extras = notification.extras ?: return@launch
            val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
            val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString()
            val lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.joinToString("\n")
            val body = listOfNotNull(text, lines).joinToString("\n").trim()
            if (body.isEmpty()) return@launch
            val postedAt = if (notification.`when` > 0) notification.`when` else sbn.postTime
            runCatching {
                container.captureRepository.processNotification(pkg, appLabel(pkg), title, body, postedAt)
            }
        }
    }

    private fun appLabel(pkg: String): String = try {
        val info = packageManager.getApplicationInfo(pkg, 0)
        packageManager.getApplicationLabel(info).toString()
    } catch (e: PackageManager.NameNotFoundException) {
        pkg
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
