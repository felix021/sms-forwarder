package com.felix021.smsforwarder.engine

import android.content.Context
import com.felix021.smsforwarder.SmsForwarderApp
import com.felix021.smsforwarder.model.PushStatus
import com.felix021.smsforwarder.model.ReceivedSms
import com.felix021.smsforwarder.model.SmsLogEntry
import com.felix021.smsforwarder.push.FeishuPusher
import com.felix021.smsforwarder.push.PushRetryWorker

/**
 * Shared SMS processing logic used by both SmsReceiver (broadcast) and
 * ServiceKeepAliveWorker (periodic catch-up scan).
 */
object SmsProcessor {

    /**
     * Process a single SMS: dedup, store, evaluate rules, and forward.
     * Returns true if the SMS was new and processed, false if duplicate.
     */
    suspend fun process(context: Context, sender: String, body: String, timestamp: Long): Boolean {
        val app = SmsForwarderApp.instance

        // Deduplicate: skip if same sender+body exists within ±5 minutes.
        // Time window handles differences between System.currentTimeMillis() (broadcast path)
        // and content://sms date column (catch-up scan path) for the same SMS.
        val receivedSmsDao = app.database.receivedSmsDao()
        val window = 5 * 60 * 1000L // 5 minutes
        if (receivedSmsDao.countByWindow(sender, body, timestamp - window, timestamp + window) > 0) {
            return false
        }

        // Store received SMS
        receivedSmsDao.insert(ReceivedSms(sender = sender, body = body, timestamp = timestamp))
        receivedSmsDao.pruneOld()

        // Evaluate rules and forward matches
        val config = app.configManager.load()
        val matchedRules = app.ruleEngine.evaluate(config.rules, body)

        if (matchedRules.isNotEmpty()) {
            val dao = app.database.smsLogDao()
            val pusher = FeishuPusher(app.httpClient)
            val rule = matchedRules.first()

            val logEntry = SmsLogEntry(
                sender = sender,
                body = body,
                matchedRule = rule.name,
                webhookUrl = rule.webhook,
                status = PushStatus.PENDING,
                timestamp = timestamp,
                processedAt = System.currentTimeMillis()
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
            dao.pruneOldEntries()
        } else if (config.debugLog) {
            // Debug mode: log unmatched SMS
            app.database.smsLogDao().insert(
                SmsLogEntry(
                    sender = sender,
                    body = body,
                    matchedRule = "",
                    webhookUrl = "",
                    status = PushStatus.NO_MATCH,
                    timestamp = timestamp,
                    processedAt = System.currentTimeMillis()
                )
            )
        }

        return true
    }
}
