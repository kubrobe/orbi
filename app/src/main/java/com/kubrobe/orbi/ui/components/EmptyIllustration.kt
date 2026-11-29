package com.kubrobe.orbi.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.kubrobe.orbi.ui.theme.LocalGlass

/**
 * Static empty-state picture: a glowing icon tile inside two tilted orbit rings, with a small moon and a few stars.
 * Decorative only (the title and body next to it carry the meaning), drawn in the accent colour.
 */
@Composable
fun EmptyIllustration(icon: ImageVector, modifier: Modifier = Modifier) {
    val g = LocalGlass.current
    val accent = g.accent
    val ring = g.glassBorderTop
    Box(modifier.size(150.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(150.dp)) {
            val c = center
            val glow = Brush.radialGradient(listOf(accent.copy(alpha = 0.35f), Color.Transparent), center = c, radius = size.minDimension / 2f)
            drawCircle(glow, radius = size.minDimension / 2f, center = c)
            val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            rotate(-24f, c) {
                drawOval(ring, topLeft = Offset(c.x - 68.dp.toPx(), c.y - 24.dp.toPx()), size = androidx.compose.ui.geometry.Size(136.dp.toPx(), 48.dp.toPx()), style = stroke)
            }
            rotate(28f, c) {
                drawOval(accent.copy(alpha = 0.55f), topLeft = Offset(c.x - 60.dp.toPx(), c.y - 18.dp.toPx()), size = androidx.compose.ui.geometry.Size(120.dp.toPx(), 36.dp.toPx()), style = stroke)
                drawCircle(accent, radius = 5.dp.toPx(), center = Offset(c.x + 60.dp.toPx(), c.y))
            }
            val star = ring.copy(alpha = 0.9f)
            drawCircle(star, 2.dp.toPx(), Offset(c.x - 62.dp.toPx(), c.y - 50.dp.toPx()))
            drawCircle(star, 1.5.dp.toPx(), Offset(c.x + 54.dp.toPx(), c.y - 58.dp.toPx()))
            drawCircle(star, 2.dp.toPx(), Offset(c.x + 66.dp.toPx(), c.y + 44.dp.toPx()))
            drawCircle(star, 1.5.dp.toPx(), Offset(c.x - 50.dp.toPx(), c.y + 56.dp.toPx()))
        }
        IconBadge(icon, accent, size = 60.dp)
    }
}
