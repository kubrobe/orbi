package com.kubrobe.orbi.data.capture

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.kubrobe.orbi.domain.SmsFilter
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.captureStore: DataStore<Preferences> by preferencesDataStore(name = "orbi_capture")

/** Which apps Orbi may read notifications from. Empty = read nothing. */
class CaptureSettings(private val context: Context) {
    private val packagesKey = stringSetPreferencesKey("enabled_packages")
    private val introDismissedKey = booleanPreferencesKey("intro_dismissed")

    val enabledPackages: Flow<Set<String>> = context.captureStore.data.map { it[packagesKey] ?: emptySet() }
    val introDismissed: Flow<Boolean> = context.captureStore.data.map { it[introDismissedKey] ?: false }

    suspend fun setEnabled(packageName: String, enabled: Boolean) {
        context.captureStore.edit { prefs ->
            val current = prefs[packagesKey] ?: emptySet()
            prefs[packagesKey] = if (enabled) current + packageName else current - packageName
        }
    }

    private val smsEnabledKey = booleanPreferencesKey("sms_enabled")
    private val smsSendersKey = stringSetPreferencesKey("sms_senders")

    /** Bank text messages (Humo, Uzcard) go to the review inbox, never straight into your history. */
    val smsEnabled: Flow<Boolean> = context.captureStore.data.map { it[smsEnabledKey] ?: false }
    val smsSenders: Flow<Set<String>> = context.captureStore.data.map { it[smsSendersKey] ?: SmsFilter.DEFAULT_SENDERS }

    suspend fun setSmsEnabled(enabled: Boolean) {
        context.captureStore.edit { it[smsEnabledKey] = enabled }
    }

    suspend fun addSmsSender(raw: String): Boolean {
        val sender = SmsFilter.clean(raw)
        if (sender.isEmpty()) return false
        var added = true
        context.captureStore.edit { prefs ->
            val current = prefs[smsSendersKey] ?: SmsFilter.DEFAULT_SENDERS
            if (current.size >= SmsFilter.MAX_SENDERS) added = false else prefs[smsSendersKey] = current + sender
        }
        return added
    }

    suspend fun removeSmsSender(sender: String) {
        context.captureStore.edit { prefs ->
            prefs[smsSendersKey] = (prefs[smsSendersKey] ?: SmsFilter.DEFAULT_SENDERS) - sender
        }
    }

    suspend fun dismissIntro() {
        context.captureStore.edit { it[introDismissedKey] = true }
    }
}
