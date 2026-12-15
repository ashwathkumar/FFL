package com.ashwath.ffl

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import androidx.navigation.compose.rememberNavController
import com.ashwath.ffl.navigation.FflNavHost
import com.ashwath.ffl.ui.theme.FflTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            FflTheme {
                val navController = rememberNavController()
                Scaffold { innerPadding ->
                    // consumeWindowInsets stops child app bars re-applying the
                    // status bar inset that the Scaffold already paid for.
                    Box(
                        modifier = Modifier
                            .padding(innerPadding)
                            .consumeWindowInsets(innerPadding)
                    ) {
                        FflNavHost(navController = navController)
                    }
                }
            }
        }
    }
}
