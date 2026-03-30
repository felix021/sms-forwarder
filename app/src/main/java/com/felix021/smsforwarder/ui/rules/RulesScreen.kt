package com.felix021.smsforwarder.ui.rules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.felix021.smsforwarder.R
import androidx.lifecycle.viewmodel.compose.viewModel
import com.felix021.smsforwarder.model.ForwardRule

@Composable
fun RulesScreen(viewModel: RulesViewModel = viewModel(), onNavigateToTest: () -> Unit = {}, onExportConfig: () -> Unit = {}) {
    val rules by viewModel.rules.collectAsState()
    var showDialog by remember { mutableStateOf(false) }
    var editIndex by remember { mutableStateOf<Int?>(null) }
    var editRule by remember { mutableStateOf(ForwardRule()) }

    Scaffold(
        floatingActionButton = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FloatingActionButton(onClick = onNavigateToTest) {
                    Icon(Icons.Default.PlayArrow, contentDescription = stringResource(R.string.rules_test))
                }
                FloatingActionButton(onClick = onExportConfig) {
                    Icon(Icons.Default.Share, contentDescription = stringResource(R.string.rules_export))
                }
                FloatingActionButton(onClick = {
                    editIndex = null
                    editRule = ForwardRule()
                    showDialog = true
                }) {
                    Icon(Icons.Default.Add, contentDescription = stringResource(R.string.rules_add))
                }
            }
        }
    ) { padding ->
        if (rules.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(stringResource(R.string.rules_no_rules), style = MaterialTheme.typography.bodyLarge)
                Text(stringResource(R.string.rules_tap_add), style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(rules) { index, rule ->
                    RuleItem(
                        rule = rule,
                        onToggle = { viewModel.toggleRule(index) },
                        onEdit = {
                            editIndex = index
                            editRule = rule
                            showDialog = true
                        },
                        onDelete = { viewModel.deleteRule(index) }
                    )
                }
            }
        }
    }

    if (showDialog) {
        RuleEditDialog(
            rule = editRule,
            onDismiss = { showDialog = false },
            onSave = { rule ->
                viewModel.saveRule(editIndex, rule)
                showDialog = false
            }
        )
    }
}

@Composable
private fun RuleItem(
    rule: ForwardRule,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        onClick = onEdit
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = rule.name, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = stringResource(R.string.rules_pattern_count, rule.patterns.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = rule.enabled, onCheckedChange = { onToggle() })
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.rules_delete))
            }
        }
    }
}

@Composable
private fun RuleEditDialog(
    rule: ForwardRule,
    onDismiss: () -> Unit,
    onSave: (ForwardRule) -> Unit
) {
    var name by remember { mutableStateOf(rule.name) }
    var patterns by remember { mutableStateOf(rule.patterns.joinToString("\n")) }
    var webhook by remember { mutableStateOf(rule.webhook) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (rule.name.isEmpty()) stringResource(R.string.rules_add) else stringResource(R.string.rules_edit)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.rules_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = patterns,
                    onValueChange = { patterns = it },
                    label = { Text(stringResource(R.string.rules_patterns_label)) },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = webhook,
                    onValueChange = { webhook = it },
                    label = { Text(stringResource(R.string.rules_webhook_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        ForwardRule(
                            name = name.trim(),
                            patterns = patterns.lines().map { it.trim() }.filter { it.isNotEmpty() },
                            webhook = webhook.trim(),
                            enabled = rule.enabled
                        )
                    )
                },
                enabled = name.isNotBlank() && patterns.isNotBlank() && webhook.isNotBlank()
            ) {
                Text(stringResource(R.string.rules_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.rules_cancel)) }
        }
    )
}
