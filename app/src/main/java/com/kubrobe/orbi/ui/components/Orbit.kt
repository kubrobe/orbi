package com.kubrobe.orbi.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.kubrobe.orbi.ui.theme.LocalGlass
import com.kubrobe.orbi.ui.theme.LocalReducedMotion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Pull-to-refresh indicator in the app's own style: a small coin-planet with a moon on an orbit ring.
 * While you pull, the moon follows your finger; while refreshing, it keeps circling.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrbitRefreshIndicator(state: PullToRefreshState, isRefreshing: Boolean, modifier: Modifier = Modifier) {
    val pull = state.distanceFraction
    if (!isRefreshing && pull <= 0f) return
    Orbit(pull = pull, refreshing = isRefreshing, modifier = modifier)
}

@Composable
private fun Orbit(pull: Float, refreshing: Boolean, modifier: Modifier) {
    val g = LocalGlass.current
    val reduced = LocalReducedMotion.current
    val transition = rememberInfiniteTransition(label = "orbit")
    val spin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart),
        label = "orbit-angle",
    )
    val degrees = if (refreshing && !reduced) spin else pull * 360f
    val scale = if (refreshing) 1f else pull.coerceIn(0f, 1f)
    val ring = g.glassBorderBottom
    val planet = g.accent
    Canvas(modifier.size(44.dp).graphicsLayer { scaleX = scale; scaleY = scale; alpha = scale }) {
        val radius = size.minDimension / 2 - 4.dp.toPx()
        drawCircle(ring, radius = radius, style = Stroke(1.5.dp.toPx()))
        drawCircle(planet, radius = 7.dp.toPx())
        val a = degrees * PI / 180.0
        val moon = Offset(center.x + (cos(a) * radius).toFloat(), center.y + (sin(a) * radius).toFloat())
        drawCircle(Color.White, radius = 3.5.dp.toPx(), center = moon)
        drawCircle(planet.copy(alpha = 0.6f), radius = 3.5.dp.toPx(), center = moon, style = Stroke(1.dp.toPx()))
    }
}
