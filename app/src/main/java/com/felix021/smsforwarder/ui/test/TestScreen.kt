package com.felix021.smsforwarder.ui.test

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TestScreen(viewModel: TestViewModel = viewModel()) {
    val sender by viewModel.sender.collectAsState()
    val body by viewModel.body.collectAsState()
    val testResults by viewModel.testResults.collectAsState()
    val inboxMessages by viewModel.inboxMessages.collectAsState()
    val hasPermission by viewModel.hasReadSmsPermission.collectAsState()
    var showInbox by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.loadInbox()
            showInbox = true
        }
    }

    LaunchedEffect(Unit) {
        viewModel.checkPermission()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Test Rules", style = MaterialTheme.typography.headlineMedium)

        // Manual input
        OutlinedTextField(
            value = sender,
            onValueChange = { viewModel.updateSender(it) },
            label = { Text("Sender") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = body,
            onValueChange = { viewModel.updateBody(it) },
            label = { Text("Message Body") },
            minLines = 3,
            maxLines = 5,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    if (hasPermission) {
                        viewModel.loadInbox()
                        showInbox = !showInbox
                    } else {
                        permissionLauncher.launch(Manifest.permission.READ_SMS)
                    }
                },
                modifier = Modifier.weight(1f)
            ) {
                Text(if (showInbox) "Hide Inbox" else "Pick from Inbox")
            }
            Button(
                onClick = { viewModel.runTest() },
                enabled = body.isNotBlank(),
                modifier = Modifier.weight(1f)
            ) {
                Text("Test")
            }
        }

        // Inbox messages
        if (showInbox && inboxMessages.isNotEmpty()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 250.dp)
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(inboxMessages) { msg ->
                        InboxItem(msg) {
                            viewModel.selectMessage(msg)
                            showInbox = false
                        }
                    }
                }
            }
        }

        // Test results
        if (testResults.isNotEmpty()) {
            HorizontalDivider()
            Text("Results", style = MaterialTheme.typography.titleMedium)

            testResults.forEach { result ->
                TestResultItem(
                    result = result,
                    onPush = { viewModel.pushToFeishu(result.rule.name) }
                )
            }
        }
    }
}

@Composable
private fun InboxItem(msg: SmsMessage, onClick: () -> Unit) {
    val dateStr = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())
        .format(Date(msg.timestamp))

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(msg.sender, style = MaterialTheme.typography.labelMedium)
                Text(dateStr, style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                msg.body,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TestResultItem(result: RuleTestResult, onPush: () -> Unit) {
    val bgColor = if (result.matched) Color(0x1A4CAF50) else Color(0x0A000000)
    val statusColor = if (result.matched) Color(0xFF4CAF50) else MaterialTheme.colorScheme.onSurfaceVariant

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = bgColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(result.rule.name, style = MaterialTheme.typography.titleSmall)
                Text(
                    if (result.matched) "Matched" else "No match",
                    color = statusColor,
                    style = MaterialTheme.typography.bodySmall
                )
                if (result.pushStatus.isNotEmpty() && result.pushStatus != "pushing") {
                    Text(
                        result.pushStatus,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (result.pushStatus == "success") Color(0xFF4CAF50) else Color(0xFFF44336)
                    )
                }
            }
            if (result.matched) {
                TextButton(
                    onClick = onPush,
                    enabled = result.pushStatus != "pushing"
                ) {
                    Text(
                        when (result.pushStatus) {
                            "pushing" -> "Pushing..."
                            "success" -> "Pushed!"
                            "" -> "Push"
                            else -> "Retry"
                        }
                    )
                }
            }
        }
    }
}
