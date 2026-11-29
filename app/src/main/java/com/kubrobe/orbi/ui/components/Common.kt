package com.kubrobe.orbi.ui.components

import androidx.compose.material.icons.rounded.Image
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.shadow
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import com.kubrobe.orbi.ui.theme.LocalReducedMotion
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kubrobe.orbi.R
import com.kubrobe.orbi.data.db.CategoryEntity
import com.kubrobe.orbi.data.db.TxSource
import com.kubrobe.orbi.data.db.TransactionEntity
import com.kubrobe.orbi.data.db.TxType
import com.kubrobe.orbi.data.db.WalletEntity
import com.kubrobe.orbi.ui.theme.GlassCard
import com.kubrobe.orbi.ui.theme.GlassShapeSmall
import com.kubrobe.orbi.ui.theme.LocalGlass
import com.kubrobe.orbi.ui.theme.accentFor
import com.kubrobe.orbi.ui.theme.tabular

/**
 * Colored tile with a white icon: a rounded square in a deep shade of [tint] with a soft glow of the same color.
 * The shade is darkened so the white icon keeps at least 3:1 contrast. Decorative: the row next to it carries the text.
 */
@Composable
fun IconBadge(icon: ImageVector, tint: Color, size: Dp = 44.dp, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(size * 0.32f)
    Box(
        modifier
            .size(size)
            .shadow(6.dp, shape, ambientColor = tint, spotColor = tint)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(lerp(tint, Color.Black, 0.22f), lerp(tint, Color.Black, 0.42f))))
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.40f), Color.White.copy(alpha = 0.05f))), shape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.5f))
    }
}

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            color = LocalGlass.current.textPrimary,
            modifier = Modifier.weight(1f),
        )
        action?.invoke()
    }
}

/** One transaction line: badge, category/wallet, amount (red for expense, green for top-up). */
@Composable
fun TransactionRow(
    tx: TransactionEntity,
    category: CategoryEntity?,
    wallet: WalletEntity?,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    val g = LocalGlass.current
    val isExpense = tx.type == TxType.EXPENSE
    val title = when {
        !isExpense -> stringResource(tx.topUpSource?.let { topUpSourceRes(it) } ?: R.string.topup_label)
        category != null -> categoryName(category)
        else -> stringResource(R.string.cat_other)
    }
    val subtitle = buildString {
        if (wallet != null) append(walletName(wallet))
        val note = tx.note
        if (!note.isNullOrBlank()) {
            if (isNotEmpty()) append(" · ")
            append(note)
        }
    }
    val icon = if (isExpense) categoryIcon(category?.iconKey ?: "other") else Icons.Rounded.ArrowDownward
    val tint = if (isExpense) accentFor(category?.colorIndex ?: 10) else g.income

    GlassCard(
        modifier = modifier.fillMaxWidth(),
        shape = GlassShapeSmall,
        onClick = if (onClick != null) onClick else if (onLongClick != null) ({}) else null,
        onLongClick = onLongClick,
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 12.dp).heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconBadge(icon, tint)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall,
                    color = g.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotEmpty()) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = g.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    money(if (isExpense) -tx.amountMinor else tx.amountMinor, tx.currency, signed = true),
                    style = MaterialTheme.typography.titleSmall.tabular(),
                    color = if (isExpense) g.textPrimary else g.income,
                    maxLines = 1,
                )
                val tag = when (tx.source) {
                    TxSource.NOTIFICATION -> stringResource(R.string.tag_auto)
                    TxSource.IMPORT -> stringResource(R.string.tag_imported)
                    else -> null
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (tx.receiptPath != null) {
                        Icon(
                            Icons.Rounded.Image,
                            contentDescription = stringResource(R.string.receipt_photo),
                            tint = g.textSecondary,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(
                        if (tag != null) "$tag · ${timeLabel(tx.occurredAt)}" else timeLabel(tx.occurredAt),
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = g.textSecondary,
                    )
                }
            }
        }
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, body: String, modifier: Modifier = Modifier) {
    val g = LocalGlass.current
    GlassCard(modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            EmptyIllustration(icon)
            Spacer(Modifier.height(8.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, color = g.textPrimary)
            Spacer(Modifier.height(6.dp))
            Text(
                body,
                style = MaterialTheme.typography.bodyMedium,
                color = g.textSecondary,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

/** Selectable glass pill (wallet picker, type toggle, theme picker). 48dp tall touch target. */
@Composable
fun GlassChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    val g = LocalGlass.current
    val bg by animateColorAsState(if (selected) g.accent else Color.Transparent, label = "chipBg")
    val fg by animateColorAsState(if (selected) g.onAccent else g.textPrimary, label = "chipFg")
    val shape = RoundedCornerShape(50)
    val isSelected = selected
    val haptics = rememberHaptics()
    // A small springy pop when the chip becomes selected (not on first draw, and not with reduced motion).
    val reduced = LocalReducedMotion.current
    val pop = remember { Animatable(1f) }
    var seenSelected by remember { mutableStateOf(isSelected) }
    LaunchedEffect(isSelected) {
        if (isSelected && !seenSelected && !reduced) {
            pop.snapTo(0.9f)
            pop.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 500f))
        }
        seenSelected = isSelected
    }
    Row(
        modifier
            .graphicsLayer { scaleX = pop.value; scaleY = pop.value }
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(if (isSelected) bg else g.glassFillTop)
            .border(1.dp, if (isSelected) bg else g.glassBorderTop, shape)
            .semantics { this.selected = isSelected }
            .clickable(role = Role.Tab, onClick = { if (!isSelected) haptics.tick(); onClick() })
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(label, style = MaterialTheme.typography.labelLarge, color = fg, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun ScreenTitle(title: String, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
    Row(
        modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.headlineMedium,
            color = LocalGlass.current.textPrimary,
            modifier = Modifier.weight(1f),
        )
        trailing?.invoke()
    }
}

/** Title bar for screens opened on top of the main tabs (back arrow + title). */
@Composable
fun BackTopBar(title: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val g = LocalGlass.current
    Row(modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back), tint = g.textPrimary)
        }
        Text(title, style = MaterialTheme.typography.titleLarge, color = g.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
