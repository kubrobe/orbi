package com.kubrobe.orbi.ui.home

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.rounded.DonutLarge
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.CurrencyExchange
import com.kubrobe.orbi.ui.components.GlassChip
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Check
import com.kubrobe.orbi.ui.goals.GoalItem
import com.kubrobe.orbi.ui.goals.GoalRing
import com.kubrobe.orbi.ui.goals.goalIcon
import com.kubrobe.orbi.ui.goals.goalRingDescription
import com.kubrobe.orbi.ui.goals.goalStatusLine
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.kubrobe.orbi.capture.CaptureAccess
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kubrobe.orbi.R
import com.kubrobe.orbi.data.db.TxType
import com.kubrobe.orbi.data.db.WalletWithBalance
import com.kubrobe.orbi.domain.CurrencyCode
import com.kubrobe.orbi.ui.AppViewModelProvider
import com.kubrobe.orbi.ui.components.EmptyState
import com.kubrobe.orbi.ui.components.IconBadge
import com.kubrobe.orbi.ui.components.SectionHeader
import com.kubrobe.orbi.ui.components.TransactionRow
import com.kubrobe.orbi.ui.components.animatedLong
import com.kubrobe.orbi.ui.components.enterAnimation
import com.kubrobe.orbi.ui.components.money
import com.kubrobe.orbi.ui.components.walletIcon
import com.kubrobe.orbi.ui.components.walletName
import com.kubrobe.orbi.ui.theme.GlassCard
import com.kubrobe.orbi.ui.theme.GlassShapeLarge
import com.kubrobe.orbi.ui.theme.LocalGlass
import com.kubrobe.orbi.ui.theme.accentFor
import com.kubrobe.orbi.ui.theme.display
import com.kubrobe.orbi.ui.theme.tabular
import java.time.LocalTime

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    contentPadding: PaddingValues,
    onAdd: (TxType) -> Unit,
    onAddMoney: (Long) -> Unit,
    onOpenWallets: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenReview: () -> Unit,
    onOpenCapture: () -> Unit,
    onOpenRecurring: () -> Unit,
    onOpenGoals: () -> Unit,
    onOpenBudgets: () -> Unit,
    onOpenDebts: () -> Unit,
    onOpenRates: () -> Unit,
    onOpenChat: () -> Unit,
    viewModel: HomeViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val pending by viewModel.pendingCount.collectAsStateWithLifecycle()
    val due by viewModel.dueCount.collectAsStateWithLifecycle()
    val goals by viewModel.goals.collectAsStateWithLifecycle()
    val insights by viewModel.insights.collectAsStateWithLifecycle()
    val introDismissed by viewModel.captureIntroDismissed.collectAsStateWithLifecycle()
    val refreshing by viewModel.refreshing.collectAsStateWithLifecycle()
    val monthWin by viewModel.monthWin.collectAsStateWithLifecycle()
    val streak by viewModel.streak.collectAsStateWithLifecycle()
    val pullState = androidx.compose.material3.pulltorefresh.rememberPullToRefreshState()
    val g = LocalGlass.current
    val context = LocalContext.current
    var hasAccess by remember { mutableStateOf(CaptureAccess.hasNotificationAccess(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { hasAccess = CaptureAccess.hasNotificationAccess(context) }
    LaunchedEffect(Unit) { viewModel.refreshRates() }

    // insightText reads string resources, so it must be resolved here and not inside the lazy list scope.
    val insightLine = insights?.let { insightText(it, state.categoriesById) }

    Box(Modifier.fillMaxSize()) {
    androidx.compose.material3.pulltorefresh.PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = viewModel::refresh,
        state = pullState,
        modifier = Modifier.fillMaxSize(),
        indicator = {
            com.kubrobe.orbi.ui.components.OrbitRefreshIndicator(
                state = pullState,
                isRefreshing = refreshing,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = contentPadding.calculateTopPadding()),
            )
        },
    ) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "header") { Greeting(onOpenSettings, Modifier.enterAnimation(0)) }
        item(key = "hero") {
            BalanceHero(state, savedInGoals = goals.savedMain, modifier = Modifier.enterAnimation(1))
        }
        item(key = "budget") {
            val budget = state.budget
            if (budget != null) {
                SafeToSpendCard(budget, state.mainCurrency, onClick = onOpenSettings, modifier = Modifier.enterAnimation(2))
            } else if (state.loaded) {
                SetBudgetCard(onSetBudget = onOpenSettings, modifier = Modifier.enterAnimation(2))
            }
        }
        item(key = "askAi") {
            InboxCard(
                icon = Icons.Rounded.AutoAwesome,
                title = stringResource(R.string.chat_title),
                body = stringResource(R.string.home_ask_ai_body),
                onClick = onOpenChat,
                modifier = Modifier.enterAnimation(2),
            )
        }
        monthWin?.let { day ->
            item(key = "monthWin") {
                InboxCard(
                    icon = Icons.Rounded.EmojiEvents,
                    title = stringResource(R.string.month_win_title),
                    body = stringResource(R.string.month_win_body),
                    onClick = { viewModel.dismissMonthWin(day) },
                    modifier = Modifier.animateItem(),
                )
            }
        }
        if (streak.current >= 2) {
            item(key = "streak") { StreakCard(streak, Modifier.animateItem()) }
        }
        insightLine?.let { text ->
            item(key = "insight") { InsightCard(text.first, text.second, Modifier.animateItem()) }
        }
        if (pending > 0) {
            item(key = "review") {
                ReviewCard(pending, onClick = onOpenReview, modifier = Modifier.animateItem())
            }
        }
        if (due > 0) {
            item(key = "due") {
                InboxCard(
                    icon = Icons.Rounded.Autorenew,
                    title = pluralStringResource(R.plurals.recurring_due_count, due, due),
                    body = stringResource(R.string.home_due_body),
                    onClick = onOpenRecurring,
                    modifier = Modifier.animateItem(),
                )
            }
        }
        if (!hasAccess && !introDismissed && state.loaded) {
            item(key = "captureIntro") {
                CaptureIntroCard(onSetUp = onOpenCapture, onDismiss = viewModel::dismissCaptureIntro, modifier = Modifier.animateItem())
            }
        }
        item(key = "actions") {
            Row(Modifier.enterAnimation(3), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ActionButton(
                    label = stringResource(R.string.home_add_expense),
                    primary = true,
                    icon = { Icon(Icons.Rounded.Add, null) },
                    onClick = { onAdd(TxType.EXPENSE) },
                    modifier = Modifier.weight(1f),
                )
                ActionButton(
                    label = stringResource(R.string.home_top_up),
                    primary = false,
                    icon = { Icon(Icons.Rounded.ArrowDownward, null) },
                    onClick = { onAdd(TxType.TOP_UP) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        if (state.showSetupCard) {
            item(key = "setup") {
                SetupCard(onSetup = onOpenWallets, onDismiss = viewModel::dismissSetupCard, modifier = Modifier.animateItem())
            }
        }
        if (state.wallets.isNotEmpty()) {
            item(key = "walletsHeader") {
                SectionHeader(stringResource(R.string.nav_wallets), Modifier.enterAnimation(3)) {
                    TextButton(onClick = onOpenWallets) { Text(stringResource(R.string.home_see_all), color = g.accent) }
                }
            }
            item(key = "wallets") {
                WalletCardStack(state.wallets, onAddMoney, Modifier.enterAnimation(4))
            }
        }
        if (goals.loaded) {
            item(key = "goalsHeader") {
                SectionHeader(stringResource(R.string.goals_title), Modifier.enterAnimation(4)) {
                    if (goals.items.isNotEmpty()) {
                        TextButton(onClick = onOpenGoals) { Text(stringResource(R.string.home_see_all), color = g.accent) }
                    }
                }
            }
            item(key = "goals") {
                if (goals.items.isEmpty()) {
                    StartGoalCard(onClick = onOpenGoals, modifier = Modifier.enterAnimation(4))
                } else {
                    LazyRow(Modifier.enterAnimation(4), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(goals.items, key = { it.goal.goal.id }) { item -> GoalMiniCard(item, onClick = onOpenGoals) }
                    }
                }
            }
        }
        item(key = "tools") {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).enterAnimation(5),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                GlassChip(stringResource(R.string.budgets_title), selected = false, onClick = onOpenBudgets, icon = Icons.Rounded.DonutLarge)
                GlassChip(stringResource(R.string.debts_title), selected = false, onClick = onOpenDebts, icon = Icons.Rounded.Handshake)
                GlassChip(stringResource(R.string.rates_title), selected = false, onClick = onOpenRates, icon = Icons.Rounded.CurrencyExchange)
            }
        }
        item(key = "recentHeader") {
            SectionHeader(stringResource(R.string.home_recent), Modifier.enterAnimation(5)) {
                if (state.recent.isNotEmpty()) {
                    TextButton(onClick = onOpenHistory) { Text(stringResource(R.string.home_see_all), color = g.accent) }
                }
            }
        }
        if (state.loaded && state.recent.isEmpty()) {
            item(key = "empty") {
                EmptyState(
                    icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                    title = stringResource(R.string.home_empty_title),
                    body = stringResource(R.string.home_empty_body),
                    modifier = Modifier.enterAnimation(6),
                )
            }
        }
        items(state.recent, key = { "tx-${it.id}" }) { tx ->
            TransactionRow(
                tx = tx,
                category = tx.categoryId?.let(state.categoriesById::get),
                wallet = state.walletsById[tx.walletId],
                modifier = Modifier.animateItem(),
            )
        }
    }
    }
    com.kubrobe.orbi.ui.components.GoldConfetti(trigger = monthWin, reduced = com.kubrobe.orbi.ui.theme.LocalReducedMotion.current)
    }
}

@Composable
private fun Greeting(onOpenSettings: () -> Unit, modifier: Modifier = Modifier) {
    val hour = LocalTime.now().hour
    val greeting = stringResource(
        when (hour) {
            in 5..11 -> R.string.home_greeting_morning
            in 12..17 -> R.string.home_greeting_afternoon
            else -> R.string.home_greeting_evening
        }
    )
    val g = LocalGlass.current
    Row(modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(greeting, style = MaterialTheme.typography.bodyLarge, color = g.textSecondary)
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineLarge, color = g.textPrimary)
        }
        GlassCard(Modifier.size(48.dp), shape = CircleShape, onClick = onOpenSettings) {
            Icon(
                Icons.Rounded.Settings,
                contentDescription = stringResource(R.string.nav_settings),
                tint = g.textPrimary,
                modifier = Modifier.align(Alignment.Center).size(24.dp),
            )
        }
    }
}

@Composable
private fun BalanceHero(state: HomeUiState, savedInGoals: Long, modifier: Modifier = Modifier) {
    val g = LocalGlass.current
    val animatedTotal = animatedLong(state.totalMain)
    // Show the per-currency breakdown only when you actually hold more than one currency.
    val breakdown = state.perCurrency.filterValues { it != 0L }.takeIf { it.size > 1 || (it.size == 1 && state.mainCurrency !in it) }
    GlassCard(modifier.fillMaxWidth(), shape = GlassShapeLarge) {
        Column(Modifier.padding(22.dp)) {
            Text(stringResource(R.string.home_total_balance), style = MaterialTheme.typography.labelLarge, color = g.textSecondary)
            Spacer(Modifier.height(6.dp))
            Text(
                money(animatedTotal, state.mainCurrency),
                style = MaterialTheme.typography.displaySmall.display(),
                color = g.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            breakdown?.forEach { (currency, amount) ->
                Text(
                    money(amount, currency),
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                    color = g.textSecondary,
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier
                    .clip(CircleShape)
                    .background(g.accent.copy(alpha = 0.16f))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.home_spent_today), style = MaterialTheme.typography.labelMedium, color = g.textSecondary)
                Spacer(Modifier.width(8.dp))
                Text(money(state.spentTodayMain, state.mainCurrency), style = MaterialTheme.typography.labelLarge.tabular(), color = g.textPrimary)
            }
            if (savedInGoals > 0L) {
                Spacer(Modifier.height(8.dp))
                // Goal money is set aside: it's not in the total above, so say where it is.
                Text(
                    stringResource(R.string.home_in_goals, money(savedInGoals, state.mainCurrency)),
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = g.textSecondary,
                )
            }
            if (state.missingRates) {
                Spacer(Modifier.height(10.dp))
                Text(stringResource(R.string.home_rates_missing), style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
            }
        }
    }
}

@Composable
private fun ActionButton(
    label: String,
    primary: Boolean,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val g = LocalGlass.current
    GlassCard(modifier.heightIn(min = 56.dp), strong = false, onClick = onClick) {
        Row(
            Modifier
                .fillMaxWidth()
                .then(if (primary) Modifier.background(g.accent) else Modifier)
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.material3.LocalContentColor provides if (primary) g.onAccent else g.textPrimary,
            ) {
                icon()
                Spacer(Modifier.width(8.dp))
                Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun SetupCard(onSetup: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val g = LocalGlass.current
    GlassCard(modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
            IconBadge(Icons.Rounded.Savings, g.accent)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.home_setup_title), style = MaterialTheme.typography.titleSmall, color = g.textPrimary)
                Spacer(Modifier.height(4.dp))
                Text(stringResource(R.string.home_setup_body), style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
                TextButton(onClick = onSetup, contentPadding = PaddingValues(0.dp)) {
                    Text(stringResource(R.string.home_setup_action), color = g.accent)
                }
            }
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_close), tint = g.textSecondary)
            }
        }
    }
}

@Composable
private fun ReviewCard(count: Int, onClick: () -> Unit, modifier: Modifier = Modifier) =
    InboxCard(
        icon = Icons.Rounded.Inbox,
        title = pluralStringResource(R.plurals.review_count, count, count),
        body = stringResource(R.string.home_review_body),
        onClick = onClick,
        modifier = modifier,
    )

/** "Something is waiting for one tap" card: caught payments, due recurring payments. */
@Composable
private fun InboxCard(icon: ImageVector, title: String, body: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val g = LocalGlass.current
    GlassCard(modifier.fillMaxWidth(), onClick = onClick) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBadge(icon, g.accent)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = g.textPrimary)
                Text(body, style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = g.textSecondary)
        }
    }
}

@Composable
private fun CaptureIntroCard(onSetUp: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val g = LocalGlass.current
    GlassCard(modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
            IconBadge(Icons.Rounded.NotificationsActive, g.accent)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.home_capture_title), style = MaterialTheme.typography.titleSmall, color = g.textPrimary)
                Spacer(Modifier.height(4.dp))
                Text(stringResource(R.string.home_capture_body), style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
                TextButton(onClick = onSetUp, contentPadding = PaddingValues(0.dp)) {
                    Text(stringResource(R.string.home_capture_action), color = g.accent)
                }
            }
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_close), tint = g.textSecondary)
            }
        }
    }
}

@Composable
private fun GoalMiniCard(item: GoalItem, onClick: () -> Unit) {
    val g = LocalGlass.current
    val goal = item.goal.goal
    val tint = accentFor(goal.colorIndex)
    GlassCard(Modifier.width(200.dp), onClick = onClick) {
        Column(Modifier.padding(16.dp)) {
            GoalRing(
                fraction = item.progress.fraction,
                color = tint,
                track = g.glassBorderTop,
                icon = if (item.progress.reached) Icons.Rounded.Check else goalIcon(goal.iconKey),
                description = goalRingDescription(item),
                size = 48.dp,
                stroke = 5.dp,
            )
            Spacer(Modifier.height(10.dp))
            Text(goal.name, style = MaterialTheme.typography.labelLarge, color = g.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                stringResource(R.string.goal_saved_of, money(item.progress.saved, goal.currency), money(goal.targetMinor, goal.currency)),
                style = MaterialTheme.typography.bodySmall.tabular(),
                color = g.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(goalStatusLine(item), style = MaterialTheme.typography.labelSmall, color = if (item.progress.overdue) g.expense else g.textSecondary, maxLines = 2)
        }
    }
}

@Composable
private fun StartGoalCard(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val g = LocalGlass.current
    GlassCard(modifier.fillMaxWidth(), onClick = onClick) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Rounded.Savings, g.accent)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.home_goal_start_title), style = MaterialTheme.typography.titleSmall, color = g.textPrimary)
                Text(stringResource(R.string.home_goal_start_body), style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = g.textSecondary)
        }
    }
}
