package com.kubrobe.orbi.ui.goals

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Laptop
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kubrobe.orbi.ui.theme.LocalReducedMotion

fun goalIcon(key: String): ImageVector = when (key) {
    "laptop" -> Icons.Rounded.Laptop
    "flight" -> Icons.Rounded.Flight
    "school" -> Icons.Rounded.School
    "home" -> Icons.Rounded.Home
    "gift" -> Icons.Rounded.CardGiftcard
    "phone" -> Icons.Rounded.PhoneAndroid
    "car" -> Icons.Rounded.DirectionsCar
    else -> Icons.Rounded.Savings
}

/**
 * Progress ring with the goal's icon in the middle. [description] is read by TalkBack
 * (e.g. "40% saved"), so the ring never carries meaning by color alone.
 */
@Composable
fun GoalRing(
    fraction: Float,
    color: Color,
    track: Color,
    icon: ImageVector,
    description: String,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    stroke: Dp = 6.dp,
) {
    val reduced = LocalReducedMotion.current
    val progress by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = if (reduced) spring(stiffness = 10_000f) else spring(dampingRatio = 0.85f, stiffness = 60f),
        label = "goalRing",
    )
    Box(modifier.size(size).semantics { contentDescription = description }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val w = stroke.toPx()
            val inset = w / 2
            val arcSize = Size(this.size.width - w, this.size.height - w)
            drawArc(track, startAngle = 0f, sweepAngle = 360f, useCenter = false, topLeft = Offset(inset, inset), size = arcSize, style = Stroke(w))
            if (progress > 0f) {
                drawArc(color, startAngle = -90f, sweepAngle = 360f * progress, useCenter = false, topLeft = Offset(inset, inset), size = arcSize, style = Stroke(w, cap = StrokeCap.Round))
            }
        }
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(size * 0.4f))
    }
}
