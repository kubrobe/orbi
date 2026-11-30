package com.kubrobe.orbi.ui

import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.animation.scaleOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.ripple
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import com.kubrobe.orbi.ui.components.rememberHaptics
import com.kubrobe.orbi.ui.theme.LocalReducedMotion
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import androidx.annotation.StringRes
import androidx.compose.runtime.LaunchedEffect
import com.kubrobe.orbi.LaunchAction
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import com.kubrobe.orbi.ui.components.LocalSharedTransitionScope
import com.kubrobe.orbi.ui.wallets.WalletDetailScreen
import com.kubrobe.orbi.ui.wallets.WalletDetailViewModel
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.kubrobe.orbi.R
import com.kubrobe.orbi.data.db.TxType
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.navigation.NavBackStackEntry
import com.kubrobe.orbi.ui.add.AddTransactionScreen
import com.kubrobe.orbi.ui.capture.CaptureSetupScreen
import com.kubrobe.orbi.ui.importer.ImportScreen
import com.kubrobe.orbi.ui.recurring.RecurringScreen
import com.kubrobe.orbi.ui.goals.GoalsScreen
import com.kubrobe.orbi.ui.budgets.BudgetsScreen
import com.kubrobe.orbi.ui.debts.DebtsScreen
import com.kubrobe.orbi.ui.rates.RatesScreen
import com.kubrobe.orbi.ui.backup.BackupScreen
import com.kubrobe.orbi.ui.chat.ChatScreen
import com.kubrobe.orbi.ui.review.ReviewScreen
import com.kubrobe.orbi.ui.add.AddTransactionViewModel
import com.kubrobe.orbi.ui.history.HistoryScreen
import com.kubrobe.orbi.ui.home.HomeScreen
import com.kubrobe.orbi.ui.settings.SettingsScreen
import com.kubrobe.orbi.ui.stats.StatsScreen
import com.kubrobe.orbi.ui.theme.LocalGlass
import com.kubrobe.orbi.ui.theme.OrbiBackground
import com.kubrobe.orbi.ui.theme.glassSurface
import com.kubrobe.orbi.ui.wallets.WalletsScreen
import kotlinx.coroutines.launch

val LocalSnackbarHost = staticCompositionLocalOf<SnackbarHostState> { error("No SnackbarHostState") }

/** Typed routes (no raw strings scattered around the app). */
sealed class Route(val route: String) {
    data object Home : Route("home")
    data object History : Route("history")
    data object Stats : Route("stats")
    data object Wallets : Route("wallets")
    data object Settings : Route("settings")
    data object Review : Route("review")
    data object Capture : Route("capture")
    data object Import : Route("import")
    data object Recurring : Route("recurring")
    data object Goals : Route("goals")
    data object Budgets : Route("budgets")
    data object Debts : Route("debts")
    data object Rates : Route("rates")
    data object Backup : Route("backup")
    data object Chat : Route("chat")
    data object WalletDetail : Route("wallet/{${WalletDetailViewModel.ARG_ID}}") {
        fun create(id: Long) = "wallet/$id"
    }
    data object Add : Route("add?${AddTransactionViewModel.ARG_TYPE}={${AddTransactionViewModel.ARG_TYPE}}&${AddTransactionViewModel.ARG_WALLET}={${AddTransactionViewModel.ARG_WALLET}}&${AddTransactionViewModel.ARG_EDIT}={${AddTransactionViewModel.ARG_EDIT}}&${AddTransactionViewModel.ARG_CATEGORY}={${AddTransactionViewModel.ARG_CATEGORY}}") {
        /** Opens the same screen filled with an existing transaction. */
        fun edit(id: Long) = "add?${AddTransactionViewModel.ARG_TYPE}=${TxType.EXPENSE.name}&${AddTransactionViewModel.ARG_WALLET}=-1&${AddTransactionViewModel.ARG_EDIT}=$id"
        fun create(type: TxType, walletId: Long? = null, categoryId: Long? = null) =
            "add?${AddTransactionViewModel.ARG_TYPE}=${type.name}&${AddTransactionViewModel.ARG_WALLET}=${walletId ?: -1L}&${AddTransactionViewModel.ARG_CATEGORY}=${categoryId ?: -1L}"
    }
}

private data class TopLevel(val route: Route, @StringRes val label: Int, val icon: ImageVector)

private val topLevel = listOf(
    TopLevel(Route.Home, R.string.nav_home, Icons.Rounded.Home),
    TopLevel(Route.History, R.string.nav_history, Icons.AutoMirrored.Rounded.ReceiptLong),
    TopLevel(Route.Stats, R.string.nav_stats, Icons.Rounded.PieChart),
    TopLevel(Route.Wallets, R.string.nav_wallets, Icons.Rounded.AccountBalanceWallet),
    TopLevel(Route.Settings, R.string.nav_settings, Icons.Rounded.Settings),
)

/** The four tabs in the floating bar (Settings is opened from the gear on Home and keeps the bar visible). */
private val barTabs = topLevel.filter { it.route != Route.Settings }

private const val BOTTOM_BAR_SPACE = 112 // dp of list padding so content never hides behind the floating bar

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun OrbiAppUi(
    launchAction: LaunchAction? = null,
    launchCategoryId: Long? = null,
    onLaunchActionHandled: () -> Unit = {},
) {
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val backStack by nav.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val showBottomBar = topLevel.any { it.route.route == currentRoute }

    val savedExpense = stringResource(R.string.saved_expense)
    val savedTopUp = stringResource(R.string.saved_topup)

    // Screen content padding: status bar on top, bottom bar + nav bar at the bottom, 20dp gutters.
    val status = WindowInsets.statusBars.asPaddingValues()
    val navBar = WindowInsets.navigationBars.asPaddingValues()
    val contentPadding = PaddingValues(
        start = 20.dp,
        end = 20.dp,
        top = status.calculateTopPadding() + 8.dp,
        bottom = navBar.calculateBottomPadding() + BOTTOM_BAR_SPACE.dp,
    )
    // Screens without the bottom bar only need room for the system navigation bar.
    val detailPadding = PaddingValues(
        start = 20.dp,
        end = 20.dp,
        top = status.calculateTopPadding() + 4.dp,
        bottom = navBar.calculateBottomPadding() + 24.dp,
    )
    val importedMessage = stringResource(R.string.import_done)

    // Opened from the widget or a notification: go straight to the right screen (once).
    LaunchedEffect(launchAction) {
        when (launchAction) {
            LaunchAction.ADD_EXPENSE -> nav.navigate(Route.Add.create(TxType.EXPENSE, categoryId = launchCategoryId)) { launchSingleTop = true }
            LaunchAction.RECURRING -> nav.navigate(Route.Recurring.route) { launchSingleTop = true }
            LaunchAction.BUDGETS -> nav.navigate(Route.Budgets.route) { launchSingleTop = true }
            LaunchAction.DEBTS -> nav.navigate(Route.Debts.route) { launchSingleTop = true }
            LaunchAction.STATS -> nav.navigate(Route.Stats.route) { launchSingleTop = true }
            LaunchAction.HOME -> Unit // already the start screen
            null -> return@LaunchedEffect
        }
        onLaunchActionHandled()
    }

    val hazeState = remember { HazeState() }
    CompositionLocalProvider(LocalSnackbarHost provides snackbar) {
      Box(Modifier.fillMaxSize()) {
        // Everything the glass bar floats over is the "haze source": the bar blurs what is behind it.
        OrbiBackground(Modifier.hazeSource(hazeState)) {
            SharedTransitionLayout {
            CompositionLocalProvider(LocalSharedTransitionScope provides this) {
            NavHost(
                navController = nav,
                startDestination = Route.Home.route,
                // Tabs: the new screen fades in while growing slightly from 96%.
                enterTransition = { fadeIn(tween(260)) + scaleIn(tween(260, easing = FastOutSlowInEasing), initialScale = 0.96f) },
                exitTransition = { fadeOut(tween(160)) },
            ) {
                composable(Route.Home.route) {
                    HomeScreen(
                        contentPadding = contentPadding,
                        onAdd = { type -> nav.navigate(Route.Add.create(type)) },
                        onAddMoney = { walletId -> nav.navigate(Route.Add.create(TxType.TOP_UP, walletId)) },
                        onOpenWallets = { nav.navigateTopLevel(Route.Wallets) },
                        onOpenHistory = { nav.navigateTopLevel(Route.History) },
                        onOpenSettings = { nav.navigateTopLevel(Route.Settings) },
                        onOpenReview = { nav.navigate(Route.Review.route) },
                        onOpenCapture = { nav.navigate(Route.Capture.route) },
                        onOpenRecurring = { nav.navigate(Route.Recurring.route) },
                        onOpenGoals = { nav.navigate(Route.Goals.route) },
                        onOpenBudgets = { nav.navigate(Route.Budgets.route) },
                        onOpenDebts = { nav.navigate(Route.Debts.route) },
                        onOpenRates = { nav.navigate(Route.Rates.route) },
                        onOpenChat = { nav.navigate(Route.Chat.route) },
                    )
                }
                composable(Route.History.route) {
                    HistoryScreen(contentPadding, onEdit = { id -> nav.navigate(Route.Add.edit(id)) })
                }
                composable(Route.Stats.route) { StatsScreen(contentPadding) }
                composable(Route.Wallets.route) {
                    WalletsScreen(
                        contentPadding,
                        onOpenWallet = { id -> nav.navigate(Route.WalletDetail.create(id)) },
                        visibilityScope = this,
                    )
                }
                // The card grows out of the one on the Wallets list, so this screen only fades.
                composable(
                    route = Route.WalletDetail.route,
                    arguments = listOf(navArgument(WalletDetailViewModel.ARG_ID) { type = NavType.LongType }),
                    enterTransition = { fadeIn(tween(260)) },
                    exitTransition = { fadeOut(tween(160)) },
                    popEnterTransition = { fadeIn(tween(220)) },
                    popExitTransition = { fadeOut(tween(200)) },
                ) {
                    WalletDetailScreen(detailPadding, onBack = { nav.popBackStack() }, visibilityScope = this)
                }
                composable(Route.Settings.route) {
                    SettingsScreen(
                        contentPadding = contentPadding,
                        onOpenCapture = { nav.navigate(Route.Capture.route) },
                        onOpenImport = { nav.navigate(Route.Import.route) },
                        onOpenRecurring = { nav.navigate(Route.Recurring.route) },
                        onOpenBackup = { nav.navigate(Route.Backup.route) },
                    )
                }
                // Detail screens slide in from the right (forward) and back out to the right.
                val forwardIn: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition =
                    { slideInHorizontally(tween(280)) { it / 4 } + fadeIn(tween(220)) }
                val backOut: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition =
                    { slideOutHorizontally(tween(200)) { it / 4 } + fadeOut(tween(160)) }
                composable(Route.Review.route, enterTransition = forwardIn, popExitTransition = backOut) {
                    ReviewScreen(detailPadding, onBack = { nav.popBackStack() })
                }
                composable(Route.Capture.route, enterTransition = forwardIn, popExitTransition = backOut) {
                    CaptureSetupScreen(detailPadding, onBack = { nav.popBackStack() })
                }
                composable(Route.Goals.route, enterTransition = forwardIn, popExitTransition = backOut) {
                    GoalsScreen(detailPadding, onBack = { nav.popBackStack() })
                }
                composable(Route.Budgets.route, enterTransition = forwardIn, popExitTransition = backOut) {
                    BudgetsScreen(detailPadding, onBack = { nav.popBackStack() })
                }
                composable(Route.Debts.route, enterTransition = forwardIn, popExitTransition = backOut) {
                    DebtsScreen(detailPadding, onBack = { nav.popBackStack() })
                }
                composable(Route.Chat.route, enterTransition = forwardIn, popExitTransition = backOut) {
                    ChatScreen(detailPadding, onBack = { nav.popBackStack() }, onOpenSettings = { nav.navigateTopLevel(Route.Settings) })
                }
                composable(Route.Backup.route, enterTransition = forwardIn, popExitTransition = backOut) {
                    BackupScreen(detailPadding, onBack = { nav.popBackStack() })
                }
                composable(Route.Rates.route, enterTransition = forwardIn, popExitTransition = backOut) {
                    RatesScreen(detailPadding, onBack = { nav.popBackStack() })
                }
                composable(Route.Recurring.route, enterTransition = forwardIn, popExitTransition = backOut) {
                    RecurringScreen(detailPadding, onBack = { nav.popBackStack() })
                }
                composable(Route.Import.route, enterTransition = forwardIn, popExitTransition = backOut) {
                    ImportScreen(
                        contentPadding = detailPadding,
                        onBack = { nav.popBackStack() },
                        onImported = { count ->
                            nav.popBackStack()
                            scope.launch { snackbar.showSnackbar(importedMessage.format(count)) }
                        },
                    )
                }
                composable(
                    route = Route.Add.route,
                    arguments = listOf(
                        navArgument(AddTransactionViewModel.ARG_TYPE) {
                            type = NavType.StringType
                            defaultValue = TxType.EXPENSE.name
                        },
                        navArgument(AddTransactionViewModel.ARG_WALLET) {
                            type = NavType.LongType
                            defaultValue = -1L
                        },
                        navArgument(AddTransactionViewModel.ARG_EDIT) {
                            type = NavType.LongType
                            defaultValue = -1L
                        },
                        navArgument(AddTransactionViewModel.ARG_CATEGORY) {
                            type = NavType.LongType
                            defaultValue = -1L
                        },
                    ),
                    // The add screen grows out of the + button (bottom centre) and shrinks back into it.
                    enterTransition = {
                        fadeIn(tween(220)) +
                            scaleIn(spring(dampingRatio = 0.8f, stiffness = 380f), initialScale = 0.82f, transformOrigin = TransformOrigin(0.5f, 0.97f)) +
                            slideInVertically(tween(320)) { it / 8 }
                    },
                    exitTransition = { fadeOut(tween(160)) },
                    popEnterTransition = { fadeIn(tween(220)) },
                    popExitTransition = {
                        fadeOut(tween(170)) +
                            scaleOut(tween(200), targetScale = 0.86f, transformOrigin = TransformOrigin(0.5f, 0.97f)) +
                            slideOutVertically(tween(200)) { it / 8 }
                    },
                ) {
                    AddTransactionScreen(
                        onBack = { nav.popBackStack() },
                        onSaved = { type ->
                            nav.popBackStack()
                            scope.launch { snackbar.showSnackbar(if (type == TxType.EXPENSE) savedExpense else savedTopUp) }
                        },
                    )
                }
            }
            }
            }

        }
        Column(Modifier.align(Alignment.BottomCenter)) {
            SnackbarHost(snackbar, Modifier.padding(horizontal = 16.dp)) { data ->
                Snackbar(data, shape = RoundedCornerShape(16.dp))
            }
            AnimatedVisibility(
                visible = showBottomBar,
                enter = slideInVertically(spring(dampingRatio = 0.8f, stiffness = 400f)) { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
            ) {
                BottomBar(
                    currentRoute = currentRoute,
                    hazeState = hazeState,
                    onSelect = { nav.navigateTopLevel(it) },
                    onAdd = { nav.navigate(Route.Add.create(TxType.EXPENSE)) },
                    onTopUp = { nav.navigate(Route.Add.create(TxType.TOP_UP)) },
                )
            }
        }
      }
    }
}

private fun NavHostController.navigateTopLevel(route: Route) {
    navigate(route.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/**
 * Floating glass bar: four tabs and a raised "+" in the middle (tap = new expense, long press = top up).
 * The bar blurs what is behind it (real blur on Android 12+, a soft frosted fill on older phones),
 * and a highlight slides between tabs with a spring.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BottomBar(
    currentRoute: String?,
    hazeState: HazeState,
    onSelect: (Route) -> Unit,
    onAdd: () -> Unit,
    onTopUp: () -> Unit,
) {
    val g = LocalGlass.current
    val reduced = LocalReducedMotion.current
    val haptics = rememberHaptics()
    val selectedTab = barTabs.indexOfFirst { it.route.route == currentRoute }
    val pill = RoundedCornerShape(50)
    val haze = remember(g) {
        HazeStyle(
            backgroundColor = g.background,
            tint = HazeTint(g.glassStrongFill.copy(alpha = if (g.isDark) 0.40f else 0.50f)),
            blurRadius = 24.dp,
            noiseFactor = 0.04f,
            fallbackTint = HazeTint(g.glassStrongFill),
        )
    }
    Box(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .height(68.dp)
                .shadow(18.dp, pill, ambientColor = Color.Black.copy(alpha = 0.5f), spotColor = Color.Black.copy(alpha = 0.5f))
                .clip(pill)
                .hazeEffect(hazeState, haze)
                .border(1.dp, Brush.verticalGradient(listOf(g.glassBorderTop, g.glassBorderBottom)), pill),
        ) {
            val slotWidth = maxWidth / 5
            if (selectedTab >= 0) {
                // Tabs sit in slots 0, 1, 3, 4; slot 2 belongs to the + button.
                val slot = if (selectedTab < 2) selectedTab else selectedTab + 1
                val x by animateDpAsState(
                    targetValue = slotWidth * slot,
                    animationSpec = if (reduced) snap() else spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
                    label = "barHighlight",
                )
                Box(
                    Modifier
                        .offset(x = x + 4.dp, y = 8.dp)
                        .width(slotWidth - 8.dp)
                        .height(52.dp)
                        .clip(pill)
                        .background(g.accent.copy(alpha = 0.20f)),
                )
            }
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                barTabs.forEachIndexed { index, item ->
                    if (index == 2) Spacer(Modifier.weight(1f))
                    val isSelected = index == selectedTab
                    val label = stringResource(item.label)
                    val iconScale by animateFloatAsState(
                        targetValue = if (isSelected && !reduced) 1.14f else 1f,
                        animationSpec = spring(dampingRatio = 0.5f, stiffness = 500f),
                        label = "tabIcon",
                    )
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .semantics { this.selected = isSelected }
                            .clickable(role = Role.Tab, onClick = {
                                if (!isSelected) haptics.tick()
                                onSelect(item.route)
                            }),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            item.icon,
                            contentDescription = null,
                            tint = if (isSelected) g.accent else g.textSecondary,
                            modifier = Modifier
                                .size(24.dp)
                                .graphicsLayer { scaleX = iconScale; scaleY = iconScale },
                        )
                        Text(
                            label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) g.textPrimary else g.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // The raised + button, drawn over the bar's top edge.
        val interaction = remember { MutableInteractionSource() }
        val pressed by interaction.collectIsPressedAsState()
        val pressScale by animateFloatAsState(
            targetValue = if (pressed && !reduced) 0.9f else 1f,
            animationSpec = spring(dampingRatio = 0.5f, stiffness = 500f),
            label = "plusPress",
        )
        val addLabel = stringResource(R.string.home_add_expense)
        val topUpLabel = stringResource(R.string.home_top_up)
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-12).dp)
                .size(60.dp)
                .graphicsLayer { scaleX = pressScale; scaleY = pressScale }
                .shadow(16.dp, CircleShape, ambientColor = g.accent, spotColor = g.accent)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(lerp(g.accent, Color.White, 0.35f), g.accent)))
                .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                .combinedClickable(
                    interactionSource = interaction,
                    indication = ripple(),
                    role = Role.Button,
                    onClickLabel = addLabel,
                    onLongClickLabel = topUpLabel,
                    onLongClick = {
                        haptics.confirm()
                        onTopUp()
                    },
                    onClick = {
                        haptics.tap()
                        onAdd()
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Add, contentDescription = addLabel, tint = g.onAccent, modifier = Modifier.size(30.dp))
        }
    }
}
