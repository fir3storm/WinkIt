package com.winkit.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.winkit.app.ui.Routes
import com.winkit.app.ui.home.HomeScreen
import com.winkit.app.ui.mapping.ActionMappingScreen
import com.winkit.app.ui.record.RecordGestureScreen
import com.winkit.app.ui.settings.SettingsScreen
import com.winkit.app.ui.setup.PermissionsScreen
import com.winkit.app.util.PermissionHelper

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as WinkItApp
        val repository = app.repository

        val startDestination = if (PermissionHelper.allCriticalGranted(this)) {
            Routes.HOME
        } else {
            Routes.PERMISSIONS
        }

        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val navController = rememberNavController()
                    NavHost(navController = navController, startDestination = startDestination) {
                        composable(Routes.HOME) {
                            HomeScreen(
                                repository = repository,
                                onRecordGesture = { navController.navigate(Routes.RECORD) },
                                onMapActions = { id -> navController.navigate(Routes.mapping(id)) },
                                onOpenPermissions = { navController.navigate(Routes.PERMISSIONS) },
                                onOpenSettings = { navController.navigate(Routes.SETTINGS) }
                            )
                        }
                        composable(Routes.PERMISSIONS) {
                            PermissionsScreen(
                                onBack = { navController.popBackStack() },
                                onComplete = {
                                    navController.navigate(Routes.HOME) {
                                        popUpTo(Routes.PERMISSIONS) { inclusive = true }
                                    }
                                }
                            )
                        }
                        composable(Routes.RECORD) {
                            RecordGestureScreen(
                                repository = repository,
                                onBack = { navController.popBackStack() },
                                onDone = { navController.popBackStack() }
                            )
                        }
                        composable(
                            route = Routes.MAPPING,
                            arguments = listOf(navArgument("gestureId") { type = NavType.LongType })
                        ) { backStack ->
                            val gestureId = backStack.arguments?.getLong("gestureId") ?: return@composable
                            ActionMappingScreen(
                                gestureId = gestureId,
                                repository = repository,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable(Routes.SETTINGS) {
                            SettingsScreen(
                                repository = repository,
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }
}
