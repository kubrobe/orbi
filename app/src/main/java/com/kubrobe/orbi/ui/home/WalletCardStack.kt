package com.kubrobe.orbi.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kubrobe.orbi.R
import com.kubrobe.orbi.data.db.WalletWithBalance
import com.kubrobe.orbi.ui.components.money
import com.kubrobe.orbi.ui.components.rememberHaptics
import com.kubrobe.orbi.ui.components.walletIcon
import com.kubrobe.orbi.ui.components.GlassChip
import com.kubrobe.orbi.ui.components.walletName
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import com.kubrobe.orbi.ui.components.walletTypeLabel
import com.kubrobe.orbi.ui.theme.LocalGlass
import com.kubrobe.orbi.ui.theme.LocalReducedMotion
import com.kubrobe.orbi.ui.theme.display
import kotlinx.coroutines.launch
import kotlin.math.abs

private val CardHeight = 188.dp
private val Peek = 14.dp
private const val MAX_VISIBLE = 3

/**
 * Wallets as a stack of bank-style cards. Tap or swipe the top card sideways and it flies off, the
 * next one rises to the front. Tapping is the alternative to swiping, and TalkBack gets a "next wallet" action.
 */
@Composable
fun WalletCardStack(wallets: List<WalletWithBalance>, onAddMoney: (Long) -> Unit, modifier: Modifier = Modifier) {
    val g = LocalGlass.current
    val reduced = LocalReducedMotion.current
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val n = wallets.size
    var activeRaw by rememberSaveable { mutableIntStateOf(0) }
    val active = if (n == 0) 0 else activeRaw.coerceIn(0, n - 1)
    val drag = remember { Animatable(0f) }
    val flyDistance = with(LocalDensity.current) { 420.dp.toPx() }

    fun advance(direction: Float) {
        if (n < 2) return
        haptics.tick()
        scope.launch {
            if (!reduced) drag.animateTo(direction * flyDistance, tween(170))
            activeRaw = (active + 1) % n
            drag.snapTo(0f)
        }
    }

    val position = stringResource(R.string.wallet_stack_position, active + 1, n)
    val nextLabel = stringResource(R.string.wallet_stack_next)
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(CardHeight + Peek * (MAX_VISIBLE - 1))
                .semantics {
                    contentDescription = position
                    customActions = listOf(CustomAccessibilityAction(nextLabel) { advance(-1f); true })
                }
                .pointerInput(n) {
                    if (n < 2) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            scope.launch {
                                if (abs(drag.value) > size.width * 0.25f) advance(if (drag.value < 0) -1f else 1f)
                                else drag.animateTo(0f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium))
                            }
                        },
                        onDragCancel = { scope.launch { drag.animateTo(0f, spring()) } },
                        onHorizontalDrag = { change, amount ->
                            change.consume()
                            scope.launch { drag.snapTo(drag.value + amount) }
                        },
                    )
                },
        ) {
            // Back to front, so the top card is drawn last.
            for (pos in minOf(n, MAX_VISIBLE) - 1 downTo 0) {
                val item = wallets[(active + pos) % n]
                key(item.wallet.id) {
                    StackCard(
                        item = item,
                        pos = pos,
                        dragProvider = { if (pos == 0) drag.value else 0f },
                        flyDistance = flyDistance,
                        onTap = { advance(-1f) },
                        tappable = n > 1,
                    )
                }
            }
        }
        if (n > 0) {
            Spacer(Modifier.height(10.dp))
            val activeWallet = wallets[active]
            GlassChip(
                label = stringResource(R.string.wallet_add_money, walletName(activeWallet.wallet)),
                selected = false,
                onClick = { haptics.tap(); onAddMoney(activeWallet.wallet.id) },
                icon = Icons.Rounded.Add,
            )
        }
        if (n > 1) {
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                repeat(n) { i ->
                    val width by animateDpAsState(
                        targetValue = if (i == active) 22.dp else 6.dp,
                        animationSpec = if (reduced) snap() else spring(dampingRatio = 0.6f, stiffness = 500f),
                        label = "dot",
                    )
                    Box(
                        Modifier
                            .height(6.dp)
                            .width(width)
                            .clip(CircleShape)
                            .background(if (i == active) g.accent else g.textSecondary.copy(alpha = 0.4f)),
                    )
                }
            }
        }
    }
}

@Composable
private fun StackCard(
    item: WalletWithBalance,
    pos: Int,
    dragProvider: () -> Float,
    flyDistance: Float,
    onTap: () -> Unit,
    tappable: Boolean,
) {
    val g = LocalGlass.current
    val reduced = LocalReducedMotion.current
    val stops = g.cardGradients[item.wallet.colorIndex.mod(g.cardGradients.size)]
    val shape = RoundedCornerShape(26.dp)
    val peekPx = with(LocalDensity.current) { Peek.toPx() }
    val motion = if (reduced) snap<Float>() else spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow)
    val scale by animateFloatAsState(1f - 0.05f * pos, motion, label = "cardScale")
    val shift by animateFloatAsState(peekPx * pos, motion, label = "cardShift")
    val fade by animateFloatAsState(if (pos >= 2) 0.7f else 1f, motion, label = "cardFade")
    val label = walletName(item.wallet)
    Box(
        Modifier
            .fillMaxWidth()
            .height(CardHeight)
            .graphicsLayer {
                val d = dragProvider()
                transformOrigin = TransformOrigin(0.5f, 1f)
                translationX = d
                translationY = shift
                scaleX = scale
                scaleY = scale
                rotationZ = (d / flyDistance) * 12f
                alpha = fade * (1f - 0.7f * (abs(d) / flyDistance).coerceIn(0f, 1f))
            }
            .shadow(16.dp, shape, ambientColor = stops[0], spotColor = stops[0])
            .clip(shape)
            .background(Brush.linearGradient(stops))
            .drawBehind {
                // Soft light in the top-right corner: makes the card feel like glass.
                drawRect(
                    Brush.radialGradient(
                        listOf(Color.White.copy(alpha = 0.22f), Color.Transparent),
                        center = Offset(size.width * 0.9f, 0f),
                        radius = size.width * 0.75f,
                    )
                )
            }
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.35f), Color.White.copy(alpha = 0.06f))), shape)
            .then(if (pos == 0 && tappable) Modifier.clickable(role = Role.Button, onClickLabel = stringResource(R.string.wallet_stack_next), onClick = onTap) else Modifier),
    ) {
        if (pos == 0) {
            Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(walletIcon(item.wallet.type), contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        label,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        item.wallet.currency.name,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        modifier = Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.22f)).padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
                Column {
                    Text(stringResource(R.string.wallet_card_balance), style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.9f))
                    Text(
                        money(item.balanceMinor, item.wallet.currency),
                        style = MaterialTheme.typography.headlineLarge.display(),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    stringResource(walletTypeLabel(item.wallet.type)),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.9f),
                )
            }
        } else {
            // Cards waiting behind are dimmed so the front card reads clearly.
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.16f * pos)))
        }
    }
}
