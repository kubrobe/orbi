package com.kubrobe.orbi.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.kubrobe.orbi.ui.theme.LocalReducedMotion

/**
 * Entrance motion: content rises 24dp and fades in, staggered by [index] (40ms per step).
 * Runs once per composition; skipped entirely when animations are turned off.
 */
fun Modifier.enterAnimation(index: Int = 0): Modifier = composed {
    val reduced = LocalReducedMotion.current
    val progress = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!reduced) {
            progress.animateTo(
                1f,
                animationSpec = tween(durationMillis = 420, delayMillis = 40 * index.coerceAtMost(8), easing = FastOutSlowInEasing),
            )
        }
    }
    graphicsLayer {
        val p = progress.value
        alpha = p
        translationY = (1f - p) * 24.dp.toPx()
    }
}

/**
 * Smoothly counts a money value from its previous value to [target] (spring, ~0.6s),
 * using Double interpolation so large UZS sums stay exact at the end.
 */
@Composable
fun animatedLong(target: Long): Long {
    val reduced = LocalReducedMotion.current
    var from by remember { mutableLongStateOf(target) }
    var to by remember { mutableLongStateOf(target) }
    val progress = remember { Animatable(1f) }
    LaunchedEffect(target) {
        if (target == to) return@LaunchedEffect
        if (reduced) {
            from = target; to = target
            return@LaunchedEffect
        }
        val current = interpolate(from, to, progress.value)
        from = current
        to = target
        progress.snapTo(0f)
        progress.animateTo(1f, spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessVeryLow))
    }
    return if (progress.value >= 1f) to else interpolate(from, to, progress.value)
}

private fun interpolate(from: Long, to: Long, t: Float): Long =
    (from + (to - from).toDouble() * t.toDouble()).toLong()
