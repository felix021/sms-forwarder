package com.felix021.smsforwarder.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.felix021.smsforwarder.ui.log.LogScreen
import com.felix021.smsforwarder.ui.rules.RulesScreen
import com.felix021.smsforwarder.ui.settings.InstructionsScreen
import com.felix021.smsforwarder.ui.settings.SettingsScreen
import com.felix021.smsforwarder.ui.test.TestScreen

object Routes {
    const val LOG = "log"
    const val RULES = "rules"
    const val SETTINGS = "settings"
    const val TEST = "test"
    const val INSTRUCTIONS = "instructions"
}

@Composable
fun AppNavigation(navController: NavHostController, modifier: Modifier = Modifier) {
    NavHost(navController = navController, startDestination = Routes.LOG, modifier = modifier) {
        composable(Routes.LOG) { LogScreen() }
        composable(Routes.RULES) { RulesScreen(onNavigateToTest = { navController.navigate(Routes.TEST) }) }
        composable(Routes.SETTINGS) { SettingsScreen(onNavigateToInstructions = { navController.navigate(Routes.INSTRUCTIONS) }) }
        composable(Routes.TEST) { TestScreen(onBack = { navController.popBackStack() }) }
        composable(Routes.INSTRUCTIONS) { InstructionsScreen(onBack = { navController.popBackStack() }) }
    }
}
