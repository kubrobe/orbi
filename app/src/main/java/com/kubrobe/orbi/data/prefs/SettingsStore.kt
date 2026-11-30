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
import com.kubrobe.orbi.domain.AiUrl
import com.kubrobe.orbi.domain.BudgetMath
import com.kubrobe.orbi.domain.CurrencyCode
import com.kubrobe.orbi.ui.theme.AccentTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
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
    /** Day 4: ask for fingerprint / phone screen lock before showing Orbi. Off by default. */
    val lockEnabled: Boolean = false,
    /** How long Orbi may stay in the background before it locks again. 0 = immediately. */
    val lockTimeoutSec: Int = LOCK_TIMEOUT_DEFAULT,
    /** While the lock is on, show "••••" instead of amounts on the home-screen widget. */
    val widgetHideAmounts: Boolean = false,
    /** Tapped on the widget itself: hides amounts there whether or not the lock is on. */
    val widgetMasked: Boolean = false,
    /** Widget spending ring: false = today, true = budget month. Toggled by tapping the widget's period chip. */
    val widgetRingMonth: Boolean = false,
    /** Accent color theme (Day 4.5 design upgrade). */
    val accent: AccentTheme = AccentTheme.GRAPHITE,
    /** Light vibration on taps and confirmations. */
    val hapticsEnabled: Boolean = true,
    /** Evening nudge to log today's spending (skipped when something was already logged). */
    val reminderEnabled: Boolean = false,
    /** Minutes after midnight, e.g. 21 * 60 = 21:00. */
    val reminderMinuteOfDay: Int = 21 * 60,
    /** Sunday evening summary: this week against last week. */
    val weeklySummaryEnabled: Boolean = false,
    /** Start day (epoch day) of the last budget month whose "under budget" celebration was dismissed. */
    val celebratedPeriodEpochDay: Long = 0L,
    /** Address of the user's AI proxy (https) and the shared token. Empty = AI features are off. */
    val aiUrl: String = "",
    val aiToken: String = "",
    /** Also let the AI see notes and amounts of single payments. Off = category totals only. */
    val aiShareDetails: Boolean = false,
) {
    val hasBudget: Boolean get() = budgetMinor > 0L
    val aiConfigured: Boolean get() = aiUrl.isNotBlank() && aiToken.isNotBlank()

    /** Amounts on the widget are hidden only while the lock is actually on. */
    val widgetAmountsHidden: Boolean get() = widgetMasked || (lockEnabled && widgetHideAmounts)

    companion object {
        /** Choices offered in Settings: immediately, 30 s, 1 min, 5 min. */
        val LOCK_TIMEOUTS = listOf(0, 30, 60, 300)
        const val LOCK_TIMEOUT_DEFAULT = 60
    }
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
    private val lockEnabledKey = booleanPreferencesKey("lock_enabled")
    private val lockTimeoutKey = intPreferencesKey("lock_timeout_sec")
    private val widgetHideKey = booleanPreferencesKey("widget_hide_amounts")
    private val widgetMaskedKey = booleanPreferencesKey("widget_masked")
    private val widgetRingMonthKey = booleanPreferencesKey("widget_ring_month")
    private val accentKey = stringPreferencesKey("accent_theme")
    private val hapticsKey = booleanPreferencesKey("haptics_enabled")
    private val reminderKey = booleanPreferencesKey("reminder_enabled")
    private val reminderTimeKey = intPreferencesKey("reminder_minute")
    private val weeklyKey = booleanPreferencesKey("weekly_summary")
    private val celebratedKey = longPreferencesKey("celebrated_period")
    private val aiUrlKey = stringPreferencesKey("ai_url")
    private val aiTokenKey = stringPreferencesKey("ai_token")
    private val aiShareKey = booleanPreferencesKey("ai_share_details")

    val settings: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            // Unknown or corrupted values fall back to safe defaults instead of crashing.
            themeMode = enumOr(prefs[themeKey], ThemeMode.SYSTEM),
            setupCardDismissed = prefs[setupDismissedKey] ?: false,
            mainCurrency = enumOr(prefs[mainCurrencyKey], CurrencyCode.UZS),
            budgetMinor = (prefs[budgetKey] ?: 0L).coerceAtLeast(0L),
            budgetCurrency = enumOr(prefs[budgetCurrencyKey], CurrencyCode.UZS),
            budgetStartDay = BudgetMath.clampStartDay(prefs[startDayKey] ?: 1),
            lockEnabled = prefs[lockEnabledKey] ?: false,
            lockTimeoutSec = (prefs[lockTimeoutKey] ?: AppSettings.LOCK_TIMEOUT_DEFAULT)
                .takeIf { it in AppSettings.LOCK_TIMEOUTS } ?: AppSettings.LOCK_TIMEOUT_DEFAULT,
            widgetHideAmounts = prefs[widgetHideKey] ?: false,
            widgetMasked = prefs[widgetMaskedKey] ?: false,
            widgetRingMonth = prefs[widgetRingMonthKey] ?: false,
            accent = enumOr(prefs[accentKey], AccentTheme.GRAPHITE),
            hapticsEnabled = prefs[hapticsKey] ?: true,
            reminderEnabled = prefs[reminderKey] ?: false,
            reminderMinuteOfDay = (prefs[reminderTimeKey] ?: (21 * 60)).coerceIn(0, 24 * 60 - 1),
            weeklySummaryEnabled = prefs[weeklyKey] ?: false,
            celebratedPeriodEpochDay = prefs[celebratedKey] ?: 0L,
            aiUrl = prefs[aiUrlKey].orEmpty(),
            aiToken = TokenVault.open(prefs[aiTokenKey].orEmpty()),
            aiShareDetails = prefs[aiShareKey] ?: false,
        )
    }

    /** Saves the proxy address and token. A blank [url] switches AI off. Returns false when the address is not usable. */
    suspend fun setAi(url: String, token: String): Boolean {
        if (url.isBlank()) {
            context.dataStore.edit { it.remove(aiUrlKey); it.remove(aiTokenKey) }
            return true
        }
        val clean = AiUrl.normalize(url) ?: return false
        val cleanToken = token.trim()
        if (cleanToken.isEmpty() || cleanToken.length > AiUrl.MAX_TOKEN_LENGTH) return false
        context.dataStore.edit {
            it[aiUrlKey] = clean
            it[aiTokenKey] = TokenVault.seal(cleanToken)
        }
        return true
    }

    /** Seals a token saved in plain text by an older version. Safe to call on every start. */
    suspend fun sealLegacyToken() {
        val stored = context.dataStore.data.first()[aiTokenKey].orEmpty()
        if (stored.isEmpty() || TokenVault.isSealed(stored)) return
        val sealed = runCatching { TokenVault.seal(stored) }.getOrNull() ?: return
        context.dataStore.edit { it[aiTokenKey] = sealed }
    }

    suspend fun setAiShareDetails(share: Boolean) {
        context.dataStore.edit { it[aiShareKey] = share }
    }

    suspend fun markPeriodCelebrated(epochDay: Long) {
        context.dataStore.edit { it[celebratedKey] = epochDay }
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

    suspend fun setLockEnabled(enabled: Boolean) {
        context.dataStore.edit { it[lockEnabledKey] = enabled }
    }

    /** Only the values offered in Settings are accepted. */
    suspend fun setLockTimeout(seconds: Int) {
        require(seconds in AppSettings.LOCK_TIMEOUTS) { "unsupported lock timeout" }
        context.dataStore.edit { it[lockTimeoutKey] = seconds }
    }

    suspend fun setWidgetMasked(masked: Boolean) {
        context.dataStore.edit { it[widgetMaskedKey] = masked }
    }

    suspend fun setWidgetRingMonth(month: Boolean) {
        context.dataStore.edit { it[widgetRingMonthKey] = month }
    }

    suspend fun setWidgetHideAmounts(hide: Boolean) {
        context.dataStore.edit { it[widgetHideKey] = hide }
    }

    suspend fun setAccent(accent: AccentTheme) {
        context.dataStore.edit { it[accentKey] = accent.name }
    }

    suspend fun setReminderEnabled(enabled: Boolean) {
        context.dataStore.edit { it[reminderKey] = enabled }
    }

    suspend fun setReminderTime(minuteOfDay: Int) {
        context.dataStore.edit { it[reminderTimeKey] = minuteOfDay.coerceIn(0, 24 * 60 - 1) }
    }

    suspend fun setWeeklySummaryEnabled(enabled: Boolean) {
        context.dataStore.edit { it[weeklyKey] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[hapticsKey] = enabled }
    }
}

private inline fun <reified E : Enum<E>> enumOr(raw: String?, fallback: E): E =
    raw?.let { name -> enumValues<E>().firstOrNull { it.name == name } } ?: fallback
