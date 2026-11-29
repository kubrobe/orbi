package com.kubrobe.orbi.domain

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.kubrobe.orbi.ui.theme.AccentTheme
import com.kubrobe.orbi.ui.theme.glassColorsFor
import org.junit.Assert.assertTrue
import org.junit.Test

/** WCAG contrast for every accent theme in both modes: text >= 4.5:1, white text on wallet cards >= 4.5:1. */
class ThemeContrastTest {
    private fun contrast(a: Color, b: Color): Double {
        val la = a.luminance().toDouble()
        val lb = b.luminance().toDouble()
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }

    @Test fun textAndAccentsAreReadableInEveryTheme() {
        for (accent in AccentTheme.entries) for (dark in listOf(true, false)) {
            val g = glassColorsFor(accent, dark)
            val tag = "$accent dark=$dark"
            assertTrue("$tag primary text", contrast(g.textPrimary, g.background) >= 7.0)
            assertTrue("$tag secondary text", contrast(g.textSecondary, g.background) >= 4.5)
            assertTrue("$tag text on accent", contrast(g.onAccent, g.accent) >= 4.5)
            assertTrue("$tag accent on background", contrast(g.accent, g.background) >= 3.0)
            assertTrue("$tag expense", contrast(g.expense, g.background) >= 3.0)
            assertTrue("$tag income", contrast(g.income, g.background) >= 3.0)
        }
    }

    @Test fun whiteTextOnWalletCardsIsReadable() {
        for (accent in AccentTheme.entries) {
            val cards = glassColorsFor(accent, true).cardGradients
            assertTrue(cards.size >= 3)
            for (stops in cards) for (stop in stops) {
                assertTrue("$accent $stop", contrast(Color.White, stop) >= 4.5)
            }
        }
    }
}
