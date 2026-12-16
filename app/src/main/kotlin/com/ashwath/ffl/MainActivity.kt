package com.ashwath.ffl

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.ashwath.ffl.navigation.FflNavHost
import com.ashwath.ffl.navigation.Screen
import com.ashwath.ffl.navigation.navItems
import com.ashwath.ffl.navigation.topLevelRoutes
import com.ashwath.ffl.notifications.ReminderScheduler
import com.ashwath.ffl.ui.theme.FflTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var scheduler: ReminderScheduler

    /**
     * When the widget's plus was last tapped, as a ticket rather than a flag:
     * the editor has to open again on a second tap, and a boolean that is
     * already true says nothing happened.
     */
    private var newTaskRequest by mutableStateOf(0L)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        // Alarms are also lost to a force-stop, not just a reboot, so they are
        // laid down again on every start.
        lifecycleScope.launch { scheduler.rescheduleAll() }

        takeNewTaskRequest(intent)

        setContent {
            FflTheme {
                AskForNotificationsOnce()
                val navController = rememberNavController()
                val backStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = backStackEntry?.destination?.route

                // The plus can arrive while Board or Settings is on screen.
                LaunchedEffect(newTaskRequest) {
                    if (newTaskRequest != 0L) {
                        navController.navigate(Screen.Today.route) {
                            popUpTo(navController.graph.startDestinationId) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                }

                Scaffold(
                    bottomBar = {
                        if (currentRoute == null || currentRoute in topLevelRoutes) {
                            BottomBar(navController, currentRoute)
                        }
                    }
                ) { innerPadding ->
                    // consumeWindowInsets stops child app bars re-applying the
                    // status bar inset that the Scaffold already paid for.
                    Box(
                        modifier = Modifier
                            .padding(innerPadding)
                            .consumeWindowInsets(innerPadding)
                    ) {
                        FflNavHost(
                            navController = navController,
                            newTaskRequest = newTaskRequest
                        )
                    }
                }
            }
        }
    }

    // singleTop in the manifest, so a tap while the app is already open comes
    // through here rather than stacking a second copy of it.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        takeNewTaskRequest(intent)
    }

    private fun takeNewTaskRequest(intent: Intent?) {
        if (intent?.getBooleanExtra(AppIntents.EXTRA_NEW_TASK, false) != true) return
        // Spent once: without this a rotation would reopen the editor.
        intent.removeExtra(AppIntents.EXTRA_NEW_TASK)
        newTaskRequest = SystemClock.elapsedRealtime()
    }
}

@Composable
private fun AskForNotificationsOnce() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Declining is a valid answer; Settings explains what it costs. */ }
    LaunchedEffect(Unit) { launcher.launch(Manifest.permission.POST_NOTIFICATIONS) }
}

@Composable
private fun BottomBar(navController: NavHostController, currentRoute: String?) {
    NavigationBar {
        navItems.forEach { item ->
            val selected = currentRoute == item.screen.route
            NavigationBarItem(
                selected = selected,
                onClick = {
                    if (!selected) {
                        navController.navigate(item.screen.route) {
                            popUpTo(navController.graph.startDestinationId) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                },
                icon = {
                    Icon(
                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                        contentDescription = null
                    )
                },
                label = { Text(item.label) }
            )
        }
    }
}
