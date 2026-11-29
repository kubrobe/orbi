package com.kubrobe.orbi.capture

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.kubrobe.orbi.OrbiApp
import com.kubrobe.orbi.domain.SmsFilter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Receives new text messages (never reads the inbox). Privacy rules:
 * - Does nothing unless the user turned SMS reading on in Orbi.
 * - Messages from senders that are not on the user's list are dropped without looking at the text.
 * - The parser drops verification codes; nothing is stored unless it is a payment with an amount.
 * - Payments only go to the review inbox, never straight into the history.
 */
class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val parts = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        val sender = parts.firstOrNull()?.originatingAddress ?: return
        val container = (context.applicationContext as OrbiApp).container
        val pending = goAsync()
        scope.launch {
            try {
                if (!container.captureSettings.smsEnabled.first()) return@launch
                if (!SmsFilter.matches(container.captureSettings.smsSenders.first(), sender)) return@launch
                val body = parts.joinToString("") { it.messageBody.orEmpty() }.trim()
                if (body.isEmpty()) return@launch
                val postedAt = parts.firstOrNull()?.timestampMillis?.takeIf { it > 0 } ?: System.currentTimeMillis()
                runCatching {
                    container.captureRepository.processNotification("sms:" + SmsFilter.clean(sender), sender.take(20), null, body, postedAt)
                }
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
