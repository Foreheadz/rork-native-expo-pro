package com.rork.foreheadz.ui.navigation

import android.net.Uri
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.rork.foreheadz.model.GameMode
import com.rork.foreheadz.ui.screens.HomeScreen
import com.rork.foreheadz.ui.screens.LeaderboardScreen
import com.rork.foreheadz.ui.screens.SoloGameScreen
import com.rork.foreheadz.ui.screens.SoloSetupScreen
import com.rork.foreheadz.ui.screens.StoreScreen
import com.rork.foreheadz.ui.screens.TeamGameScreen
import com.rork.foreheadz.ui.screens.TeamSetupScreen
import com.rork.foreheadz.ui.theme.Palette

/** Route helpers shared by all screens. */
object Routes {
    const val HOME = "home"
    const val SOLO_SETUP = "soloSetup"
    const val TEAM_SETUP = "teamSetup"
    const val LEADERBOARD = "leaderboard"
    const val STORE = "store"

    fun solo(mode: GameMode, name: String) = "solo/${mode.raw}/${Uri.encode(name)}"
    fun team(team1: String, team2: String, rounds: Int) = "team/${Uri.encode(team1)}/${Uri.encode(team2)}/$rounds"
}

fun NavHostController.popToRoot() {
    popBackStack(Routes.HOME, inclusive = false)
}

/** Swaps the top screen (e.g. game over → head to head). */
fun NavHostController.replaceTop(route: String) {
    navigate(route) { popUpTo(Routes.HOME) }
}

@Composable
fun AppNavigation() {
    val nav = rememberNavController()
    NavHost(
        navController = nav,
        startDestination = Routes.HOME,
        modifier = Modifier.fillMaxSize().background(Palette.Night),
        enterTransition = { fadeIn(tween(260)) + scaleIn(tween(260), initialScale = 0.96f) },
        exitTransition = { fadeOut(tween(200)) },
        popEnterTransition = { fadeIn(tween(260)) },
        popExitTransition = { fadeOut(tween(200)) + scaleOut(tween(220), targetScale = 0.96f) },
    ) {
        composable(Routes.HOME) { HomeScreen(nav) }
        composable(Routes.SOLO_SETUP) { SoloSetupScreen(nav) }
        composable(Routes.TEAM_SETUP) { TeamSetupScreen(nav) }
        composable(Routes.LEADERBOARD) { LeaderboardScreen(nav) }
        composable(Routes.STORE) { StoreScreen(nav) }
        composable(
            "solo/{mode}/{name}",
            arguments = listOf(navArgument("mode") { type = NavType.StringType }, navArgument("name") { type = NavType.StringType }),
        ) { entry ->
            val mode = GameMode.fromRaw(entry.arguments?.getString("mode").orEmpty())
            val name = entry.arguments?.getString("name").orEmpty()
            SoloGameScreen(nav, mode, name)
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
                nav,
                entry.arguments?.getString("t1").orEmpty(),
                entry.arguments?.getString("t2").orEmpty(),
                entry.arguments?.getInt("rounds") ?: 5,
            )
        }
    }
}
