package com.kubrobe.orbi.ui.theme

import android.app.Activity
import android.provider.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val DarkScheme = darkColorScheme(
    primary = Teal400,
    onPrimary = Ink950,
    primaryContainer = Teal700,
    onPrimaryContainer = Color(0xFFE0FFFB),
    secondary = Aqua400,
    onSecondary = Ink950,
    background = Ink950,
    onBackground = DarkGlass.textPrimary,
    surface = Ink900,
    onSurface = DarkGlass.textPrimary,
    surfaceVariant = Ink800,
    onSurfaceVariant = DarkGlass.textSecondary,
    surfaceContainerHigh = Ink800,
    outline = Color(0xFF4A7C7A),
    error = Coral400,
    onError = Ink950,
)

private val LightScheme = lightColorScheme(
    primary = Teal700,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCCFBF1),
    onPrimaryContainer = Color(0xFF042F2E),
    secondary = Color(0xFF0E7490),
    onSecondary = Color.White,
    background = Mist50,
    onBackground = LightGlass.textPrimary,
    surface = Color.White,
    onSurface = LightGlass.textPrimary,
    surfaceVariant = Mist100,
    onSurfaceVariant = LightGlass.textSecondary,
    surfaceContainerHigh = Color.White,
    outline = Color(0xFF8DB3B0),
    error = Color(0xFFBE123C),
    onError = Color.White,
)

/** True when the user turned animations off (Developer options / Accessibility "Remove animations"). */
val LocalReducedMotion = staticCompositionLocalOf { false }

@Composable
fun OrbiTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val reducedMotion = remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }

    // Match status/navigation bar icon colors to the app theme (not only the system theme).
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(
        LocalGlass provides if (darkTheme) DarkGlass else LightGlass,
        LocalReducedMotion provides reducedMotion,
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkScheme else LightScheme,
            typography = OrbiTypography,
            content = content,
        )
    }
}
