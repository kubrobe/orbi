package com.kubrobe.orbi.ui.settings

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kubrobe.orbi.BuildConfig
import com.kubrobe.orbi.R
import com.kubrobe.orbi.data.prefs.ThemeMode
import com.kubrobe.orbi.ui.AppViewModelProvider
import com.kubrobe.orbi.ui.components.GlassChip
import com.kubrobe.orbi.ui.components.IconBadge
import com.kubrobe.orbi.ui.components.ScreenTitle
import com.kubrobe.orbi.ui.components.enterAnimation
import com.kubrobe.orbi.ui.theme.GlassCard
import com.kubrobe.orbi.ui.theme.LocalGlass

@Composable
fun SettingsScreen(
    contentPadding: PaddingValues,
    viewModel: SettingsViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    var language by remember { mutableStateOf(viewModel.currentLanguage()) }
    val g = LocalGlass.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "title") { ScreenTitle(stringResource(R.string.settings_title)) }

        item(key = "language") {
            SettingsSection(Icons.Rounded.Translate, stringResource(R.string.settings_language), Modifier.enterAnimation(1)) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
            SettingsSection(Icons.Rounded.DarkMode, stringResource(R.string.settings_theme), Modifier.enterAnimation(2)) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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

        item(key = "about") {
            SettingsSection(Icons.Rounded.Lock, stringResource(R.string.settings_about), Modifier.enterAnimation(3)) {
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

@Composable
private fun SettingsSection(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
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
