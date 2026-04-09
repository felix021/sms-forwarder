package com.felix021.smsforwarder.ui.log

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import com.felix021.smsforwarder.R
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.felix021.smsforwarder.model.PushStatus
import com.felix021.smsforwarder.model.SmsLogEntry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LogScreen(viewModel: LogViewModel = viewModel()) {
    val logs by viewModel.logs.collectAsState(initial = emptyList())

    if (logs.isEmpty()) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(stringResource(R.string.log_empty), style = MaterialTheme.typography.bodyLarge)
        }
    } else {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(logs, key = { it.id }) { entry ->
                LogItem(entry)
            }
        }
    }
}

@Composable
private fun LogItem(entry: SmsLogEntry) {
    val statusColor = when (entry.status) {
        PushStatus.SUCCESS -> Color(0xFF4CAF50)
        PushStatus.FAILED -> Color(0xFFF44336)
        PushStatus.PENDING -> Color(0xFFFF9800)
        PushStatus.NO_MATCH -> Color(0xFF9E9E9E)
    }
    val timeFmt = SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault())
    val receivedStr = timeFmt.format(Date(entry.timestamp))
    val processedStr = timeFmt.format(Date(entry.processedAt))
    val delaySec = (entry.processedAt - entry.timestamp) / 1000
    val timeDisplay = if (delaySec > 5) "$receivedStr → $processedStr (+${delaySec}s)" else receivedStr

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = entry.sender,
                    style = MaterialTheme.typography.titleSmall
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = entry.status.name,
                        color = statusColor,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
            Text(
                text = entry.body,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (entry.matchedRule.isNotEmpty()) stringResource(R.string.log_rule_prefix, entry.matchedRule) else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = timeDisplay,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (entry.errorMessage != null) {
                Text(
                    text = entry.errorMessage,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFF44336),
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
    }
}
