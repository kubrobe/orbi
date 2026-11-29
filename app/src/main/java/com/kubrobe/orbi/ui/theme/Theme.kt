package com.kubrobe.orbi.ui.theme

import android.app.Activity
import android.provider.Settings
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/** Material colors follow the chosen accent theme, so stock components (switches, dialogs, fields) match. */
private fun schemeFor(g: GlassColors): ColorScheme =
    if (g.isDark) darkColorScheme(
        primary = g.accent,
        onPrimary = g.onAccent,
        primaryContainer = lerp(g.background, g.accent, 0.30f),
        onPrimaryContainer = g.textPrimary,
        secondary = g.accent,
        onSecondary = g.onAccent,
        background = g.background,
        onBackground = g.textPrimary,
        surface = lerp(g.background, Color.White, 0.05f),
        onSurface = g.textPrimary,
        surfaceVariant = lerp(g.background, Color.White, 0.09f),
        onSurfaceVariant = g.textSecondary,
        surfaceContainerHigh = lerp(g.background, Color.White, 0.09f),
        outline = lerp(g.background, g.textSecondary, 0.45f),
        error = Coral400,
        onError = Ink950,
    ) else lightColorScheme(
        primary = g.accent,
        onPrimary = g.onAccent,
        primaryContainer = lerp(Color.White, g.accent, 0.16f),
        onPrimaryContainer = g.textPrimary,
        secondary = g.accent,
        onSecondary = g.onAccent,
        background = g.background,
        onBackground = g.textPrimary,
        surface = Color.White,
        onSurface = g.textPrimary,
        surfaceVariant = lerp(g.background, g.accent, 0.08f),
        onSurfaceVariant = g.textSecondary,
        surfaceContainerHigh = Color.White,
        outline = lerp(Color.White, g.textSecondary, 0.55f),
        error = Color(0xFFBE123C),
        onError = Color.White,
    )

/** True when the user turned animations off (Developer options / Accessibility "Remove animations"). */
val LocalReducedMotion = staticCompositionLocalOf { false }

/** Rounder corners everywhere stock components show up: dialogs, menus, fields, sheets. */
private val OrbiShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

/** Whether Orbi should vibrate on taps and confirmations (Settings switch). */
val LocalHapticsEnabled = staticCompositionLocalOf { true }

@Composable
fun OrbiTheme(
    darkTheme: Boolean,
    accent: AccentTheme = AccentTheme.GRAPHITE,
    haptics: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val reducedMotion = remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val glass = remember(accent, darkTheme) { glassColorsFor(accent, darkTheme) }
    val scheme = remember(glass) { schemeFor(glass) }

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
        LocalGlass provides glass,
        LocalReducedMotion provides reducedMotion,
        LocalHapticsEnabled provides haptics,
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = OrbiTypography,
            shapes = OrbiShapes,
            content = content,
        )
    }
}
