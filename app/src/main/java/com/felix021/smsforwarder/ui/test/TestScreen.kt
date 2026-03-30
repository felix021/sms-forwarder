package com.felix021.smsforwarder.ui.test

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.felix021.smsforwarder.R
import androidx.lifecycle.viewmodel.compose.viewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val dateFormat = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TestScreen(viewModel: TestViewModel = viewModel(), onBack: () -> Unit = {}) {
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.test_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                }
            )
        }
    ) { padding ->
        // Use single LazyColumn to avoid nested scroll crash (C1)
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Manual input fields
            item {
                OutlinedTextField(
                    value = sender,
                    onValueChange = { viewModel.updateSender(it) },
                    label = { Text(stringResource(R.string.test_sender_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                OutlinedTextField(
                    value = body,
                    onValueChange = { viewModel.updateBody(it) },
                    label = { Text(stringResource(R.string.test_body_label)) },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Action buttons
            item {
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
                        Text(if (showInbox) stringResource(R.string.test_hide_inbox) else stringResource(R.string.test_pick_inbox))
                    }
                    Button(
                        onClick = { viewModel.runTest() },
                        enabled = body.isNotBlank() && sender.isNotBlank(),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(stringResource(R.string.test_button))
                    }
                }
            }

            // Inbox messages (non-lazy Column with heightIn to avoid nested LazyColumn)
            if (showInbox && inboxMessages.isNotEmpty()) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 300.dp)
                                .verticalScroll(rememberScrollState())
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            inboxMessages.take(50).forEach { msg ->
                                InboxItem(msg) {
                                    viewModel.selectMessage(msg)
                                    showInbox = false
                                }
                            }
                        }
                    }
                }
            }

            // Test results
            if (testResults.isNotEmpty()) {
                item { HorizontalDivider() }
                item { Text(stringResource(R.string.test_results), style = MaterialTheme.typography.titleMedium) }

                items(testResults, key = { it.id }) { result ->
                    TestResultItem(
                        result = result,
                        onPush = { viewModel.pushToFeishu(result.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun InboxItem(msg: SmsMessage, onClick: () -> Unit) {
    val dateStr = dateFormat.format(Date(msg.timestamp))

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
    val matchedColor = MaterialTheme.colorScheme.primaryContainer
    val unmatchedColor = MaterialTheme.colorScheme.surfaceVariant
    val matchedTextColor = MaterialTheme.colorScheme.primary
    val errorColor = MaterialTheme.colorScheme.error

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (result.matched) matchedColor else unmatchedColor
        )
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
                    when {
                        result.isFirstMatch -> stringResource(R.string.test_will_forward)
                        result.matched -> stringResource(R.string.test_matched_skipped)
                        else -> stringResource(R.string.test_no_match)
                    },
                    color = when {
                        result.isFirstMatch -> matchedTextColor
                        result.matched -> MaterialTheme.colorScheme.tertiary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    style = MaterialTheme.typography.bodySmall
                )
                if (result.pushState == PushState.FAILED && result.errorMessage != null) {
                    Text(
                        result.errorMessage,
                        style = MaterialTheme.typography.labelSmall,
                        color = errorColor
                    )
                }
                if (result.pushState == PushState.SUCCESS) {
                    Text(
                        stringResource(R.string.test_pushed_ok),
                        style = MaterialTheme.typography.labelSmall,
                        color = matchedTextColor
                    )
                }
            }
            if (result.isFirstMatch) {
                TextButton(
                    onClick = onPush,
                    enabled = result.pushState != PushState.PUSHING
                ) {
                    Text(
                        when (result.pushState) {
                            PushState.PUSHING -> stringResource(R.string.test_pushing)
                            PushState.SUCCESS -> stringResource(R.string.test_pushed)
                            PushState.IDLE -> stringResource(R.string.test_push)
                            PushState.FAILED -> stringResource(R.string.test_retry)
                        }
                    )
                }
            }
        }
    }
}
