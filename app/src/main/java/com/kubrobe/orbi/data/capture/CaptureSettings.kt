package com.kubrobe.orbi.data.capture

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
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

    suspend fun dismissIntro() {
        context.captureStore.edit { it[introDismissedKey] = true }
    }
}
