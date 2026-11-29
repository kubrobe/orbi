package com.kubrobe.orbi.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Brand palette — teal / aqua glass. See design-system/MASTER.md.
val Teal300 = Color(0xFF5EEAD4)
val Teal400 = Color(0xFF2DD4BF)
val Teal500 = Color(0xFF14B8A6)
val Teal600 = Color(0xFF0D9488)
val Teal700 = Color(0xFF0F766E)
val Aqua400 = Color(0xFF22D3EE)
val Indigo400 = Color(0xFF818CF8)
val Ink950 = Color(0xFF05161A)
val Ink900 = Color(0xFF082228)
val Ink800 = Color(0xFF0E3239)
val Mist50 = Color(0xFFF2FBFA)
val Mist100 = Color(0xFFE3F4F2)
val Coral400 = Color(0xFFFB7185)
val Mint400 = Color(0xFF34D399)

/** Glass-specific tokens that Material3's colorScheme has no slot for. */
@Immutable
data class GlassColors(
    val background: Color,
    val blobA: Color,
    val blobB: Color,
    val blobC: Color,
    val glassFillTop: Color,
    val glassFillBottom: Color,
    val glassBorderTop: Color,
    val glassBorderBottom: Color,
    val glassStrongFill: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val expense: Color,
    val income: Color,
    val accent: Color,
    val onAccent: Color,
    val isDark: Boolean,
)

val DarkGlass = GlassColors(
    background = Ink950,
    blobA = Teal500.copy(alpha = 0.55f),
    blobB = Aqua400.copy(alpha = 0.30f),
    blobC = Indigo400.copy(alpha = 0.28f),
    glassFillTop = Color.White.copy(alpha = 0.13f),
    glassFillBottom = Color.White.copy(alpha = 0.05f),
    glassBorderTop = Color.White.copy(alpha = 0.30f),
    glassBorderBottom = Color.White.copy(alpha = 0.06f),
    glassStrongFill = Color(0xFF0B2A30).copy(alpha = 0.82f),
    textPrimary = Color(0xFFF1FFFD),
    textSecondary = Color(0xFFB4D6D2), // ≥ 4.5:1 on Ink950 and on glass over Ink950
    expense = Color(0xFFFDA4AF),
    income = Color(0xFF6EE7B7),
    accent = Teal400,
    onAccent = Ink950,
    isDark = true,
)

val LightGlass = GlassColors(
    background = Mist50,
    blobA = Teal400.copy(alpha = 0.45f),
    blobB = Aqua400.copy(alpha = 0.30f),
    blobC = Indigo400.copy(alpha = 0.22f),
    glassFillTop = Color.White.copy(alpha = 0.78f),
    glassFillBottom = Color.White.copy(alpha = 0.52f),
    glassBorderTop = Color.White.copy(alpha = 0.95f),
    glassBorderBottom = Color.White.copy(alpha = 0.40f),
    glassStrongFill = Color.White.copy(alpha = 0.92f),
    textPrimary = Color(0xFF062A2E),
    textSecondary = Color(0xFF3D5F62), // ≥ 4.5:1 on white glass
    expense = Color(0xFFBE123C),
    income = Color(0xFF047857),
    accent = Teal700,
    onAccent = Color.White,
    isDark = false,
)

val LocalGlass = staticCompositionLocalOf { DarkGlass }

/** Category / wallet accent colors, picked by index. Readable on both themes. */
val AccentPalette = listOf(
    Color(0xFFF59E0B), // amber
    Color(0xFF38BDF8), // sky
    Color(0xFFA78BFA), // violet
    Color(0xFF34D399), // emerald
    Color(0xFFF472B6), // pink
    Color(0xFF22D3EE), // cyan
    Color(0xFF818CF8), // indigo
    Color(0xFFFB923C), // orange
    Color(0xFFF87171), // red
    Color(0xFFE879F9), // fuchsia
    Color(0xFF94A3B8), // slate
    Color(0xFF2DD4BF), // teal (transfers)
)

fun accentFor(index: Int): Color = AccentPalette[((index % AccentPalette.size) + AccentPalette.size) % AccentPalette.size]
