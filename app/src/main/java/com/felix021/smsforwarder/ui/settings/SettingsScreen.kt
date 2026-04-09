package com.felix021.smsforwarder.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.felix021.smsforwarder.R
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun SettingsScreen(viewModel: SettingsViewModel = viewModel()) {
    val remoteUrl by viewModel.remoteUrl.collectAsState()
    val syncStatus by viewModel.syncStatus.collectAsState()
    val pendingRules by viewModel.pendingRules.collectAsState()
    val isServiceRunning by viewModel.isServiceRunning.collectAsState()
    val aggressiveEnabled by viewModel.aggressiveEnabled.collectAsState()
    val aggressiveStart by viewModel.aggressiveStart.collectAsState()
    val aggressiveEnd by viewModel.aggressiveEnd.collectAsState()
    val notificationAccessGranted by viewModel.notificationAccessGranted.collectAsState()
    val debugLog by viewModel.debugLog.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineMedium)

        // Service status card
        Card(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(stringResource(R.string.settings_service_title), style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = if (isServiceRunning) stringResource(R.string.settings_service_running) else stringResource(R.string.settings_service_stopped),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isServiceRunning) Color(0xFF4CAF50) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = isServiceRunning,
                    onCheckedChange = { viewModel.toggleService() }
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(stringResource(R.string.settings_remote_config), style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = remoteUrl,
                    onValueChange = { viewModel.updateRemoteUrl(it) },
                    label = { Text(stringResource(R.string.settings_remote_url_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = { viewModel.fetchRemoteConfig() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.settings_sync_now))
                }
                if (syncStatus.isNotEmpty()) {
                    Text(
                        text = syncStatus,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }

        // Keepalive card
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(stringResource(R.string.settings_keepalive_title), style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))

                // Aggressive mode toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.settings_keepalive_aggressive), style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = stringResource(R.string.settings_keepalive_aggressive_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = aggressiveEnabled,
                        onCheckedChange = { viewModel.toggleAggressive(it) }
                    )
                }

                if (aggressiveEnabled) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = aggressiveStart,
                            onValueChange = { viewModel.updateAggressiveStart(it) },
                            label = { Text(stringResource(R.string.settings_keepalive_start_label)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = aggressiveEnd,
                            onValueChange = { viewModel.updateAggressiveEnd(it) },
                            label = { Text(stringResource(R.string.settings_keepalive_end_label)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Notification access
                OutlinedButton(
                    onClick = { viewModel.openNotificationAccessSettings() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (notificationAccessGranted)
                            stringResource(R.string.settings_keepalive_notification_granted)
                        else
                            stringResource(R.string.settings_keepalive_notification_not_granted)
                    )
                }

                // Auto-start settings (OnePlus/OPPO only)
                if (viewModel.isOnePlusOrOppo) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { viewModel.openAutoStartSettings() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.settings_keepalive_autostart))
                    }
                }
            }
        }

        // Debug log card
        Card(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.settings_debug_log_title), style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = stringResource(R.string.settings_debug_log_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = debugLog,
                    onCheckedChange = { viewModel.toggleDebugLog(it) }
                )
            }
        }
    }
    if (pendingRules != null) {
        AlertDialog(
            onDismissRequest = { viewModel.cancelSync() },
            title = { Text(stringResource(R.string.settings_sync_confirm_title)) },
            text = {
                Column {
                    Text(
                        stringResource(R.string.settings_sync_confirm_desc, pendingRules!!.size),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    pendingRules!!.forEach { rule ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text(rule.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    stringResource(R.string.settings_sync_confirm_patterns, rule.patterns.joinToString(", ")),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    stringResource(R.string.settings_sync_confirm_webhook, "${rule.webhook.take(50)}${if (rule.webhook.length > 50) "..." else ""}"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.confirmSync() }) {
                    Text(stringResource(R.string.settings_sync_apply))
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.cancelSync() }) {
                    Text(stringResource(R.string.rules_cancel))
                }
            }
        )
    }
}
