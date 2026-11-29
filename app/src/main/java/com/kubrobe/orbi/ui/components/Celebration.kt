package com.kubrobe.orbi.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * A short ring of sparks that flies outward and fades. Plays once each time [burst] changes to a higher
 * number (0 = never). Decorative, skipped when animations are off. Draw it over the thing being celebrated.
 */
@Composable
fun SparkBurst(burst: Int, color: Color, modifier: Modifier = Modifier, reduced: Boolean) {
    val progress = remember { Animatable(1f) }
    LaunchedEffect(burst) {
        if (burst > 0 && !reduced) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(650, easing = FastOutSlowInEasing))
        }
    }
    Canvas(modifier.fillMaxSize()) {
        val p = progress.value
        if (p >= 1f) return@Canvas
        val sparks = 12
        val inner = size.minDimension * 0.42f
        val reach = size.minDimension * 0.30f
        for (i in 0 until sparks) {
            val angle = 2.0 * PI * i / sparks
            val r = inner + reach * p
            val c = Offset(center.x + (cos(angle) * r).toFloat(), center.y + (sin(angle) * r).toFloat())
            val tint = if (i % 2 == 0) color else Color.White
            drawCircle(tint.copy(alpha = (1f - p) * 0.9f), radius = (if (i % 2 == 0) 3.dp else 2.dp).toPx() * (1f - 0.5f * p), center = c)
        }
    }
}
