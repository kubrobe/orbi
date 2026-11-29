package com.kubrobe.orbi.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.random.Random

private val GoldShades = listOf(
    Color(0xFFF5C451), Color(0xFFFBBF24), Color(0xFFF59E0B), Color(0xFFFDE68A), Color(0xFFFFFFFF), Color(0xFFD97706),
)

private class Piece(
    val x: Float,
    val delay: Float,
    val speed: Float,
    val sway: Float,
    val swayPhase: Float,
    val size: Float,
    val spin: Float,
    val color: Color,
    val round: Boolean,
)

/**
 * A shower of gold confetti that falls once whenever [trigger] changes to a non-null value, then goes
 * away. Decorative only: nothing is announced and nothing can be tapped. Does nothing when [reduced].
 */
@Composable
fun GoldConfetti(trigger: Any?, reduced: Boolean, modifier: Modifier = Modifier) {
    val progress = remember { Animatable(1f) }
    val pieces = remember(trigger) {
        val rnd = Random(trigger.hashCode())
        List(70) {
            Piece(
                x = rnd.nextFloat(),
                delay = rnd.nextFloat() * 0.35f,
                speed = 0.75f + rnd.nextFloat() * 0.5f,
                sway = 0.015f + rnd.nextFloat() * 0.03f,
                swayPhase = rnd.nextFloat() * 6.28f,
                size = 6f + rnd.nextFloat() * 6f,
                spin = (rnd.nextFloat() - 0.5f) * 720f,
                color = GoldShades[rnd.nextInt(GoldShades.size)],
                round = rnd.nextBoolean(),
            )
        }
    }
    LaunchedEffect(trigger) {
        if (trigger != null && !reduced) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(2600, easing = LinearEasing))
        }
    }
    Canvas(modifier.fillMaxSize()) {
        val p = progress.value
        if (p >= 1f || trigger == null) return@Canvas
        pieces.forEach { piece ->
            val t = ((p - piece.delay) / (1f - piece.delay)).coerceIn(0f, 1f)
            if (t <= 0f) return@forEach
            val y = -piece.size * 2 + (size.height + piece.size * 4) * t * piece.speed.coerceAtMost(1.2f)
            val x = size.width * (piece.x + piece.sway * kotlin.math.sin(piece.swayPhase + t * 9f))
            val s = piece.size * density / 2.75f
            val alpha = if (t > 0.8f) (1f - t) / 0.2f else 1f
            val color = piece.color.copy(alpha = alpha.coerceIn(0f, 1f))
            if (piece.round) {
                drawCircle(color, radius = s / 2, center = Offset(x, y))
            } else {
                rotate(piece.spin * t, pivot = Offset(x, y)) {
                    drawRect(color, topLeft = Offset(x - s / 2, y - s / 3), size = Size(s, s * 0.66f))
                }
            }
        }
    }
}
