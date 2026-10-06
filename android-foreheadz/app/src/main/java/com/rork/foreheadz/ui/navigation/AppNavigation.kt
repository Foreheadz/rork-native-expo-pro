package com.rork.foreheadz.ui.navigation

import android.net.Uri
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.rork.foreheadz.model.GameMode
import com.rork.foreheadz.services.DailyChallengeService
import com.rork.foreheadz.services.DailyLaunch
import com.rork.foreheadz.ui.components.TvModeToast
import com.rork.foreheadz.ui.screens.DailyGameScreen
import com.rork.foreheadz.ui.screens.DailyResultScreen
import com.rork.foreheadz.ui.screens.HomeScreen
import com.rork.foreheadz.ui.screens.LeaderboardScreen
import com.rork.foreheadz.ui.screens.SoloGameScreen
import com.rork.foreheadz.ui.screens.SoloSetupScreen
import com.rork.foreheadz.ui.screens.StoreScreen
import com.rork.foreheadz.ui.screens.TeamGameScreen
import com.rork.foreheadz.ui.screens.TeamSetupScreen
import com.rork.foreheadz.ui.theme.Palette

/** Route names shared by the nav graph. */
object Routes {
    const val HOME = "home"
    const val SOLO_SETUP = "soloSetup"
    const val TEAM_SETUP = "teamSetup"
    const val LEADERBOARD = "leaderboard"
    const val STORE = "store"
    const val DAILY_GAME = "dailyGame"
    const val DAILY_RESULT = "dailyResult"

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

@Composable
fun AppNavigation() {
    val nav = rememberNavController()
    // Tapping the noon reminder opens today's challenge.
    LaunchedEffect(Unit) {
        DailyLaunch.requests.collect { count ->
            if (count == 0) return@collect
            DailyChallengeService.refresh()
            nav.navigate(if (DailyChallengeService.state.value.hasPlayedToday) Routes.DAILY_RESULT else Routes.DAILY_GAME) {
                popUpTo(Routes.HOME) { inclusive = false }
            }
        }
    }
    Box(Modifier.fillMaxSize()) {
    NavHost(
        navController = nav,
        startDestination = Routes.HOME,
        modifier = Modifier.fillMaxSize().background(Palette.Night),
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
                onStore = { nav.go(Routes.STORE) },
                onDaily = { nav.go(if (DailyChallengeService.state.value.hasPlayedToday) Routes.DAILY_RESULT else Routes.DAILY_GAME) },
            )
        }
        composable(Routes.SOLO_SETUP) {
            SoloSetupScreen(onBack = { nav.back() }, onPlay = { mode, name -> nav.go(Routes.solo(mode, name)) })
        }
        composable(Routes.TEAM_SETUP) {
            TeamSetupScreen(onBack = { nav.back() }, onPlay = { t1, t2, rounds -> nav.go(Routes.team(t1, t2, rounds)) })
        }
        composable(Routes.LEADERBOARD) { LeaderboardScreen(onBack = { nav.back() }) }
        composable(Routes.STORE) { StoreScreen(onBack = { nav.back() }) }
        composable(Routes.DAILY_GAME) { DailyGameScreen(onHome = { nav.home() }) }
        composable(Routes.DAILY_RESULT) { DailyResultScreen(onHome = { nav.home() }) }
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
    TvModeToast()
    }
}
