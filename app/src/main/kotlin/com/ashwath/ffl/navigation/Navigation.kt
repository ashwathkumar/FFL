package com.ashwath.ffl.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.ashwath.ffl.ui.home.BoardScreen
import com.ashwath.ffl.ui.home.ReviewScreen
import com.ashwath.ffl.ui.settings.SettingsScreen
import com.ashwath.ffl.ui.today.TodayScreen

sealed class Screen(val route: String) {
    data object Today : Screen("today")
    data object Board : Screen("board")
    data object Settings : Screen("settings")
    data object Review : Screen("review")
}

data class NavItem(
    val screen: Screen,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

val navItems = listOf(
    NavItem(Screen.Today, "Today", Icons.Filled.TaskAlt, Icons.Outlined.TaskAlt),
    NavItem(Screen.Board, "Board", Icons.Filled.Layers, Icons.Outlined.Layers)
)

/** Routes that keep the bottom bar. Settings is pushed over it. */
val topLevelRoutes = navItems.map { it.screen.route }.toSet()

@Composable
fun FflNavHost(navController: NavHostController, newTaskRequest: Long = 0L) {
    NavHost(navController = navController, startDestination = Screen.Today.route) {
        composable(Screen.Today.route) {
            TodayScreen(
                onOpenSettings = { navController.navigate(Screen.Settings.route) },
                newTaskRequest = newTaskRequest
            )
        }
        composable(Screen.Board.route) {
            BoardScreen(onClosePeriod = { navController.navigate(Screen.Review.route) })
        }
        composable(Screen.Review.route) {
            // Closing and backing out land in the same place; the difference
            // is only whether anything was written on the way.
            ReviewScreen(
                onBack = { navController.popBackStack() },
                onClosed = { navController.popBackStack() }
            )
        }
        composable(Screen.Settings.route) {
            SettingsScreen(onBack = {
                if (!navController.popBackStack()) {
                    navController.navigate(Screen.Today.route) { launchSingleTop = true }
                }
            })
        }
    }
}
