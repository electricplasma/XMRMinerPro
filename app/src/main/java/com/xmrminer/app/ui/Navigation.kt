package com.xmrminer.app.ui

import androidx.compose.runtime.*
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.xmrminer.app.ui.screens.DashboardScreen
import com.xmrminer.app.ui.screens.DisclaimerScreen
import com.xmrminer.app.ui.screens.SettingsScreen

sealed class Screen(val route: String) {
    object Disclaimer : Screen("disclaimer")
    object Dashboard : Screen("dashboard")
    object Settings : Screen("settings")
}

@Composable
fun MinerNavigation(
    viewModel: MiningViewModel = viewModel()
) {
    val navController = rememberNavController()
    val config by viewModel.config.collectAsState()
    
    // Determine start destination
    val startDestination = if (config.hasAcceptedDisclaimer && config.walletAddress.isNotBlank()) {
        Screen.Dashboard.route
    } else {
        Screen.Disclaimer.route
    }
    
    NavHost(
        navController = navController,
        startDestination = startDestination
    ) {
        composable(Screen.Disclaimer.route) {
            DisclaimerScreen(
                onAccept = {
                    viewModel.acceptDisclaimer()
                    navController.navigate(Screen.Settings.route) {
                        popUpTo(Screen.Disclaimer.route) { inclusive = true }
                    }
                }
            )
        }
        
        composable(Screen.Dashboard.route) {
            DashboardScreen(
                viewModel = viewModel,
                onNavigateToSettings = {
                    navController.navigate(Screen.Settings.route)
                }
            )
        }
        
        composable(Screen.Settings.route) {
            SettingsScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    if (navController.previousBackStackEntry != null) {
                        navController.popBackStack()
                    } else {
                        navController.navigate(Screen.Dashboard.route) {
                            popUpTo(Screen.Settings.route) { inclusive = true }
                        }
                    }
                }
            )
        }
    }
}
