package com.kubrobe.orbi.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val setupCardDismissed: Boolean = false,
)

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "orbi_settings")

/**
 * Small user preferences. The in-app language is NOT stored here: AppCompat's per-app
 * locale API stores it (see SettingsScreen).
 */
class SettingsStore(private val context: Context) {
    private val themeKey = stringPreferencesKey("theme_mode")
    private val setupDismissedKey = booleanPreferencesKey("setup_card_dismissed")

    val settings: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            // Unknown or corrupted values fall back to SYSTEM instead of crashing.
            themeMode = prefs[themeKey]?.let { raw -> ThemeMode.entries.firstOrNull { it.name == raw } }
                ?: ThemeMode.SYSTEM,
            setupCardDismissed = prefs[setupDismissedKey] ?: false,
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[themeKey] = mode.name }
    }

    suspend fun setSetupCardDismissed(dismissed: Boolean) {
        context.dataStore.edit { it[setupDismissedKey] = dismissed }
    }
}
