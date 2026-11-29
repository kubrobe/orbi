package com.kubrobe.orbi.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import com.kubrobe.orbi.ui.theme.LocalHapticsEnabled

/**
 * Light vibration cues. All of them are skipped when the user switched "Vibration" off in Orbi's
 * Settings, and Android itself skips them when touch feedback is off in the phone's settings.
 */
class Haptics(private val view: View, private val enabled: Boolean) {
    /** Keypad press. */
    fun tap() = perform(HapticFeedbackConstants.KEYBOARD_TAP)

    /** Moving a selection: next wallet card, chips, swipe snapping. */
    fun tick() = perform(HapticFeedbackConstants.CLOCK_TICK)

    /** Something was saved or completed. */
    fun confirm() = perform(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.LONG_PRESS)

    /** The action was refused (for example "not enough in the wallet"). */
    fun reject() = perform(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS)

    private fun perform(kind: Int) {
        if (enabled) view.performHapticFeedback(kind)
    }
}

@Composable
fun rememberHaptics(): Haptics {
    val view = LocalView.current
    val enabled = LocalHapticsEnabled.current
    return remember(view, enabled) { Haptics(view, enabled) }
}
