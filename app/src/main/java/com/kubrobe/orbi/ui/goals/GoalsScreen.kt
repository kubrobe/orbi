package com.kubrobe.orbi.ui.goals

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.Color
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.graphicsLayer
import com.kubrobe.orbi.ui.components.rememberHaptics
import com.kubrobe.orbi.ui.theme.LocalReducedMotion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kubrobe.orbi.R
import com.kubrobe.orbi.data.db.WalletShare
import com.kubrobe.orbi.data.db.WalletWithBalance
import com.kubrobe.orbi.data.goals.GoalRepository
import com.kubrobe.orbi.domain.CurrencyCode
import com.kubrobe.orbi.domain.Money
import com.kubrobe.orbi.ui.AppViewModelProvider
import com.kubrobe.orbi.ui.LocalSnackbarHost
import com.kubrobe.orbi.ui.components.AmountField
import com.kubrobe.orbi.ui.components.BackTopBar
import com.kubrobe.orbi.ui.components.EmptyState
import com.kubrobe.orbi.ui.components.GlassChip
import com.kubrobe.orbi.ui.components.OrbiDateDialog
import com.kubrobe.orbi.ui.components.dateLabel
import com.kubrobe.orbi.ui.components.enterAnimation
import com.kubrobe.orbi.ui.components.money
import com.kubrobe.orbi.ui.components.plainAmount
import com.kubrobe.orbi.ui.components.walletIcon
import com.kubrobe.orbi.ui.components.walletName
import com.kubrobe.orbi.ui.theme.GlassCard
import com.kubrobe.orbi.ui.theme.LocalGlass
import com.kubrobe.orbi.ui.theme.accentFor
import com.kubrobe.orbi.ui.theme.tabular
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.roundToInt

private enum class MoveKind { ADD, TAKE_OUT }

@Composable
fun GoalsScreen(
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    viewModel: GoalsViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val g = LocalGlass.current
    val snackbar = LocalSnackbarHost.current
    val scope = rememberCoroutineScope()
    var editingId by rememberSaveable { mutableStateOf(-1L) } // -1 closed, 0 new
    var movingGoalId by rememberSaveable { mutableStateOf(-1L) }
    var moveKind by rememberSaveable { mutableStateOf(MoveKind.ADD) }
    val msgSaved = stringResource(R.string.goal_saved)
    val msgMoved = stringResource(R.string.goal_moved)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "top") { BackTopBar(stringResource(R.string.goals_title), onBack) }
        item(key = "add") {
            Button(
                onClick = { editingId = 0L },
                colors = ButtonDefaults.buttonColors(containerColor = g.accent, contentColor = g.onAccent),
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).enterAnimation(0),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.goal_add), style = MaterialTheme.typography.labelLarge)
            }
        }
        if (state.loaded && state.goals.isEmpty()) {
            item(key = "empty") {
                EmptyState(
                    icon = Icons.Rounded.Savings,
                    title = stringResource(R.string.goals_empty_title),
                    body = stringResource(R.string.goals_empty_body),
                    modifier = Modifier.enterAnimation(1),
                )
            }
        }
        itemsIndexed(state.goals, key = { _, it -> it.goal.goal.id }) { index, item ->
            val linked = item.goal.goal.walletId?.let { id -> state.wallets.firstOrNull { it.wallet.id == id } }
            GoalCard(
                item = item,
                followedWallet = linked?.let { walletName(it.wallet) },
                onAdd = { movingGoalId = item.goal.goal.id; moveKind = MoveKind.ADD },
                onTakeOut = { movingGoalId = item.goal.goal.id; moveKind = MoveKind.TAKE_OUT },
                onEdit = { editingId = item.goal.goal.id },
                modifier = Modifier.animateItem().enterAnimation(index + 1),
            )
        }
    }

    if (editingId >= 0L) {
        val existing = state.goals.firstOrNull { it.goal.goal.id == editingId }
        GoalEditorDialog(
            existing = existing,
            wallets = state.wallets,
            onDismiss = { editingId = -1L },
            onSave = { name, target, currency, deadline, icon, color, walletId, showError ->
                viewModel.save(existing?.goal?.goal?.id, name, target, currency, deadline, icon, color, walletId) { ok ->
                    if (ok) {
                        editingId = -1L
                        scope.launch { snackbar.showSnackbar(msgSaved) }
                    } else showError()
                }
            },
            onDelete = existing?.let { e -> { viewModel.delete(e.goal.goal.id); editingId = -1L } },
        )
    }

    if (movingGoalId > 0L) {
        val item = state.goals.firstOrNull { it.goal.goal.id == movingGoalId }
        if (item != null) {
            MoveMoneyDialog(
                item = item,
                kind = moveKind,
                wallets = state.wallets,
                loadShares = viewModel::loadShares,
                onDismiss = { movingGoalId = -1L },
                onConfirm = { walletId, amount, showError ->
                    val done: (Boolean) -> Unit = { ok ->
                        if (ok) {
                            movingGoalId = -1L
                            scope.launch { snackbar.showSnackbar(msgMoved) }
                        } else showError()
                    }
                    if (moveKind == MoveKind.ADD) viewModel.addMoney(item.goal.goal.id, walletId, amount, done)
                    else viewModel.withdraw(item.goal.goal.id, walletId, amount, done)
                },
            )
        }
    }
}

/** "X left · about Y a month" / "Goal reached" line used on Home and here. */
@Composable
fun goalStatusLine(item: GoalItem): String {
    val p = item.progress
    val c = item.goal.goal.currency
    return when {
        p.reached -> stringResource(R.string.goal_reached)
        p.overdue -> stringResource(R.string.goal_overdue, money(p.remaining, c))
        p.perMonth != null -> stringResource(R.string.goal_left_per_month, money(p.remaining, c), money(p.perMonth, c))
        else -> stringResource(R.string.goal_left, money(p.remaining, c))
    }
}

@Composable
fun goalRingDescription(item: GoalItem): String =
    stringResource(R.string.cd_goal_ring, (item.progress.fraction * 100).roundToInt())

@Composable
private fun GoalCard(item: GoalItem, followedWallet: String?, onAdd: () -> Unit, onTakeOut: () -> Unit, onEdit: () -> Unit, modifier: Modifier = Modifier) {
    val g = LocalGlass.current
    val goal = item.goal.goal
    val tint = accentFor(goal.colorIndex)
    val haptics = rememberHaptics()
    val reduced = LocalReducedMotion.current
    val pop = remember { Animatable(1f) }
    var wasReached by remember { mutableStateOf(item.progress.reached) }
    var burst by remember { mutableStateOf(0) }
    LaunchedEffect(item.progress.reached) {
        if (item.progress.reached && !wasReached) {
            haptics.confirm()
            burst += 1
            if (!reduced) {
                pop.snapTo(0.82f)
                pop.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
            }
        }
        wasReached = item.progress.reached
    }
    GlassCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
                GoalRing(
                    fraction = item.progress.fraction,
                    color = tint,
                    track = g.glassBorderTop,
                    icon = if (item.progress.reached) Icons.Rounded.Check else goalIcon(goal.iconKey),
                    description = goalRingDescription(item),
                    size = 64.dp,
                    modifier = Modifier.graphicsLayer { scaleX = pop.value; scaleY = pop.value },
                )
                CalmGlow(burst, tint, Modifier.size(64.dp), reduced)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(goal.name, style = MaterialTheme.typography.titleSmall, color = g.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        stringResource(R.string.goal_saved_of, money(item.progress.saved, goal.currency), money(goal.targetMinor, goal.currency)),
                        style = MaterialTheme.typography.bodyMedium.tabular(),
                        color = g.textPrimary,
                    )
                    Text(goalStatusLine(item), style = MaterialTheme.typography.bodySmall, color = if (item.progress.overdue) g.expense else g.textSecondary)
                    if (followedWallet != null) {
                        Text(
                            stringResource(R.string.goal_follows_wallet, followedWallet),
                            style = MaterialTheme.typography.labelSmall,
                            color = g.textSecondary,
                        )
                    }
                    goal.deadlineEpochDay?.let {
                        Text(
                            stringResource(R.string.goal_by_date, dateLabel(LocalDate.ofEpochDay(it))),
                            style = MaterialTheme.typography.labelSmall,
                            color = g.textSecondary,
                        )
                    }
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.goal_edit_named, goal.name), tint = g.textSecondary)
                }
            }
            if (goal.walletId == null) {
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onTakeOut,
                    enabled = item.progress.saved > 0,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) { Text(stringResource(R.string.goal_take_out)) }
                Button(
                    onClick = onAdd,
                    colors = ButtonDefaults.buttonColors(containerColor = g.accent, contentColor = g.onAccent),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) { Text(stringResource(R.string.goal_add_money)) }
            }
            }
        }
    }
}

/** One soft ring that widens and fades when a goal is reached. Nothing at all with reduced motion. */
@Composable
private fun CalmGlow(trigger: Int, color: Color, modifier: Modifier, reduced: Boolean) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(trigger) {
        if (trigger == 0 || reduced) return@LaunchedEffect
        progress.snapTo(0f)
        progress.animateTo(1f, tween(durationMillis = 1400, easing = FastOutSlowInEasing))
    }
    val p = progress.value
    if (p > 0f && p < 1f) {
        Box(
            modifier
                .graphicsLayer {
                    scaleX = 1f + 0.35f * p
                    scaleY = 1f + 0.35f * p
                    alpha = (1f - p) * 0.55f
                }
                .border(3.dp, color, CircleShape)
        )
    }
}

@Composable
private fun MoveMoneyDialog(
    item: GoalItem,
    kind: MoveKind,
    wallets: List<WalletWithBalance>,
    loadShares: (Long, (List<WalletShare>) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (walletId: Long, amount: Long, showError: () -> Unit) -> Unit,
) {
    val g = LocalGlass.current
    val goal = item.goal.goal
    // Add: only wallets in the goal's currency. Take out: only wallets the money came from.
    var shares by remember { mutableStateOf<List<WalletShare>?>(null) }
    LaunchedEffect(goal.id, kind) { if (kind == MoveKind.TAKE_OUT) loadShares(goal.id) { shares = it } }
    val options: List<Pair<WalletWithBalance, Long>> = when (kind) {
        MoveKind.ADD -> wallets.filter { it.wallet.currency == goal.currency }.map { it to it.balanceMinor }
        MoveKind.TAKE_OUT -> shares.orEmpty().mapNotNull { s -> wallets.firstOrNull { it.wallet.id == s.walletId }?.let { it to s.amountMinor } }
    }
    var walletId by rememberSaveable { mutableStateOf(-1L) }
    val selected = options.firstOrNull { it.first.wallet.id == walletId } ?: options.firstOrNull()
    var text by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val errAmount = stringResource(R.string.error_amount)
    val errTooMuch = stringResource(if (kind == MoveKind.ADD) R.string.goal_error_not_enough else R.string.goal_error_more_than_saved)
    val errFailed = stringResource(R.string.goal_error_failed)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (kind == MoveKind.ADD) R.string.goal_add_to_named else R.string.goal_take_out_named, goal.name)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (options.isEmpty() && (kind == MoveKind.ADD || shares != null)) {
                    Text(
                        if (kind == MoveKind.ADD) stringResource(R.string.goal_no_wallet_in, goal.currency.name)
                        else stringResource(R.string.goal_nothing_saved),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else {
                    Text(
                        stringResource(if (kind == MoveKind.ADD) R.string.goal_from_wallet else R.string.goal_to_wallet),
                        style = MaterialTheme.typography.labelLarge,
                        color = g.textSecondary,
                    )
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        options.forEach { (w, _) ->
                            GlassChip(walletName(w.wallet), selected = w.wallet.id == selected?.first?.wallet?.id, onClick = { walletId = w.wallet.id; error = null }, icon = walletIcon(w.wallet.type))
                        }
                    }
                    selected?.let { (_, available) ->
                        Text(
                            stringResource(if (kind == MoveKind.ADD) R.string.goal_available else R.string.goal_saved_from_here, money(available, goal.currency)),
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = g.textSecondary,
                        )
                    }
                    AmountField(
                        value = text,
                        onValueChange = { text = it; error = null },
                        label = stringResource(R.string.recurring_amount),
                        currency = goal.currency,
                        error = error,
                        helper = if (kind == MoveKind.ADD) stringResource(R.string.goal_move_help) else null,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = selected != null,
                onClick = {
                    val sel = selected ?: return@TextButton
                    val minor = Money.parseInput(text, goal.currency)
                    error = when {
                        minor == null || minor <= 0L -> errAmount
                        minor > sel.second -> errTooMuch
                        else -> null
                    }
                    if (error == null && minor != null) onConfirm(sel.first.wallet.id, minor) { error = errFailed }
                },
            ) { Text(stringResource(if (kind == MoveKind.ADD) R.string.goal_add_money else R.string.goal_take_out)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun GoalEditorDialog(
    existing: GoalItem?,
    wallets: List<WalletWithBalance>,
    onDismiss: () -> Unit,
    onSave: (String, Long, CurrencyCode, LocalDate?, String, Int, Long?, showError: () -> Unit) -> Unit,
    onDelete: (() -> Unit)?,
) {
    val g = LocalGlass.current
    val goal = existing?.goal?.goal
    val today = remember { LocalDate.now() }
    var name by rememberSaveable { mutableStateOf(goal?.name ?: "") }
    var currency by rememberSaveable { mutableStateOf(goal?.currency ?: CurrencyCode.UZS) }
    var targetText by rememberSaveable { mutableStateOf(goal?.let { plainAmount(it.targetMinor, it.currency) } ?: "") }
    var deadlineDay by rememberSaveable { mutableStateOf(goal?.deadlineEpochDay ?: -1L) }
    var iconKey by rememberSaveable { mutableStateOf(goal?.iconKey ?: GoalRepository.ICON_KEYS.first()) }
    var colorIndex by rememberSaveable { mutableStateOf(goal?.colorIndex ?: 3) }
    var walletId by rememberSaveable { mutableStateOf(goal?.walletId ?: -1L) }
    var picking by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var nameError by remember { mutableStateOf(false) }
    var amountError by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf(false) }
    // Saved money is in the goal's currency, so it can't change once money is in it.
    val currencyLocked = (existing?.goal?.savedMinor ?: 0L) != 0L
    // A goal that already holds hand-made deposits can't switch to following a wallet (they'd vanish from the ring).
    val linkLocked = existing != null && goal?.walletId == null && existing.goal.savedMinor != 0L
    val linkable = wallets.filter { it.wallet.currency == currency }
    val deadline = deadlineDay.takeIf { it >= 0 }?.let(LocalDate::ofEpochDay)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (existing == null) R.string.goal_new else R.string.goal_edit)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(GoalRepository.MAX_NAME_LENGTH); nameError = false },
                    label = { Text(stringResource(R.string.goal_name)) },
                    placeholder = { Text(stringResource(R.string.goal_name_hint)) },
                    singleLine = true,
                    isError = nameError,
                    supportingText = if (nameError) {
                        { Text(stringResource(R.string.goal_error_name)) }
                    } else null,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(stringResource(R.string.wallet_currency), style = MaterialTheme.typography.labelLarge, color = g.textSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CurrencyCode.entries.forEach { c ->
                        GlassChip(c.name, selected = c == currency, onClick = {
                            if (!currencyLocked) {
                                currency = c
                                if (wallets.firstOrNull { it.wallet.id == walletId }?.wallet?.currency != c) walletId = -1L
                            }
                        })
                    }
                }
                if (currencyLocked) Text(stringResource(R.string.goal_currency_locked), style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
                AmountField(
                    value = targetText,
                    onValueChange = { targetText = it; amountError = false },
                    label = stringResource(R.string.goal_target),
                    currency = currency,
                    error = if (amountError) stringResource(R.string.error_amount) else null,
                )
                Text(stringResource(R.string.goal_wallet_link), style = MaterialTheme.typography.labelLarge, color = g.textSecondary)
                if (linkLocked) {
                    Text(stringResource(R.string.goal_wallet_link_locked), style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
                } else {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassChip(stringResource(R.string.goal_wallet_none), selected = walletId < 0, onClick = { walletId = -1L })
                        linkable.forEach { w ->
                            GlassChip(walletName(w.wallet), selected = w.wallet.id == walletId, onClick = { walletId = w.wallet.id }, icon = walletIcon(w.wallet.type))
                        }
                    }
                    if (walletId >= 0) Text(stringResource(R.string.goal_wallet_help), style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
                }
                OutlinedButton(onClick = { picking = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.goal_deadline), style = MaterialTheme.typography.labelMedium)
                        Text(deadline?.let { dateLabel(it) } ?: stringResource(R.string.goal_deadline_none), style = MaterialTheme.typography.bodyLarge)
                    }
                }
                if (deadline != null) {
                    TextButton(onClick = { deadlineDay = -1L }) { Text(stringResource(R.string.goal_deadline_clear), color = g.accent) }
                }
                Text(stringResource(R.string.goal_icon), style = MaterialTheme.typography.labelLarge, color = g.textSecondary)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GoalRepository.ICON_KEYS.forEach { key ->
                        ChoiceCircle(selected = key == iconKey, label = goalIconLabel(key), onClick = { iconKey = key }) {
                            Icon(goalIcon(key), contentDescription = null, tint = accentFor(colorIndex))
                        }
                    }
                }
                Text(stringResource(R.string.goal_color), style = MaterialTheme.typography.labelLarge, color = g.textSecondary)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (0 until GoalRepository.COLOR_COUNT).forEach { i ->
                        ChoiceCircle(selected = i == colorIndex, label = stringResource(R.string.cd_goal_color, i + 1), onClick = { colorIndex = i }) {
                            Box(Modifier.size(22.dp).clip(CircleShape).background(accentFor(i)))
                        }
                    }
                }
                if (saveError) Text(stringResource(R.string.goal_error_save), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                if (onDelete != null) {
                    TextButton(onClick = { confirmDelete = true }) {
                        Text(stringResource(R.string.goal_delete), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val minor = Money.parseInput(targetText, currency)
                nameError = name.isBlank()
                amountError = minor == null || minor <= 0L
                saveError = false
                if (!nameError && !amountError && minor != null) {
                    onSave(name, minor, currency, deadline, iconKey, colorIndex, walletId.takeIf { it >= 0 && !linkLocked }) { saveError = true }
                }
            }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )

    if (picking) {
        OrbiDateDialog(
            initial = deadline ?: today.plusMonths(6),
            min = today,
            max = null,
            onDismiss = { picking = false },
            onPicked = { deadlineDay = it.toEpochDay(); picking = false },
        )
    }

    if (confirmDelete && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.goal_delete)) },
            text = { Text(stringResource(R.string.goal_delete_body)) },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete() }) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

/** 48dp round choice (icon or colour) with a ring when selected; [label] is for TalkBack. */
@Composable
private fun ChoiceCircle(selected: Boolean, label: String, onClick: () -> Unit, content: @Composable () -> Unit) {
    val g = LocalGlass.current
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(g.glassFillTop)
            .border(if (selected) 2.dp else 1.dp, if (selected) g.accent else g.glassBorderTop, CircleShape)
            .semantics {
                contentDescription = label
                this.selected = selected
            }
            .clickable(role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun goalIconLabel(key: String): String = stringResource(
    when (key) {
        "laptop" -> R.string.goal_icon_laptop
        "flight" -> R.string.goal_icon_flight
        "school" -> R.string.goal_icon_school
        "home" -> R.string.goal_icon_home
        "gift" -> R.string.goal_icon_gift
        "phone" -> R.string.goal_icon_phone
        "car" -> R.string.goal_icon_car
        else -> R.string.goal_icon_savings
    }
)
