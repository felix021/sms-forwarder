package com.felix021.smsforwarder.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.felix021.smsforwarder.SmsForwarderApp
import com.felix021.smsforwarder.model.PushStatus
import com.felix021.smsforwarder.model.ReceivedSms
import com.felix021.smsforwarder.model.SmsLogEntry
import com.felix021.smsforwarder.push.FeishuPusher
import com.felix021.smsforwarder.push.PushRetryWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        val sender = messages.firstOrNull()?.displayOriginatingAddress ?: return
        val body = messages.joinToString("") { it.displayMessageBody ?: "" }

        if (body.isBlank()) return

        val app = SmsForwarderApp.instance
        val pendingResult = goAsync()
        val timestamp = System.currentTimeMillis()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                // Always log received SMS
                val receivedSmsDao = app.database.receivedSmsDao()
                receivedSmsDao.insert(ReceivedSms(sender = sender, body = body, timestamp = timestamp))
                receivedSmsDao.pruneOld()

                // Evaluate rules and forward matches
                val config = app.configManager.load()
                val matchedRules = app.ruleEngine.evaluate(config.rules, body)

                if (matchedRules.isNotEmpty()) {
                    val dao = app.database.smsLogDao()
                    val pusher = FeishuPusher(app.httpClient)

                    for (rule in matchedRules) {
                        val logEntry = SmsLogEntry(
                            sender = sender,
                            body = body,
                            matchedRule = rule.name,
                            webhookUrl = rule.webhook,
                            status = PushStatus.PENDING,
                            timestamp = timestamp
                        )
                        val logId = dao.insert(logEntry)

                        val result = pusher.push(rule.webhook, sender, body, rule.name, timestamp)
                        if (result.isSuccess) {
                            dao.updateStatus(logId, PushStatus.SUCCESS)
                        } else {
                            PushRetryWorker.enqueue(
                                context = context,
                                logId = logId,
                                webhookUrl = rule.webhook,
                                sender = sender,
                                body = body,
                                ruleName = rule.name,
                                timestamp = timestamp
                            )
                        }
                    }
                    dao.pruneOldEntries()
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
