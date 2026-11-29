package com.kubrobe.orbi.ui.settings

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kubrobe.orbi.data.prefs.AppSettings
import com.kubrobe.orbi.data.prefs.SettingsStore
import com.kubrobe.orbi.data.prefs.ThemeMode
import com.kubrobe.orbi.data.rates.RatesRepository
import com.kubrobe.orbi.domain.CurrencyCode
import com.kubrobe.orbi.domain.Money
import com.kubrobe.orbi.domain.RateTable
import com.kubrobe.orbi.security.AppLock
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import com.kubrobe.orbi.ui.theme.AccentTheme
import kotlinx.coroutines.launch

/** "" = follow the phone's language. */
enum class AppLanguage(val tag: String) { SYSTEM(""), ENGLISH("en"), UZBEK("uz"), RUSSIAN("ru") }

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val rates: RateTable = RateTable.EMPTY,
    /** The budget expressed in the main currency (converted if it was saved in another one). */
    val budgetInMain: Long? = null,
)

class SettingsViewModel(
    private val store: SettingsStore,
    private val rates: RatesRepository,
    private val appLock: AppLock,
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> = combine(store.settings, rates.rates) { s, r ->
        SettingsUiState(
            settings = s,
            rates = r,
            budgetInMain = if (s.hasBudget) r.convert(s.budgetMinor, s.budgetCurrency, s.mainCurrency) else 0L,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun currentLanguage(): AppLanguage {
        val tag = AppCompatDelegate.getApplicationLocales().toLanguageTags()
        return AppLanguage.entries.firstOrNull { it.tag.isNotEmpty() && tag.startsWith(it.tag) } ?: AppLanguage.SYSTEM
    }

    /** AppCompat stores the choice and recreates the activity with the new language. */
    fun setLanguage(language: AppLanguage) {
        val locales = if (language == AppLanguage.SYSTEM) LocaleListCompat.getEmptyLocaleList()
        else LocaleListCompat.forLanguageTags(language.tag)
        AppCompatDelegate.setApplicationLocales(locales)
    }

    fun setTheme(mode: ThemeMode) {
        viewModelScope.launch { store.setThemeMode(mode) }
    }

    fun setAccent(accent: AccentTheme) {
        viewModelScope.launch { store.setAccent(accent) }
    }

    /** Saves the AI proxy address and token; [onResult] says whether they were accepted. */
    fun saveAi(url: String, token: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch { onResult(store.setAi(url, token)) }
    }

    fun setAiShareDetails(share: Boolean) {
        viewModelScope.launch { store.setAiShareDetails(share) }
    }

    fun setReminderEnabled(enabled: Boolean) {
        viewModelScope.launch { store.setReminderEnabled(enabled) }
    }

    fun setReminderTime(minuteOfDay: Int) {
        viewModelScope.launch { store.setReminderTime(minuteOfDay) }
    }

    fun setWeeklySummaryEnabled(enabled: Boolean) {
        viewModelScope.launch { store.setWeeklySummaryEnabled(enabled) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { store.setHapticsEnabled(enabled) }
    }

    fun setMainCurrency(currency: CurrencyCode) {
        viewModelScope.launch { store.setMainCurrency(currency) }
    }

    /**
     * Saves the budget typed in the main currency. Empty text turns the budget off.
     * @return false when the text isn't a valid amount (the UI shows an error).
     */
    fun saveBudget(text: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val main = store.settings.first().mainCurrency
            val clean = text.filter { it.isDigit() || it == '.' }
            val minor = if (clean.isEmpty()) 0L else Money.parseInput(clean, main)
            if (minor == null) {
                onResult(false)
                return@launch
            }
            store.setBudget(minor, main)
            onResult(true)
        }
    }

    fun changeStartDay(delta: Int) {
        viewModelScope.launch {
            val current = store.settings.first().budgetStartDay
            store.setBudgetStartDay(current + delta)
        }
    }

    fun refreshRates(onResult: (Boolean) -> Unit) {
        viewModelScope.launch { onResult(rates.refreshIfStale(force = true)) }
    }

    /** Called only after the fingerprint / PIN check succeeded in the screen. */
    fun enableLock() {
        appLock.markUnlocked() // the user just proved it's them: don't lock again right away
        viewModelScope.launch { store.setLockEnabled(true) }
    }

    fun disableLock() {
        viewModelScope.launch { store.setLockEnabled(false) }
    }

    fun setLockTimeout(seconds: Int) {
        viewModelScope.launch { store.setLockTimeout(seconds) }
    }

    fun setWidgetHideAmounts(hide: Boolean) {
        viewModelScope.launch { store.setWidgetHideAmounts(hide) }
    }

    /** The lock prompt shouldn't treat its own PIN screen as "Orbi left the screen". */
    val lock: AppLock get() = appLock
}
