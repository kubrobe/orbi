package com.kubrobe.orbi.ui

import androidx.annotation.StringRes
import androidx.compose.runtime.LaunchedEffect
import com.kubrobe.orbi.LaunchAction
import androidx.compose.animation.AnimatedVisibility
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
    data object Add : Route("add?${AddTransactionViewModel.ARG_TYPE}={${AddTransactionViewModel.ARG_TYPE}}") {
        fun create(type: TxType) = "add?${AddTransactionViewModel.ARG_TYPE}=${type.name}"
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

private const val BOTTOM_BAR_SPACE = 96 // dp of list padding so content never hides behind the bar

@Composable
fun OrbiAppUi(
    launchAction: LaunchAction? = null,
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
            LaunchAction.ADD_EXPENSE -> nav.navigate(Route.Add.create(TxType.EXPENSE)) { launchSingleTop = true }
            LaunchAction.RECURRING -> nav.navigate(Route.Recurring.route) { launchSingleTop = true }
            null -> return@LaunchedEffect
        }
        onLaunchActionHandled()
    }

    CompositionLocalProvider(LocalSnackbarHost provides snackbar) {
        OrbiBackground {
            NavHost(
                navController = nav,
                startDestination = Route.Home.route,
                enterTransition = { fadeIn(tween(220)) },
                exitTransition = { fadeOut(tween(150)) },
            ) {
                composable(Route.Home.route) {
                    HomeScreen(
                        contentPadding = contentPadding,
                        onAdd = { type -> nav.navigate(Route.Add.create(type)) },
                        onOpenWallets = { nav.navigateTopLevel(Route.Wallets) },
                        onOpenHistory = { nav.navigateTopLevel(Route.History) },
                        onOpenSettings = { nav.navigateTopLevel(Route.Settings) },
                        onOpenReview = { nav.navigate(Route.Review.route) },
                        onOpenCapture = { nav.navigate(Route.Capture.route) },
                        onOpenRecurring = { nav.navigate(Route.Recurring.route) },
                        onOpenGoals = { nav.navigate(Route.Goals.route) },
                    )
                }
                composable(Route.History.route) { HistoryScreen(contentPadding) }
                composable(Route.Stats.route) { StatsScreen(contentPadding) }
                composable(Route.Wallets.route) { WalletsScreen(contentPadding) }
                composable(Route.Settings.route) {
                    SettingsScreen(
                        contentPadding = contentPadding,
                        onOpenCapture = { nav.navigate(Route.Capture.route) },
                        onOpenImport = { nav.navigate(Route.Import.route) },
                        onOpenRecurring = { nav.navigate(Route.Recurring.route) },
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
                    arguments = listOf(navArgument(AddTransactionViewModel.ARG_TYPE) {
                        type = NavType.StringType
                        defaultValue = TxType.EXPENSE.name
                    }),
                    // The add sheet rises from below (deeper level) and drops back down on exit.
                    enterTransition = { slideInVertically(tween(320)) { it / 3 } + fadeIn(tween(240)) },
                    exitTransition = { slideOutVertically(tween(200)) { it / 3 } + fadeOut(tween(160)) },
                    popEnterTransition = { fadeIn(tween(220)) },
                    popExitTransition = { slideOutVertically(tween(200)) { it / 3 } + fadeOut(tween(160)) },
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

            Column(Modifier.align(Alignment.BottomCenter)) {
                SnackbarHost(snackbar, Modifier.padding(horizontal = 16.dp)) { data ->
                    Snackbar(data, shape = RoundedCornerShape(16.dp))
                }
                AnimatedVisibility(
                    visible = showBottomBar,
                    enter = slideInVertically { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut(),
                ) {
                    BottomBar(
                        currentRoute = currentRoute,
                        onSelect = { nav.navigateTopLevel(it) },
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

@Composable
private fun BottomBar(currentRoute: String?, onSelect: (Route) -> Unit) {
    val g = LocalGlass.current
    Row(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .glassSurface(RoundedCornerShape(28.dp), strong = true)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        topLevel.forEach { item ->
            val isSelected = item.route.route == currentRoute
            val label = stringResource(item.label)
            Column(
                Modifier
                    .weight(1f)
                    .heightIn(min = 56.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(if (isSelected) g.accent.copy(alpha = 0.18f) else androidx.compose.ui.graphics.Color.Transparent)
                    .semantics { this.selected = isSelected }
                    .clickable(role = Role.Tab, onClick = { onSelect(item.route) })
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    item.icon,
                    contentDescription = null,
                    tint = if (isSelected) g.accent else g.textSecondary,
                    modifier = Modifier.size(24.dp),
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
