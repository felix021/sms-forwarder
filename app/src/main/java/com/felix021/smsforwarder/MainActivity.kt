package com.felix021.smsforwarder

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.felix021.smsforwarder.service.SmsForwarderService
import com.felix021.smsforwarder.ui.navigation.AppNavigation
import com.felix021.smsforwarder.ui.navigation.Routes

class MainActivity : ComponentActivity() {

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions.all { it.value }) {
            startForwarderService()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestPermissions()
        requestBatteryOptimizationExemption()

        setContent {
            MaterialTheme {
                val navController = rememberNavController()
                val currentBackStack by navController.currentBackStackEntryAsState()
                val currentRoute = currentBackStack?.destination?.route ?: Routes.LOG

                Scaffold(
                    bottomBar = {
                        NavigationBar {
                            NavigationBarItem(
                                selected = currentRoute == Routes.LOG,
                                onClick = {
                                    navController.navigate(Routes.LOG) {
                                        popUpTo(Routes.LOG) { inclusive = true }
                                    }
                                },
                                icon = { Icon(Icons.Default.Email, contentDescription = stringResource(R.string.nav_log)) },
                                label = { Text(stringResource(R.string.nav_log)) }
                            )
                            NavigationBarItem(
                                selected = currentRoute == Routes.RULES,
                                onClick = {
                                    navController.navigate(Routes.RULES) {
                                        popUpTo(Routes.LOG)
                                    }
                                },
                                icon = { Icon(Icons.Default.List, contentDescription = stringResource(R.string.nav_rules)) },
                                label = { Text(stringResource(R.string.nav_rules)) }
                            )
                            NavigationBarItem(
                                selected = currentRoute == Routes.SETTINGS,
                                onClick = {
                                    navController.navigate(Routes.SETTINGS) {
                                        popUpTo(Routes.LOG)
                                    }
                                },
                                icon = { Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.nav_settings)) },
                                label = { Text(stringResource(R.string.nav_settings)) }
                            )
                            NavigationBarItem(
                                selected = currentRoute == Routes.DOC,
                                onClick = {
                                    navController.navigate(Routes.DOC) {
                                        popUpTo(Routes.LOG)
                                    }
                                },
                                icon = { Icon(Icons.Default.Info, contentDescription = stringResource(R.string.nav_doc)) },
                                label = { Text(stringResource(R.string.nav_doc)) }
                            )
                        }
                    }
                ) { paddingValues ->
                    AppNavigation(
                        navController = navController,
                        modifier = Modifier.padding(paddingValues)
                    )
                }
            }
        }
    }

    private fun requestPermissions() {
        val permissions = mutableListOf(Manifest.permission.RECEIVE_SMS, Manifest.permission.READ_SMS)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        val needed = permissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }

        if (needed.isEmpty()) {
            startForwarderService()
        } else {
            permissionLauncher.launch(needed.toTypedArray())
        }
    }

    private fun startForwarderService() {
        SmsForwarderService.start(this)
    }

    private fun requestBatteryOptimizationExemption() {
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        if (pm.isIgnoringBatteryOptimizations(packageName)) return

        val prefs = getSharedPreferences("battery_opt", MODE_PRIVATE)
        if (prefs.getBoolean("prompted", false)) return

        prefs.edit().putBoolean("prompted", true).apply()
        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:$packageName")
        }
        startActivity(intent)
    }
}
