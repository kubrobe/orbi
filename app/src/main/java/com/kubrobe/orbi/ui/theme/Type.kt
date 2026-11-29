package com.kubrobe.orbi.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.kubrobe.orbi.R

val JakartaSans = FontFamily(
    Font(R.font.plus_jakarta_sans_regular, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans_medium, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans_semibold, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans_bold, FontWeight.Bold),
    Font(R.font.plus_jakarta_sans_extrabold, FontWeight.ExtraBold),
)

/** Space Grotesk (variable font): used only for big amounts, so balances have their own character. */
@OptIn(ExperimentalTextApi::class)
val DisplayFont = FontFamily(
    Font(R.font.space_grotesk, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
    Font(R.font.space_grotesk, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
    Font(R.font.space_grotesk, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
)

private fun style(size: Int, weight: FontWeight, line: Int, tracking: Double = 0.0) = TextStyle(
    fontFamily = JakartaSans,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = tracking.sp,
)

val OrbiTypography = Typography(
    displayLarge = style(48, FontWeight.ExtraBold, 56, -1.0),
    displayMedium = style(40, FontWeight.ExtraBold, 48, -0.8),
    displaySmall = style(34, FontWeight.Bold, 42, -0.5),
    headlineLarge = style(30, FontWeight.Bold, 38, -0.4),
    headlineMedium = style(26, FontWeight.Bold, 34, -0.3),
    headlineSmall = style(22, FontWeight.Bold, 30, -0.2),
    titleLarge = style(20, FontWeight.Bold, 28),
    titleMedium = style(16, FontWeight.SemiBold, 24),
    titleSmall = style(14, FontWeight.SemiBold, 20),
    bodyLarge = style(16, FontWeight.Normal, 24),
    bodyMedium = style(14, FontWeight.Normal, 21),
    bodySmall = style(12, FontWeight.Normal, 18),
    labelLarge = style(14, FontWeight.SemiBold, 20),
    labelMedium = style(12, FontWeight.Medium, 16, 0.2),
    labelSmall = style(11, FontWeight.Medium, 16, 0.3),
)

/** Money is always shown with tabular (equal-width) digits so amounts don't jiggle. */
fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

/** Big-number look: Space Grotesk with tabular digits. Use for balances and the add-expense amount. */
fun TextStyle.display(): TextStyle = copy(fontFamily = DisplayFont, fontFeatureSettings = "tnum")
