package com.kubrobe.orbi.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.kubrobe.orbi.domain.BudgetMath
import com.kubrobe.orbi.domain.CurrencyCode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val setupCardDismissed: Boolean = false,
    /** Currency for totals, budget and stats. UZS now; KRW while in Korea. */
    val mainCurrency: CurrencyCode = CurrencyCode.UZS,
    /** Monthly budget in [budgetCurrency] minor units. 0 = no budget set. */
    val budgetMinor: Long = 0L,
    val budgetCurrency: CurrencyCode = CurrencyCode.UZS,
    /** Day of month the budget month starts (1–28). */
    val budgetStartDay: Int = 1,
) {
    val hasBudget: Boolean get() = budgetMinor > 0L
}

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "orbi_settings")

/**
 * Small user preferences. The in-app language is NOT stored here: AppCompat's per-app
 * locale API stores it (see SettingsScreen).
 */
class SettingsStore(private val context: Context) {
    private val themeKey = stringPreferencesKey("theme_mode")
    private val setupDismissedKey = booleanPreferencesKey("setup_card_dismissed")
    private val mainCurrencyKey = stringPreferencesKey("main_currency")
    private val budgetKey = longPreferencesKey("budget_minor")
    private val budgetCurrencyKey = stringPreferencesKey("budget_currency")
    private val startDayKey = intPreferencesKey("budget_start_day")

    val settings: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            // Unknown or corrupted values fall back to safe defaults instead of crashing.
            themeMode = enumOr(prefs[themeKey], ThemeMode.SYSTEM),
            setupCardDismissed = prefs[setupDismissedKey] ?: false,
            mainCurrency = enumOr(prefs[mainCurrencyKey], CurrencyCode.UZS),
            budgetMinor = (prefs[budgetKey] ?: 0L).coerceAtLeast(0L),
            budgetCurrency = enumOr(prefs[budgetCurrencyKey], CurrencyCode.UZS),
            budgetStartDay = BudgetMath.clampStartDay(prefs[startDayKey] ?: 1),
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[themeKey] = mode.name }
    }

    suspend fun setSetupCardDismissed(dismissed: Boolean) {
        context.dataStore.edit { it[setupDismissedKey] = dismissed }
    }

    suspend fun setMainCurrency(currency: CurrencyCode) {
        context.dataStore.edit { it[mainCurrencyKey] = currency.name }
    }

    /** [minor] = 0 removes the budget. Negative values are rejected. */
    suspend fun setBudget(minor: Long, currency: CurrencyCode) {
        require(minor >= 0) { "budget cannot be negative" }
        context.dataStore.edit {
            it[budgetKey] = minor
            it[budgetCurrencyKey] = currency.name
        }
    }

    suspend fun setBudgetStartDay(day: Int) {
        context.dataStore.edit { it[startDayKey] = BudgetMath.clampStartDay(day) }
    }
}

private inline fun <reified E : Enum<E>> enumOr(raw: String?, fallback: E): E =
    raw?.let { name -> enumValues<E>().firstOrNull { it.name == name } } ?: fallback
