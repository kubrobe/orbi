package com.kubrobe.orbi.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

val GlassShapeLarge = RoundedCornerShape(28.dp)
val GlassShape = RoundedCornerShape(22.dp)
val GlassShapeSmall = RoundedCornerShape(16.dp)

/**
 * The living background behind every screen: soft light blobs that drift slowly (light mode only;
 * dark mode is pure black with no glow).
 * Static when the user has animations turned off.
 */
@Composable
fun OrbiBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val glass = LocalGlass.current
    val reduced = LocalReducedMotion.current
    val hasGlow = glass.blobA.alpha > 0f
    val phase = if (reduced || !hasGlow) {
        0f
    } else {
        val transition = rememberInfiniteTransition(label = "bg")
        val p by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2 * Math.PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(durationMillis = 28_000, easing = LinearEasing), RepeatMode.Restart),
            label = "bgPhase",
        )
        p
    }
    Box(modifier.fillMaxSize().background(glass.background)) {
        if (hasGlow) Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            fun blob(cx: Float, cy: Float, r: Float, color: androidx.compose.ui.graphics.Color) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(color, color.copy(alpha = 0f)),
                        center = Offset(cx, cy),
                        radius = r,
                    ),
                    radius = r,
                    center = Offset(cx, cy),
                )
            }
            blob(w * (0.15f + 0.08f * cos(phase)), h * (0.12f + 0.05f * sin(phase)), w * 0.95f, glass.blobA)
            blob(w * (0.95f + 0.06f * sin(phase * 2)), h * (0.42f + 0.06f * cos(phase)), w * 0.80f, glass.blobB)
            blob(w * (0.30f + 0.10f * sin(phase)), h * (0.92f + 0.04f * cos(phase * 2)), w * 0.90f, glass.blobC)
        }
        content()
    }
}

/** Frosted-glass surface: translucent gradient fill + light top edge. */
@Composable
private fun Modifier.glassInternalComposable(shape: Shape, strong: Boolean): Modifier {
    val g = LocalGlass.current
    return this
        .clip(shape)
        .background(
            if (strong) Brush.verticalGradient(listOf(g.glassStrongFill, g.glassStrongFill))
            else Brush.verticalGradient(listOf(g.glassFillTop, g.glassFillBottom))
        )
        .border(1.dp, Brush.verticalGradient(listOf(g.cardBorderTop, g.cardBorderBottom)), shape)
}

/** A Box with the glass look. Clickable when [onClick] is set, with a subtle press scale. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = GlassShape,
    strong: Boolean = false,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val reduced = LocalReducedMotion.current
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reduced) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 600f),
        label = "pressScale",
    )
    val clickModifier = when {
        onClick != null && onLongClick != null -> Modifier.combinedClickable(
            interactionSource = interaction,
            indication = ripple(),
            role = Role.Button,
            onClickLabel = onClickLabel,
            onLongClick = onLongClick,
            onClick = onClick,
        )
        onClick != null -> Modifier.clickable(
            interactionSource = interaction,
            indication = ripple(),
            role = Role.Button,
            onClickLabel = onClickLabel,
            onClick = onClick,
        )
        else -> Modifier
    }
    Box(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .glassInternalComposable(shape, strong)
            .then(clickModifier),
        content = content,
    )
}

/** Glass background for non-card elements (bars, chips) without the click handling. */
@Composable
fun Modifier.glassSurface(shape: Shape = GlassShape, strong: Boolean = false): Modifier =
    glassInternalComposable(shape, strong)
