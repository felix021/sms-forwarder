package com.felix021.smsforwarder.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.felix021.smsforwarder.ui.doc.DocScreen
import com.felix021.smsforwarder.ui.log.LogScreen
import com.felix021.smsforwarder.ui.rules.RulesScreen
import com.felix021.smsforwarder.ui.settings.SettingsScreen
import com.felix021.smsforwarder.ui.test.TestScreen

object Routes {
    const val LOG = "log"
    const val RULES = "rules"
    const val SETTINGS = "settings"
    const val TEST = "test"
    const val DOC = "doc"
}

@Composable
fun AppNavigation(navController: NavHostController, modifier: Modifier = Modifier) {
    NavHost(navController = navController, startDestination = Routes.LOG, modifier = modifier) {
        composable(Routes.LOG) { LogScreen() }
        composable(Routes.RULES) {
            val context = LocalContext.current
            RulesScreen(
                onNavigateToTest = { navController.navigate(Routes.TEST) },
                onExportConfig = {
                    val app = com.felix021.smsforwarder.SmsForwarderApp.instance
                    val config = app.configManager.load()
                    val yaml = buildString {
                        appendLine("rules:")
                        config.rules.forEach { rule ->
                            appendLine("  - name: \"${rule.name}\"")
                            appendLine("    patterns:")
                            rule.patterns.forEach { p -> appendLine("      - \"$p\"") }
                            appendLine("    webhook: \"${rule.webhook}\"")
                            appendLine("    enabled: ${rule.enabled}")
                        }
                        if (config.remoteConfigUrl.isNotEmpty()) {
                            appendLine("remote_config_url: \"${config.remoteConfigUrl}\"")
                        }
                    }
                    val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(android.content.Intent.EXTRA_TEXT, yaml)
                        putExtra(android.content.Intent.EXTRA_SUBJECT, "SMS Forwarder Config")
                    }
                    context.startActivity(android.content.Intent.createChooser(intent, null))
                }
            )
        }
        composable(Routes.SETTINGS) { SettingsScreen() }
        composable(Routes.TEST) { TestScreen(onBack = { navController.popBackStack() }) }
        composable(Routes.DOC) { DocScreen() }
    }
}
