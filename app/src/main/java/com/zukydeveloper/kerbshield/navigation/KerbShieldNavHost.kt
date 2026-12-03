package com.zukydeveloper.kerbshield.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.zukydeveloper.kerbshield.ui.home.HomeScreen
import com.zukydeveloper.kerbshield.ui.rules.RuleSetupScreen
import com.zukydeveloper.kerbshield.ui.session.ActiveSessionScreen

@Composable
fun KerbShieldNavHost(
    navController: NavHostController = rememberNavController(),
) {
    NavHost(navController = navController, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            HomeScreen(
                onCheckRules = { navController.navigate(Routes.RULES) },
                onOpenActiveSession = {
                    navController.navigate(Routes.ACTIVE_SESSION) { launchSingleTop = true }
                },
            )
        }
        composable(Routes.RULES) {
            RuleSetupScreen(
                onBack = { navController.popBackStack() },
                onSaved = {
                    navController.popBackStack(Routes.HOME, inclusive = false)
                },
            )
        }
        composable(Routes.ACTIVE_SESSION) {
            ActiveSessionScreen(
                onNavigateHome = {
                    navController.popBackStack(Routes.HOME, inclusive = false)
                },
            )
        }
    }
}
