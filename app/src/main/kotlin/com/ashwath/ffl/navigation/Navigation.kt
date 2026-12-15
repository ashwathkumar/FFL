package com.ashwath.ffl.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.ashwath.ffl.ui.home.BoardScreen

sealed class Screen(val route: String) {
    data object Board : Screen("board")
}

@Composable
fun FflNavHost(navController: NavHostController) {
    NavHost(navController = navController, startDestination = Screen.Board.route) {
        composable(Screen.Board.route) {
            BoardScreen()
        }
    }
}
