package com.ashwath.ffl.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.ashwath.ffl.ui.home.BoardScreen
import com.ashwath.ffl.ui.home.MirrorScreen
import com.ashwath.ffl.ui.home.ReviewScreen
import com.ashwath.ffl.ui.lists.ListDetailScreen
import com.ashwath.ffl.ui.lists.ListsScreen
import com.ashwath.ffl.ui.settings.SettingsScreen
import com.ashwath.ffl.ui.today.TodayScreen

sealed class Screen(val route: String) {
    data object Today : Screen("today")
    data object Board : Screen("board")
    data object Settings : Screen("settings")
    data object Lists : Screen("lists")
    data object Review : Screen("review")
    data object Mirror : Screen("mirror")

    /** One list, by id. */
    data object ListDetail : Screen("lists/{listId}") {
        fun of(listId: Long): String = "lists/" + listId
    }
}

data class NavItem(
    val screen: Screen,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

val navItems = listOf(
    NavItem(Screen.Today, "Today", Icons.Filled.TaskAlt, Icons.Outlined.TaskAlt),
    NavItem(Screen.Board, "Board", Icons.Filled.Layers, Icons.Outlined.Layers),
    NavItem(Screen.Lists, "Lists", Icons.Filled.Checklist, Icons.Outlined.Checklist)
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
            BoardScreen(
                onClosePeriod = { navController.navigate(Screen.Review.route) },
                onOpenMirror = { navController.navigate(Screen.Mirror.route) }
            )
        }
        composable(Screen.Lists.route) {
            ListsScreen(onOpenList = { navController.navigate(Screen.ListDetail.of(it)) })
        }
        composable(Screen.ListDetail.route) {
            ListDetailScreen(onBack = {
                if (!navController.popBackStack()) {
                    navController.navigate(Screen.Lists.route) { launchSingleTop = true }
                }
            })
        }
        composable(Screen.Review.route) {
            // Closing and backing out land in the same place; the difference
            // is only whether anything was written on the way.
            ReviewScreen(
                onBack = { navController.popBackStack() },
                onClosed = { navController.popBackStack() }
            )
        }
        composable(Screen.Mirror.route) {
            MirrorScreen(onBack = {
                if (!navController.popBackStack()) {
                    navController.navigate(Screen.Board.route) { launchSingleTop = true }
                }
            })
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
