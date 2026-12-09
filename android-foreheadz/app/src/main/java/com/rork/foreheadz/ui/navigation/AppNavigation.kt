package com.rork.foreheadz.ui.navigation

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.rork.foreheadz.model.GameMode
import com.rork.foreheadz.services.DailyChallengeService
import com.rork.foreheadz.services.DailyLaunch
import com.rork.foreheadz.services.ForeheadImport
import com.rork.foreheadz.ui.components.ForeheadImportOverlay
import com.rork.foreheadz.ui.components.TvModeToast
import com.rork.foreheadz.ui.screens.DailyGameScreen
import com.rork.foreheadz.ui.screens.DailyResultScreen
import com.rork.foreheadz.ui.screens.DailyScreen
import com.rork.foreheadz.ui.screens.HomeScreen
import com.rork.foreheadz.ui.screens.LeaderboardScreen
import com.rork.foreheadz.ui.screens.MyForeheadzScreen
import com.rork.foreheadz.ui.screens.SoloGameScreen
import com.rork.foreheadz.ui.screens.SoloSetupScreen
import com.rork.foreheadz.ui.screens.StoreScreen
import com.rork.foreheadz.ui.screens.TeamGameScreen
import com.rork.foreheadz.ui.screens.TeamSetupScreen
import com.rork.foreheadz.ui.theme.Palette
import com.rork.foreheadz.ui.theme.rounded

/** Route names shared by the nav graph. */
object Routes {
    const val HOME = "home"
    const val DAILY = "daily"
    const val SOLO_SETUP = "soloSetup"
    const val TEAM_SETUP = "teamSetup"
    const val LEADERBOARD = "leaderboard"
    const val STORE = "store"
    const val DAILY_GAME = "dailyGame"
    const val DAILY_RESULT = "dailyResult"
    const val MY_FOREHEADZ = "myForeheadz"

    /** Bottom tabs; every other route opens full-screen without the bar. */
    val tabs = setOf(HOME, DAILY, STORE, LEADERBOARD)

    fun solo(mode: GameMode, name: String) = "solo/${mode.raw}/${Uri.encode(name)}"
    fun team(team1: String, team2: String, rounds: Int) = "team/${Uri.encode(team1)}/${Uri.encode(team2)}/$rounds"
}

/** Ignores taps while a transition is still running so double taps never push twice. */
private fun NavHostController.go(route: String, replaceTop: Boolean = false) {
    if (currentBackStackEntry?.lifecycle?.currentState != Lifecycle.State.RESUMED) return
    if (replaceTop) navigate(route) { popUpTo(Routes.HOME) } else navigate(route)
}

private fun NavHostController.back() {
    if (currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED) popBackStack()
}

private fun NavHostController.home() {
    popBackStack(Routes.HOME, inclusive = false)
}

/** Switches to a bottom tab, saving and restoring each tab's state. */
private fun NavHostController.switchTab(route: String) {
    if (currentBackStackEntry?.lifecycle?.currentState != Lifecycle.State.RESUMED) return
    navigate(route) {
        popUpTo(Routes.HOME) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** Returns to the Daily tab root (e.g. after the Daily game or its result). */
private fun NavHostController.toDailyTab() {
    if (currentBackStackEntry?.lifecycle?.currentState != Lifecycle.State.RESUMED) return
    navigate(Routes.DAILY) {
        popUpTo(Routes.HOME) { saveState = true }
        launchSingleTop = true
    }
}

@Composable
fun AppNavigation() {
    val nav = rememberNavController()
    val backStackEntry by nav.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.screenWidthDp > configuration.screenHeightDp
    val showBar = currentRoute in Routes.tabs && !isLandscape
    val daily by DailyChallengeService.state.collectAsStateWithLifecycle()

    // Tapping the noon reminder lands on the Daily tab, straight into today's challenge.
    LaunchedEffect(Unit) {
        DailyLaunch.requests.collect {
            if (!DailyLaunch.consume()) return@collect
            DailyChallengeService.refresh()
            nav.navigate(Routes.DAILY) {
                popUpTo(Routes.HOME) { saveState = true }
                launchSingleTop = true
            }
            nav.navigate(if (DailyChallengeService.state.value.hasPlayedToday) Routes.DAILY_RESULT else Routes.DAILY_GAME)
        }
    }

    // A forehead someone sent was just added: show it in My Foreheadz.
    LaunchedEffect(Unit) {
        ForeheadImport.openRequests.collect {
            if (!ForeheadImport.consumeOpen()) return@collect
            if (nav.currentDestination?.route != Routes.MY_FOREHEADZ) nav.go(Routes.MY_FOREHEADZ)
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().background(Palette.Night)) {
            NavHost(
                navController = nav,
                startDestination = Routes.HOME,
                modifier = Modifier.fillMaxSize().weight(1f),
                enterTransition = { fadeIn(tween(260)) + scaleIn(tween(260), initialScale = 0.96f) },
                exitTransition = { fadeOut(tween(200)) },
                popEnterTransition = { fadeIn(tween(260)) },
                popExitTransition = { fadeOut(tween(200)) + scaleOut(tween(220), targetScale = 0.96f) },
            ) {
                composable(Routes.HOME) {
                    HomeScreen(
                        onSolo = { nav.go(Routes.SOLO_SETUP) },
                        onTeam = { nav.go(Routes.TEAM_SETUP) },
                        onLeaderboard = { nav.go(Routes.LEADERBOARD) },
                        onMyForeheadz = { nav.go(Routes.MY_FOREHEADZ) },
                        onStore = { nav.go(Routes.STORE) },
                        onDaily = { nav.go(if (DailyChallengeService.state.value.hasPlayedToday) Routes.DAILY_RESULT else Routes.DAILY_GAME) },
                    )
                }
                composable(Routes.DAILY) {
                    DailyScreen(
                        onPlay = { nav.go(if (DailyChallengeService.state.value.hasPlayedToday) Routes.DAILY_RESULT else Routes.DAILY_GAME) },
                    )
                }
                composable(Routes.SOLO_SETUP) {
                    SoloSetupScreen(onBack = { nav.back() }, onPlay = { mode, name -> nav.go(Routes.solo(mode, name)) })
                }
                composable(Routes.TEAM_SETUP) {
                    TeamSetupScreen(onBack = { nav.back() }, onPlay = { t1, t2, rounds -> nav.go(Routes.team(t1, t2, rounds)) })
                }
                composable(Routes.LEADERBOARD) { LeaderboardScreen() }
                composable(Routes.MY_FOREHEADZ) { MyForeheadzScreen(onBack = { nav.back() }) }
                composable(Routes.STORE) { StoreScreen() }
                composable(Routes.DAILY_GAME) {
                    DailyGameScreen(onHome = { nav.toDailyTab() }, onBoard = { nav.switchTab(Routes.LEADERBOARD) })
                }
                composable(Routes.DAILY_RESULT) {
                    DailyResultScreen(onHome = { nav.toDailyTab() }, onBoard = { nav.switchTab(Routes.LEADERBOARD) })
                }
                composable(
                    "solo/{mode}/{name}",
                    arguments = listOf(
                        navArgument("mode") { type = NavType.StringType },
                        navArgument("name") { type = NavType.StringType },
                    ),
                ) { entry ->
                    SoloGameScreen(
                        mode = GameMode.fromRaw(entry.arguments?.getString("mode").orEmpty()),
                        playerName = entry.arguments?.getString("name").orEmpty(),
                        onHome = { nav.home() },
                        onHeadToHead = { nav.go(Routes.TEAM_SETUP, replaceTop = true) },
                    )
                }
                composable(
                    "team/{t1}/{t2}/{rounds}",
                    arguments = listOf(
                        navArgument("t1") { type = NavType.StringType },
                        navArgument("t2") { type = NavType.StringType },
                        navArgument("rounds") { type = NavType.IntType },
                    ),
                ) { entry ->
                    TeamGameScreen(
                        team1 = entry.arguments?.getString("t1").orEmpty(),
                        team2 = entry.arguments?.getString("t2").orEmpty(),
                        rounds = entry.arguments?.getInt("rounds") ?: 5,
                        onHome = { nav.home() },
                    )
                }
            }
            AnimatedVisibility(
                visible = showBar,
                enter = slideInVertically(tween(240)) { it } + fadeIn(tween(240)),
                exit = slideOutVertically(tween(200)) { it } + fadeOut(tween(200)),
            ) {
                ForeheadzNavBar(
                    currentRoute = currentRoute,
                    hasPlayedToday = daily.hasPlayedToday,
                    onSelect = { nav.switchTab(it) },
                )
            }
        }
        TvModeToast()
        ForeheadImportOverlay()
    }
}

/** Dark translucent bottom bar; the Daily tab carries a gold dot while today's try is still open. */
@Composable
private fun ForeheadzNavBar(currentRoute: String?, hasPlayedToday: Boolean, onSelect: (String) -> Unit) {
    NavigationBar(
        containerColor = Color(0xFF140C28).copy(alpha = 0.88f),
        contentColor = Color.White,
        tonalElevation = 0.dp,
    ) {
        val colors = NavigationBarItemDefaults.colors(
            selectedIconColor = Palette.Amber,
            selectedTextColor = Palette.Amber,
            indicatorColor = Palette.Amber.copy(alpha = 0.16f),
            unselectedIconColor = Color.White.copy(alpha = 0.55f),
            unselectedTextColor = Color.White.copy(alpha = 0.55f),
        )
        NavigationBarItem(
            selected = currentRoute == Routes.HOME,
            onClick = { onSelect(Routes.HOME) },
            icon = { Icon(Icons.Filled.Home, contentDescription = "Home") },
            label = { Text("Home", style = rounded(10f, FontWeight.ExtraBold)) },
            colors = colors,
        )
        NavigationBarItem(
            selected = currentRoute == Routes.DAILY,
            onClick = { onSelect(Routes.DAILY) },
            icon = {
                if (hasPlayedToday) {
                    Icon(Icons.Filled.Bolt, contentDescription = "Daily")
                } else {
                    BadgedBox(badge = { Badge(containerColor = Palette.Amber) }) {
                        Icon(Icons.Filled.Bolt, contentDescription = "Daily")
                    }
                }
            },
            label = { Text("Daily", style = rounded(10f, FontWeight.ExtraBold)) },
            colors = colors,
        )
        NavigationBarItem(
            selected = currentRoute == Routes.STORE,
            onClick = { onSelect(Routes.STORE) },
            icon = { Icon(Icons.Filled.ShoppingCart, contentDescription = "Store") },
            label = { Text("Store", style = rounded(10f, FontWeight.ExtraBold)) },
            colors = colors,
        )
        NavigationBarItem(
            selected = currentRoute == Routes.LEADERBOARD,
            onClick = { onSelect(Routes.LEADERBOARD) },
            icon = { Icon(Icons.Filled.EmojiEvents, contentDescription = "Leaderboard") },
            label = { Text("Leaderboard", style = rounded(10f, FontWeight.ExtraBold)) },
            colors = colors,
        )
    }
}
