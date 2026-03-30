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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.SmallFloatingActionButton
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.felix021.smsforwarder.model.ForwardRule

@Composable
fun RulesScreen(viewModel: RulesViewModel = viewModel(), onNavigateToTest: () -> Unit = {}) {
    val rules by viewModel.rules.collectAsState()
    var showDialog by remember { mutableStateOf(false) }
    var editIndex by remember { mutableStateOf<Int?>(null) }
    var editRule by remember { mutableStateOf(ForwardRule()) }

    Scaffold(
        floatingActionButton = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.End
            ) {
                SmallFloatingActionButton(onClick = {
                    editIndex = null
                    editRule = ForwardRule()
                    showDialog = true
                }) {
                    Icon(Icons.Default.Add, contentDescription = "Add Rule")
                }
                FloatingActionButton(onClick = onNavigateToTest) {
                    Icon(Icons.Default.PlayArrow, contentDescription = "Test Rules")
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
                Text("No rules configured", style = MaterialTheme.typography.bodyLarge)
                Text("Tap + to add a rule", style = MaterialTheme.typography.bodyMedium)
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
                    text = "${rule.patterns.size} pattern(s)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = rule.enabled, onCheckedChange = { onToggle() })
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete")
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
        title = { Text(if (rule.name.isEmpty()) "Add Rule" else "Edit Rule") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Rule Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = patterns,
                    onValueChange = { patterns = it },
                    label = { Text("Patterns (one per line)") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = webhook,
                    onValueChange = { webhook = it },
                    label = { Text("Webhook URL") },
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
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
