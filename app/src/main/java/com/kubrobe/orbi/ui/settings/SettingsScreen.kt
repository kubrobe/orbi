@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.kubrobe.orbi.ui.settings

import com.kubrobe.orbi.ui.components.rememberHaptics
import com.kubrobe.orbi.ui.theme.glassColorsFor
import com.kubrobe.orbi.ui.theme.AccentTheme
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import com.kubrobe.orbi.domain.AiUrl
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import com.kubrobe.orbi.data.prefs.AppSettings
import com.kubrobe.orbi.security.Biometrics
import com.kubrobe.orbi.security.findFragmentActivity
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kubrobe.orbi.BuildConfig
import com.kubrobe.orbi.R
import com.kubrobe.orbi.data.prefs.ThemeMode
import com.kubrobe.orbi.domain.CurrencyCode
import com.kubrobe.orbi.ui.AppViewModelProvider
import com.kubrobe.orbi.ui.LocalSnackbarHost
import com.kubrobe.orbi.ui.components.GlassChip
import com.kubrobe.orbi.ui.components.IconBadge
import com.kubrobe.orbi.ui.components.ScreenTitle
import com.kubrobe.orbi.ui.components.enterAnimation
import com.kubrobe.orbi.ui.theme.GlassCard
import com.kubrobe.orbi.ui.theme.LocalGlass
import com.kubrobe.orbi.ui.theme.tabular
import kotlinx.coroutines.launch
import java.math.BigDecimal

@Composable
fun SettingsScreen(
    contentPadding: PaddingValues,
    onOpenCapture: () -> Unit,
    onOpenImport: () -> Unit,
    onOpenRecurring: () -> Unit,
    onOpenBackup: () -> Unit,
    viewModel: SettingsViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val settings = state.settings
    var language by remember { mutableStateOf(viewModel.currentLanguage()) }
    val g = LocalGlass.current
    val snackbar = LocalSnackbarHost.current
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current

    val msgBudgetSaved = stringResource(R.string.settings_budget_saved)
    val msgRatesOk = stringResource(R.string.rates_refreshed)
    val msgRatesFail = stringResource(R.string.rates_failed)

    // Budget text mirrors the stored budget until the user edits it.
    var budgetText by rememberSaveable { mutableStateOf("") }
    var budgetEdited by rememberSaveable { mutableStateOf(false) }
    var budgetError by remember { mutableStateOf(false) }
    LaunchedEffect(state.budgetInMain, settings.mainCurrency) {
        if (!budgetEdited) {
            val b = state.budgetInMain ?: 0L
            budgetText = if (b <= 0L) "" else plainAmount(b, settings.mainCurrency)
        }
    }
    val saveBudget: () -> Unit = {
        focus.clearFocus()
        viewModel.saveBudget(budgetText) { ok ->
            budgetError = !ok
            if (ok) {
                budgetEdited = false
                scope.launch { snackbar.showSnackbar(msgBudgetSaved) }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "title") { ScreenTitle(stringResource(R.string.settings_title)) }

        item(key = "capture") {
            LinkRow(Icons.Rounded.NotificationsActive, stringResource(R.string.capture_title), stringResource(R.string.settings_capture_body), onOpenCapture, Modifier.enterAnimation(1))
        }
        item(key = "import") {
            LinkRow(Icons.Rounded.Description, stringResource(R.string.import_title), stringResource(R.string.settings_import_body), onOpenImport, Modifier.enterAnimation(1))
        }

        item(key = "recurring") {
            LinkRow(Icons.Rounded.Autorenew, stringResource(R.string.recurring_title), stringResource(R.string.settings_recurring_body), onOpenRecurring, Modifier.enterAnimation(1))
        }

        item(key = "backup") {
            LinkRow(Icons.Rounded.Backup, stringResource(R.string.backup_title), stringResource(R.string.settings_backup_body), onOpenBackup, Modifier.enterAnimation(1))
        }

        item(key = "budget") {
            SettingsSection(Icons.Rounded.Savings, stringResource(R.string.settings_budget), Modifier.enterAnimation(1)) {
                OutlinedTextField(
                    value = budgetText,
                    onValueChange = { raw ->
                        // Forgiving input: spaces and commas people type out of habit are ignored.
                        budgetText = raw.filter { it.isDigit() || it == '.' }.take(16)
                        budgetEdited = true
                        budgetError = false
                    },
                    label = { Text(stringResource(R.string.settings_budget_amount)) },
                    suffix = { Text(currencyLabel(settings.mainCurrency)) },
                    singleLine = true,
                    isError = budgetError,
                    supportingText = {
                        Text(stringResource(if (budgetError) R.string.error_amount_too_big else R.string.settings_budget_help))
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { saveBudget() }),
                    modifier = Modifier.fillMaxWidth(),
                )
                TextButton(onClick = saveBudget) { Text(stringResource(R.string.action_save), color = g.accent) }

                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalIconButton(onClick = { viewModel.changeStartDay(-1) }, enabled = settings.budgetStartDay > 1) {
                        Icon(Icons.Rounded.Remove, contentDescription = stringResource(R.string.cd_day_minus))
                    }
                    Text(
                        stringResource(R.string.settings_start_day, settings.budgetStartDay),
                        style = MaterialTheme.typography.titleSmall,
                        color = g.textPrimary,
                        modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                    )
                    FilledTonalIconButton(onClick = { viewModel.changeStartDay(1) }, enabled = settings.budgetStartDay < 28) {
                        Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.cd_day_plus))
                    }
                }
                Text(stringResource(R.string.settings_start_day_help), style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
            }
        }

        item(key = "currency") {
            SettingsSection(Icons.Rounded.CurrencyExchange, stringResource(R.string.settings_main_currency), Modifier.enterAnimation(2)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CurrencyCode.entries.forEach { c ->
                        GlassChip(c.name, selected = settings.mainCurrency == c, onClick = {
                            budgetEdited = false
                            viewModel.setMainCurrency(c)
                        })
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.settings_main_currency_help), style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.settings_rates), style = MaterialTheme.typography.labelLarge, color = g.textSecondary)
                if (state.rates.uzsPerUnit.isEmpty()) {
                    Text(stringResource(R.string.settings_rates_none), style = MaterialTheme.typography.bodyMedium, color = g.textPrimary)
                } else {
                    val som = stringResource(R.string.currency_uzs)
                    listOf(CurrencyCode.USD, CurrencyCode.KRW).forEach { c ->
                        val rate = state.rates.uzsPerUnit[c]
                        if (rate != null) {
                            Text(
                                stringResource(R.string.rate_line, c.name, "${rate.stripTrailingZeros().toPlainString()} $som"),
                                style = MaterialTheme.typography.bodyMedium.tabular(),
                                color = g.textPrimary,
                            )
                        }
                    }
                    Text(
                        stringResource(R.string.settings_rates_info, state.rates.rateDate),
                        style = MaterialTheme.typography.bodySmall,
                        color = g.textSecondary,
                    )
                }
                TextButton(onClick = {
                    viewModel.refreshRates { ok -> scope.launch { snackbar.showSnackbar(if (ok) msgRatesOk else msgRatesFail) } }
                }) { Text(stringResource(R.string.settings_rates_refresh), color = g.accent) }
            }
        }

        item(key = "security") {
            SecuritySection(
                enabled = settings.lockEnabled,
                timeoutSec = settings.lockTimeoutSec,
                widgetHide = settings.widgetHideAmounts,
                viewModel = viewModel,
                modifier = Modifier.enterAnimation(3),
            )
        }

        item(key = "language") {
            SettingsSection(Icons.Rounded.Translate, stringResource(R.string.settings_language), Modifier.enterAnimation(4)) {
                androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppLanguage.entries.forEach { lang ->
                        GlassChip(
                            label = stringResource(
                                when (lang) {
                                    AppLanguage.SYSTEM -> R.string.lang_system
                                    AppLanguage.ENGLISH -> R.string.lang_en
                                    AppLanguage.UZBEK -> R.string.lang_uz
                                    AppLanguage.RUSSIAN -> R.string.lang_ru
                                }
                            ),
                            selected = lang == language,
                            onClick = {
                                language = lang
                                viewModel.setLanguage(lang)
                            },
                        )
                    }
                }
            }
        }

        item(key = "theme") {
            SettingsSection(Icons.Rounded.DarkMode, stringResource(R.string.settings_theme), Modifier.enterAnimation(5)) {
                androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        GlassChip(
                            label = stringResource(
                                when (mode) {
                                    ThemeMode.SYSTEM -> R.string.theme_system
                                    ThemeMode.LIGHT -> R.string.theme_light
                                    ThemeMode.DARK -> R.string.theme_dark
                                }
                            ),
                            selected = settings.themeMode == mode,
                            onClick = { viewModel.setTheme(mode) },
                            icon = when (mode) {
                                ThemeMode.SYSTEM -> Icons.Rounded.PhoneAndroid
                                ThemeMode.LIGHT -> Icons.Rounded.LightMode
                                ThemeMode.DARK -> Icons.Rounded.DarkMode
                            },
                        )
                    }
                }
            }
        }

        item(key = "accent") {
            SettingsSection(Icons.Rounded.Palette, stringResource(R.string.settings_accent), Modifier.enterAnimation(6)) {
                androidx.compose.foundation.layout.FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AccentTheme.entries.forEach { accent ->
                        AccentSwatch(
                            accent = accent,
                            selected = settings.accent == accent,
                            onClick = { viewModel.setAccent(accent) },
                        )
                    }
                }
            }
        }

        item(key = "reminders") {
            RemindersSection(
                reminderEnabled = settings.reminderEnabled,
                minuteOfDay = settings.reminderMinuteOfDay,
                weeklyEnabled = settings.weeklySummaryEnabled,
                onReminderChange = viewModel::setReminderEnabled,
                onTimeChange = viewModel::setReminderTime,
                onWeeklyChange = viewModel::setWeeklySummaryEnabled,
                modifier = Modifier.enterAnimation(7),
            )
        }

        item(key = "ai") {
            AiSection(
                savedUrl = settings.aiUrl,
                savedToken = settings.aiToken,
                shareDetails = settings.aiShareDetails,
                onSave = viewModel::saveAi,
                onShareChange = viewModel::setAiShareDetails,
                modifier = Modifier.enterAnimation(7),
            )
        }

        item(key = "haptics") {
            SettingsSection(Icons.Rounded.Vibration, stringResource(R.string.settings_haptics), Modifier.enterAnimation(7)) {
                SwitchRow(
                    title = stringResource(R.string.settings_haptics_title),
                    body = stringResource(R.string.settings_haptics_body),
                    checked = settings.hapticsEnabled,
                    onCheckedChange = { viewModel.setHapticsEnabled(it) },
                )
            }
        }

        item(key = "about") {
            SettingsSection(Icons.Rounded.Lock, stringResource(R.string.settings_about), Modifier.enterAnimation(8)) {
                Text(stringResource(R.string.settings_privacy), style = MaterialTheme.typography.bodyMedium, color = g.textPrimary)
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
                    style = MaterialTheme.typography.bodySmall,
                    color = g.textSecondary,
                )
            }
        }
    }
}

/** Fingerprint lock: on/off (needs a successful check to turn on), when to ask again, widget privacy. */
@Composable
private fun SecuritySection(
    enabled: Boolean,
    timeoutSec: Int,
    widgetHide: Boolean,
    viewModel: SettingsViewModel,
    modifier: Modifier = Modifier,
) {
    val g = LocalGlass.current
    val context = LocalContext.current
    val snackbar = LocalSnackbarHost.current
    val scope = rememberCoroutineScope()
    val msgNoLock = stringResource(R.string.lock_no_screen_lock)
    val promptTitle = stringResource(R.string.lock_enable_prompt_title)
    val promptSubtitle = stringResource(R.string.lock_prompt_subtitle)

    val toggle: (Boolean) -> Unit = toggle@{ turnOn ->
        if (!turnOn) {
            viewModel.disableLock()
            return@toggle
        }
        val activity = context.findFragmentActivity() ?: return@toggle
        if (!Biometrics.isAvailable(context)) {
            scope.launch { snackbar.showSnackbar(msgNoLock) }
            return@toggle
        }
        Biometrics.authenticate(activity, promptTitle, promptSubtitle, viewModel.lock) { result ->
            when (result) {
                Biometrics.Result.Success -> viewModel.enableLock()
                Biometrics.Result.Cancelled -> Unit
                is Biometrics.Result.Error -> scope.launch { snackbar.showSnackbar(result.message.toString()) }
            }
        }
    }

    SettingsSection(Icons.Rounded.Fingerprint, stringResource(R.string.settings_security), modifier) {
        SwitchRow(
            title = stringResource(R.string.lock_setting),
            body = stringResource(R.string.lock_setting_help),
            checked = enabled,
            onCheckedChange = toggle,
        )
        if (enabled) {
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.lock_after), style = MaterialTheme.typography.labelLarge, color = g.textSecondary)
            Spacer(Modifier.height(8.dp))
            androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppSettings.LOCK_TIMEOUTS.forEach { sec ->
                    GlassChip(
                        label = when (sec) {
                            0 -> stringResource(R.string.lock_after_now)
                            in 1..59 -> stringResource(R.string.lock_after_seconds, sec)
                            else -> stringResource(R.string.lock_after_minutes, sec / 60)
                        },
                        selected = sec == timeoutSec,
                        onClick = { viewModel.setLockTimeout(sec) },
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            SwitchRow(
                title = stringResource(R.string.widget_hide_setting),
                body = stringResource(R.string.widget_hide_setting_help),
                checked = widgetHide,
                onCheckedChange = viewModel::setWidgetHideAmounts,
            )
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.lock_privacy_note), style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
        }
    }
}

/** One accent choice: a round swatch (48dp target) with its name under it; the selected one has a check. */
@Composable
private fun AccentSwatch(accent: AccentTheme, selected: Boolean, onClick: () -> Unit) {
    val g = LocalGlass.current
    val preview = remember(accent, g.isDark) { glassColorsFor(accent, g.isDark) }
    val name = stringResource(
        when (accent) {
            AccentTheme.GOLD -> R.string.accent_gold
            AccentTheme.TEAL -> R.string.accent_teal
            AccentTheme.VIOLET -> R.string.accent_violet
            AccentTheme.LIME -> R.string.accent_lime
            AccentTheme.GRAPHITE -> R.string.accent_graphite
            AccentTheme.EMBER -> R.string.accent_ember
            AccentTheme.SAPPHIRE -> R.string.accent_sapphire
            AccentTheme.EMERALD -> R.string.accent_emerald
            AccentTheme.PLUM -> R.string.accent_plum
        }
    )
    val haptics = rememberHaptics()
    Column(
        Modifier
            .width(72.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = { if (!selected) haptics.tick(); onClick() }),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(preview.accent, preview.accent2)))
                .border(if (selected) 3.dp else 1.dp, if (selected) g.textPrimary else g.glassBorderTop, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) Icon(Icons.Rounded.Check, contentDescription = null, tint = preview.onAccent, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(
            name,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) g.textPrimary else g.textSecondary,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

@Composable
private fun SwitchRow(title: String, body: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val g = LocalGlass.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = g.textPrimary)
            Text(body, style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
        }
        Spacer(Modifier.width(12.dp))
        // The whole row is the toggle (bigger target); the switch itself only shows the state.
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(checkedTrackColor = g.accent, checkedThumbColor = g.onAccent),
        )
    }
}

@Composable
private fun currencyLabel(c: CurrencyCode): String =
    if (c == CurrencyCode.UZS) stringResource(R.string.currency_uzs) else c.symbol

/** Minor units → plain editable text, e.g. 1250 USD cents → "12.50", 3000000 UZS → "3000000". */
private fun plainAmount(minor: Long, c: CurrencyCode): String =
    BigDecimal.valueOf(minor).movePointLeft(c.decimals).toPlainString()

@Composable
private fun SettingsSection(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val g = LocalGlass.current
    GlassCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(icon, g.accent, size = 36.dp)
                Spacer(Modifier.width(12.dp))
                Text(title, style = MaterialTheme.typography.titleSmall, color = g.textPrimary)
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun LinkRow(icon: ImageVector, title: String, body: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val g = LocalGlass.current
    GlassCard(modifier.fillMaxWidth(), onClick = onClick) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBadge(icon, g.accent, size = 36.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = g.textPrimary)
                Text(body, style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = g.textSecondary)
        }
    }
}


/** Daily "log your spending" nudge and the Sunday summary. Both ask for notification permission when switched on (Android 13+). */
/**
 * Address and token of the user's own AI proxy (see /worker), and the privacy switch. The token is stored
 * on this phone only and shown hidden. Saving a blank address switches AI off.
 */
@Composable
private fun AiSection(
    savedUrl: String,
    savedToken: String,
    shareDetails: Boolean,
    onSave: (String, String, (Boolean) -> Unit) -> Unit,
    onShareChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val g = LocalGlass.current
    var url by androidx.compose.runtime.saveable.rememberSaveable(savedUrl) { androidx.compose.runtime.mutableStateOf(savedUrl) }
    var token by androidx.compose.runtime.saveable.rememberSaveable(savedToken) { androidx.compose.runtime.mutableStateOf(savedToken) }
    var failed by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var saved by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    SettingsSection(Icons.Rounded.AutoAwesome, stringResource(R.string.settings_ai), modifier) {
        Text(stringResource(R.string.settings_ai_body), style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
        OutlinedTextField(
            value = url,
            onValueChange = { url = it.take(200); failed = false; saved = false },
            label = { Text(stringResource(R.string.settings_ai_url)) },
            singleLine = true,
            isError = failed,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = token,
            onValueChange = { token = it.take(AiUrl.MAX_TOKEN_LENGTH); failed = false; saved = false },
            label = { Text(stringResource(R.string.settings_ai_token)) },
            singleLine = true,
            isError = failed,
            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            supportingText = if (failed) {
                { Text(stringResource(R.string.settings_ai_invalid)) }
            } else null,
            modifier = Modifier.fillMaxWidth(),
        )
        androidx.compose.material3.OutlinedButton(
            onClick = { onSave(url, token) { ok -> failed = !ok; saved = ok } },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) { Text(stringResource(if (saved) R.string.action_saved else R.string.action_save)) }
        SwitchRow(
            title = stringResource(R.string.settings_ai_share_title),
            body = stringResource(R.string.settings_ai_share_body),
            checked = shareDetails,
            onCheckedChange = onShareChange,
        )
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun RemindersSection(
    reminderEnabled: Boolean,
    minuteOfDay: Int,
    weeklyEnabled: Boolean,
    onReminderChange: (Boolean) -> Unit,
    onTimeChange: (Int) -> Unit,
    onWeeklyChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val g = LocalGlass.current
    val context = androidx.compose.ui.platform.LocalContext.current
    var showTime by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    // What to switch on once the notification permission answer arrives.
    var pending by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<Int?>(null) }
    val launcher = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { granted ->
        // Switched on either way: without permission the schedule is ready and starts working once allowed.
        when (pending) {
            1 -> onReminderChange(true)
            2 -> onWeeklyChange(true)
        }
        pending = null
        if (!granted) android.widget.Toast.makeText(context, R.string.reminder_permission_denied, android.widget.Toast.LENGTH_LONG).show()
    }
    fun turnOn(kind: Int, apply: (Boolean) -> Unit) {
        val needs = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU &&
            androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        if (needs) {
            pending = kind
            launcher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        } else apply(true)
    }

    SettingsSection(Icons.Rounded.NotificationsActive, stringResource(R.string.settings_reminders), modifier) {
        SwitchRow(
            title = stringResource(R.string.reminder_daily_title),
            body = stringResource(R.string.reminder_daily_body),
            checked = reminderEnabled,
            onCheckedChange = { on -> if (on) turnOn(1, onReminderChange) else onReminderChange(false) },
        )
        if (reminderEnabled) {
            androidx.compose.material3.OutlinedButton(onClick = { showTime = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(R.string.reminder_time, "%02d:%02d".format(minuteOfDay / 60, minuteOfDay % 60)))
            }
        }
        SwitchRow(
            title = stringResource(R.string.reminder_weekly_title),
            body = stringResource(R.string.reminder_weekly_body),
            checked = weeklyEnabled,
            onCheckedChange = { on -> if (on) turnOn(2, onWeeklyChange) else onWeeklyChange(false) },
        )
    }

    if (showTime) {
        val state = androidx.compose.material3.rememberTimePickerState(minuteOfDay / 60, minuteOfDay % 60, is24Hour = true)
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showTime = false },
            text = { androidx.compose.material3.TimePicker(state = state) },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { onTimeChange(state.hour * 60 + state.minute); showTime = false }) {
                    Text(stringResource(R.string.action_save), color = g.accent)
                }
            },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { showTime = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}
