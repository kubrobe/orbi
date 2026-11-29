package com.kubrobe.orbi.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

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
    /** Calmer edge used only by cards; the bottom bar keeps glassBorder*. */
    val cardBorderTop: Color,
    val cardBorderBottom: Color,
    val glassStrongFill: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val expense: Color,
    val income: Color,
    val accent: Color,
    val onAccent: Color,
    /** A second, contrasting hue used for chart gradients so charts are not one flat color. */
    val accent2: Color,
    val isDark: Boolean,
    /** Bank-card gradients for the wallet stack on Home (same in both modes: white text on top). */
    val cardGradients: List<List<Color>>,
)

/** The accent themes the user can pick in Settings. GOLD (matches the app icon) is the default. */
enum class AccentTheme { GOLD, TEAL, VIOLET, LIME, GRAPHITE, EMBER, SAPPHIRE, EMERALD, PLUM }

/** Everything that differs between accent themes. Light-mode accents are darker so text on them stays readable. */
private class AccentSpec(
    val darkAccent: Color,
    val onDarkAccent: Color,
    val accent2: Color,
    val lightAccent: Color,
    val darkBg: Color,
    val lightBg: Color,
    val darkBlobs: List<Color>,
    val lightBlobs: List<Color>,
    val darkText: Color,
    val darkText2: Color,
    val lightText: Color,
    val lightText2: Color,
    val darkStrong: Color,
    /** Three bank-card gradients (light stop first). Every stop keeps white text at >= 4.5:1. */
    val cards: List<List<Color>>,
)

private fun c(hex: Long) = Color(hex)

private val Specs: Map<AccentTheme, AccentSpec> = mapOf(
    // Gold coin on near-black, like the app icon. Light mode uses a deep amber so white text on it stays readable.
    AccentTheme.GOLD to AccentSpec(
        darkAccent = c(0xFFF5C451), onDarkAccent = c(0xFF14110A), accent2 = c(0xFFF97316), lightAccent = c(0xFF92400E),
        darkBg = c(0xFF0F0F13), lightBg = c(0xFFFBF7EE),
        darkBlobs = listOf(c(0x66F59E0B), c(0x47FBBF24), c(0x38EA580C)),
        lightBlobs = listOf(c(0x66FBBF24), c(0x4DF59E0B), c(0x33FB923C)),
        darkText = c(0xFFFFFBF0), darkText2 = c(0xFFD6C9A8), lightText = c(0xFF231A06), lightText2 = c(0xFF5B4A26),
        darkStrong = c(0xFF2A2210),
        cards = listOf(
            listOf(c(0xFFB45309), c(0xFF92400E), c(0xFF451A03)),
            listOf(c(0xFF78350F), c(0xFF7C2D12), c(0xFF1C1917)),
            listOf(c(0xFF3F3F46), c(0xFF27272A), c(0xFF09090B)),
        ),
    ),
    AccentTheme.TEAL to AccentSpec(
        darkAccent = Teal400, onDarkAccent = Ink950, accent2 = c(0xFF818CF8), lightAccent = Teal700,
        darkBg = Ink950, lightBg = Mist50,
        darkBlobs = listOf(Teal500.copy(alpha = 0.55f), Aqua400.copy(alpha = 0.30f), Indigo400.copy(alpha = 0.28f)),
        lightBlobs = listOf(Teal400.copy(alpha = 0.45f), Aqua400.copy(alpha = 0.30f), Indigo400.copy(alpha = 0.22f)),
        darkText = c(0xFFF1FFFD), darkText2 = c(0xFFB4D6D2), lightText = c(0xFF062A2E), lightText2 = c(0xFF3D5F62),
        darkStrong = c(0xFF0B2A30),
        cards = listOf(
            listOf(c(0xFF0F766E), c(0xFF155E75), c(0xFF1E3A8A)),
            listOf(c(0xFFB45309), c(0xFFC2410C), c(0xFF9D174D)),
            listOf(c(0xFF6D28D9), c(0xFF4F46E5), c(0xFF0369A1)),
        ),
    ),
    AccentTheme.VIOLET to AccentSpec(
        darkAccent = c(0xFFA78BFA), onDarkAccent = c(0xFF0A0716), accent2 = c(0xFFF472B6), lightAccent = c(0xFF6D28D9),
        darkBg = c(0xFF0A0716), lightBg = c(0xFFF6F3FF),
        darkBlobs = listOf(c(0x998B5CF6), c(0x4DEC4899), c(0x473B82F6)),
        lightBlobs = listOf(c(0x668B5CF6), c(0x47F472B6), c(0x3860A5FA)),
        darkText = c(0xFFF5F3FF), darkText2 = c(0xFFC9BFF0), lightText = c(0xFF1E1038), lightText2 = c(0xFF4B3F75),
        darkStrong = c(0xFF1A1236),
        cards = listOf(
            listOf(c(0xFF6D28D9), c(0xFF4338CA), c(0xFF1E1B4B)),
            listOf(c(0xFFBE185D), c(0xFF9D174D), c(0xFF4C1D95)),
            listOf(c(0xFF0369A1), c(0xFF1D4ED8), c(0xFF312E81)),
        ),
    ),
    AccentTheme.LIME to AccentSpec(
        darkAccent = c(0xFFBEF264), onDarkAccent = c(0xFF06120C), accent2 = c(0xFF2DD4BF), lightAccent = c(0xFF4D7C0F),
        darkBg = c(0xFF06120C), lightBg = c(0xFFF5FBEA),
        darkBlobs = listOf(c(0x66A3E635), c(0x5910B981), c(0x4714B8A6)),
        lightBlobs = listOf(c(0x73A3E635), c(0x4D34D399), c(0x3322D3EE)),
        darkText = c(0xFFF4FFF0), darkText2 = c(0xFFBCD6BE), lightText = c(0xFF10230F), lightText2 = c(0xFF3F5A3A),
        darkStrong = c(0xFF0E2A18),
        cards = listOf(
            listOf(c(0xFF4D7C0F), c(0xFF047857), c(0xFF064E3B)),
            listOf(c(0xFFB45309), c(0xFF92400E), c(0xFF78350F)),
            listOf(c(0xFF0369A1), c(0xFF0F766E), c(0xFF134E4A)),
        ),
    ),
    // Dark grey. In dark mode the accent has to be a light grey to be readable on a near-black screen;
    // in light mode it really is dark grey.
    AccentTheme.GRAPHITE to AccentSpec(
        darkAccent = c(0xFFD4D4D8), onDarkAccent = c(0xFF0B0B0D), accent2 = c(0xFF38BDF8), lightAccent = c(0xFF374151),
        darkBg = c(0xFF0B0B0D), lightBg = c(0xFFF4F4F5),
        // Grey base with soft amber / sky / violet glows so the screen is not monochrome.
        darkBlobs = listOf(c(0x4DF59E0B), c(0x4038BDF8), c(0x40A78BFA)),
        lightBlobs = listOf(c(0x4DFBBF24), c(0x4D7DD3FC), c(0x4DC4B5FD)),
        darkText = c(0xFFF4F4F5), darkText2 = c(0xFFB4B4BC), lightText = c(0xFF18181B), lightText2 = c(0xFF4B5563),
        darkStrong = c(0xFF1C1C20),
        cards = listOf(
            listOf(c(0xFF52525B), c(0xFF3F3F46), c(0xFF18181B)),
            listOf(c(0xFF57534E), c(0xFF44403C), c(0xFF1C1917)),
            listOf(c(0xFF475569), c(0xFF334155), c(0xFF0F172A)),
        ),
    ),
    AccentTheme.EMBER to AccentSpec(
        darkAccent = c(0xFFFB923C), onDarkAccent = c(0xFF1A0F08), accent2 = c(0xFFFB7185), lightAccent = c(0xFF9A3412),
        darkBg = c(0xFF100C0A), lightBg = c(0xFFFFF7F0),
        darkBlobs = listOf(c(0x66EA580C), c(0x47E11D48), c(0x38F59E0B)),
        lightBlobs = listOf(c(0x66FB923C), c(0x4DF43F5E), c(0x33FBBF24)),
        darkText = c(0xFFFFF8F1), darkText2 = c(0xFFD8C2B0), lightText = c(0xFF2A1408), lightText2 = c(0xFF6B4A33),
        darkStrong = c(0xFF2A1810),
        cards = listOf(
            listOf(c(0xFFC2410C), c(0xFF9A3412), c(0xFF431407)),
            listOf(c(0xFF9F1239), c(0xFF7F1D1D), c(0xFF3B0A0A)),
            listOf(c(0xFF78350F), c(0xFF713F12), c(0xFF1C1917)),
        ),
    ),
    AccentTheme.SAPPHIRE to AccentSpec(
        darkAccent = c(0xFF7DD3FC), onDarkAccent = c(0xFF06101C), accent2 = c(0xFF818CF8), lightAccent = c(0xFF0369A1),
        darkBg = c(0xFF070B14), lightBg = c(0xFFF1F7FE),
        darkBlobs = listOf(c(0x662563EB), c(0x4006B6D4), c(0x336366F1)),
        lightBlobs = listOf(c(0x592563EB), c(0x4006B6D4), c(0x336366F1)),
        darkText = c(0xFFF1F7FF), darkText2 = c(0xFFB6C6DE), lightText = c(0xFF0B1B33), lightText2 = c(0xFF3F5575),
        darkStrong = c(0xFF0F1A30),
        cards = listOf(
            listOf(c(0xFF1D4ED8), c(0xFF1E3A8A), c(0xFF0B1230)),
            listOf(c(0xFF0369A1), c(0xFF075985), c(0xFF0C4A6E)),
            listOf(c(0xFF4F46E5), c(0xFF3730A3), c(0xFF1E1B4B)),
        ),
    ),
    AccentTheme.EMERALD to AccentSpec(
        darkAccent = c(0xFF6EE7B7), onDarkAccent = c(0xFF05130C), accent2 = c(0xFFFDE68A), lightAccent = c(0xFF047857),
        darkBg = c(0xFF080C0A), lightBg = c(0xFFF0FBF6),
        darkBlobs = listOf(c(0x6610B981), c(0x4014B8A6), c(0x3384CC16)),
        lightBlobs = listOf(c(0x6634D399), c(0x4D14B8A6), c(0x3384CC16)),
        darkText = c(0xFFF0FFF7), darkText2 = c(0xFFB5D6C4), lightText = c(0xFF0A2216), lightText2 = c(0xFF365B45),
        darkStrong = c(0xFF0D2A1C),
        cards = listOf(
            listOf(c(0xFF047857), c(0xFF065F46), c(0xFF022C22)),
            listOf(c(0xFF0F766E), c(0xFF115E59), c(0xFF042F2E)),
            listOf(c(0xFF4D7C0F), c(0xFF3F6212), c(0xFF1A2E05)),
        ),
    ),
    AccentTheme.PLUM to AccentSpec(
        darkAccent = c(0xFFF9A8D4), onDarkAccent = c(0xFF1A0814), accent2 = c(0xFFC4B5FD), lightAccent = c(0xFF9D174D),
        darkBg = c(0xFF0D0810), lightBg = c(0xFFFDF4F9),
        darkBlobs = listOf(c(0x66BE185D), c(0x407C3AED), c(0x33F59E0B)),
        lightBlobs = listOf(c(0x66F472B6), c(0x4D8B5CF6), c(0x33FBBF24)),
        darkText = c(0xFFFFF4FA), darkText2 = c(0xFFDCC0D0), lightText = c(0xFF2A0E20), lightText2 = c(0xFF6B3F58),
        darkStrong = c(0xFF241028),
        cards = listOf(
            listOf(c(0xFF9D174D), c(0xFF6B21A8), c(0xFF1E1B4B)),
            listOf(c(0xFFBE185D), c(0xFF9D174D), c(0xFF4C0519)),
            listOf(c(0xFF7E22CE), c(0xFF5B21B6), c(0xFF2E1065)),
        ),
    ),
)

fun glassColorsFor(accent: AccentTheme, dark: Boolean): GlassColors {
    val sp = Specs.getValue(accent)
    return if (dark) GlassColors(
        // Quiet Glass: pure black (AMOLED), no colored glow, faint glass cards with thin edges.
        background = Color.Black,
        blobA = Color.Transparent, blobB = Color.Transparent, blobC = Color.Transparent,
        glassFillTop = Color.White.copy(alpha = 0.075f),
        glassFillBottom = Color.White.copy(alpha = 0.04f),
        glassBorderTop = Color.White.copy(alpha = 0.30f),
        glassBorderBottom = Color.White.copy(alpha = 0.06f),
        cardBorderTop = Color.White.copy(alpha = 0.14f),
        cardBorderBottom = Color.White.copy(alpha = 0.05f),
        glassStrongFill = sp.darkStrong.copy(alpha = 0.82f),
        textPrimary = sp.darkText,
        textSecondary = sp.darkText2, // >= 4.5:1 on the background and on glass over it
        expense = Color(0xFFFDA4AF),
        income = Color(0xFF6EE7B7),
        accent = sp.darkAccent,
        onAccent = sp.onDarkAccent,
        accent2 = sp.accent2,
        isDark = true,
        cardGradients = sp.cards,
    ) else GlassColors(
        background = sp.lightBg,
        blobA = sp.lightBlobs[0], blobB = sp.lightBlobs[1], blobC = sp.lightBlobs[2],
        glassFillTop = Color.White.copy(alpha = 0.78f),
        glassFillBottom = Color.White.copy(alpha = 0.52f),
        glassBorderTop = Color.White.copy(alpha = 0.95f),
        glassBorderBottom = Color.White.copy(alpha = 0.40f),
        cardBorderTop = Color.White.copy(alpha = 0.95f),
        cardBorderBottom = Color.White.copy(alpha = 0.40f),
        glassStrongFill = Color.White.copy(alpha = 0.92f),
        textPrimary = sp.lightText,
        textSecondary = sp.lightText2, // >= 4.5:1 on white glass
        expense = Color(0xFFBE123C),
        income = Color(0xFF047857),
        accent = sp.lightAccent,
        onAccent = Color.White,
        accent2 = lerp(sp.accent2, Color.Black, 0.25f),
        isDark = false,
        cardGradients = sp.cards,
    )
}

val DarkGlass = glassColorsFor(AccentTheme.TEAL, dark = true)
val LightGlass = glassColorsFor(AccentTheme.TEAL, dark = false)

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
