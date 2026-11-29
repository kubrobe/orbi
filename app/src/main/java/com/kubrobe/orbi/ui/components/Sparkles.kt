package com.kubrobe.orbi.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.max

private val SparkleGold = Color(0xFFFDE68A)

/** Where each sparkle sits (fractions of the box), how big it gets (fraction of the box) and when it twinkles. */
private val Spots = listOf(
    Triple(Offset(0.15f, 0.2f), 0.22f, 0.0f),
    Triple(Offset(0.85f, 0.3f), 0.16f, 0.33f),
    Triple(Offset(0.7f, 0.85f), 0.2f, 0.66f),
)

/**
 * A few small gold four-point stars that twinkle in turn. Decorative only (nothing is announced).
 * Draws nothing when [reduced] is true.
 */
@Composable
fun GoldSparkles(reduced: Boolean, modifier: Modifier = Modifier) {
    if (reduced) return
    val transition = rememberInfiniteTransition(label = "sparkles")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
        label = "sparklePhase",
    )
    Canvas(modifier) {
        Spots.forEach { (pos, size, offset) ->
            // Each star grows and fades over a third of the cycle, then rests.
            val t = ((phase - offset + 1f) % 1f) * 3f
            if (t < 1f) {
                val pulse = if (t < 0.5f) t * 2f else (1f - t) * 2f
                drawStar(Offset(this.size.width * pos.x, this.size.height * pos.y), max(this.size.width, this.size.height) * size * pulse, pulse)
            }
        }
    }
}

private fun DrawScope.drawStar(center: Offset, radius: Float, alpha: Float) {
    if (radius <= 0f) return
    val inner = radius * 0.28f
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + inner, center.y - inner)
        lineTo(center.x + radius, center.y)
        lineTo(center.x + inner, center.y + inner)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - inner, center.y + inner)
        lineTo(center.x - radius, center.y)
        lineTo(center.x - inner, center.y - inner)
        close()
    }
    drawPath(path, SparkleGold.copy(alpha = alpha.coerceIn(0f, 1f)))
}
