package com.kubrobe.orbi.ui.lock

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import com.kubrobe.orbi.ui.theme.LocalReducedMotion
import androidx.compose.ui.unit.dp
import com.kubrobe.orbi.R
import com.kubrobe.orbi.security.AppLock
import com.kubrobe.orbi.security.Biometrics
import com.kubrobe.orbi.security.findFragmentActivity
import com.kubrobe.orbi.ui.components.IconBadge
import com.kubrobe.orbi.ui.theme.OrbiBackground
import com.kubrobe.orbi.ui.theme.LocalGlass

/**
 * Covers the whole app while it is locked. The prompt opens by itself; the button reopens it
 * after the user closes it.
 *
 * @param onNoScreenLock the phone no longer has any screen lock, so nothing can be checked. The
 *   screen explains this and the user explicitly turns Orbi's lock off (called on that tap).
 */
@Composable
fun LockScreen(lock: AppLock, onNoScreenLock: () -> Unit) {
    val g = LocalGlass.current
    val context = LocalContext.current
    val title = stringResource(R.string.lock_prompt_title)
    val subtitle = stringResource(R.string.lock_prompt_subtitle)
    var error by remember { mutableStateOf<String?>(null) }
    // The phone's screen lock was removed after Orbi's lock was turned on. Say so plainly and let
    // the user turn Orbi's lock off themselves, instead of failing silently or locking them out.
    var noScreenLock by remember { mutableStateOf(false) }

    val ask: () -> Unit = ask@{
        val activity = context.findFragmentActivity() ?: return@ask
        if (!Biometrics.isAvailable(context)) {
            noScreenLock = true
            return@ask
        }
        if (lock.authenticating) return@ask
        Biometrics.authenticate(activity, title, subtitle, lock) { result ->
            when (result) {
                Biometrics.Result.Success -> { error = null; lock.markUnlocked() }
                Biometrics.Result.Cancelled -> Unit
                is Biometrics.Result.Error -> error = result.message.toString()
            }
        }
    }
    LaunchedEffect(Unit) { ask() }

    OrbiBackground(
        Modifier
            .fillMaxSize()
            // Swallow every touch so nothing underneath can be pressed.
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
    ) {
        Column(
            Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            // A slow breathing pulse says "waiting for you"; off when animations are off.
            val reduced = LocalReducedMotion.current
            val breathe by rememberInfiniteTransition(label = "lockPulse").animateFloat(
                initialValue = 1f,
                targetValue = if (reduced) 1f else 1.06f,
                animationSpec = infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                label = "lockPulseScale",
            )
            IconBadge(Icons.Rounded.Fingerprint, g.accent, size = 88.dp, modifier = Modifier.graphicsLayer { scaleX = breathe; scaleY = breathe })
            Spacer(Modifier.height(24.dp))
            Text(stringResource(R.string.lock_title), style = MaterialTheme.typography.headlineSmall, color = g.textPrimary, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.lock_body), style = MaterialTheme.typography.bodyMedium, color = g.textSecondary, textAlign = TextAlign.Center)
            if (noScreenLock) {
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.lock_screen_lock_removed), style = MaterialTheme.typography.bodyMedium, color = g.textPrimary, textAlign = TextAlign.Center)
            }
            error?.let {
                Spacer(Modifier.height(12.dp))
                Text(it, style = MaterialTheme.typography.bodySmall, color = g.expense, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(28.dp))
            Button(
                onClick = if (noScreenLock) ({ onNoScreenLock(); lock.markUnlocked() }) else ask,
                colors = ButtonDefaults.buttonColors(containerColor = g.accent, contentColor = g.onAccent),
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            ) {
                Text(
                    stringResource(if (noScreenLock) R.string.lock_turn_off_continue else R.string.lock_unlock),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}
