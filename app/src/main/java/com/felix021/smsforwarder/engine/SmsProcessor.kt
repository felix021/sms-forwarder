package com.felix021.smsforwarder.engine

import android.content.Context
import com.felix021.smsforwarder.SmsForwarderApp
import com.felix021.smsforwarder.model.PushStatus
import com.felix021.smsforwarder.model.ReceivedSms
import com.felix021.smsforwarder.model.SmsLogEntry
import com.felix021.smsforwarder.push.FeishuPusher
import com.felix021.smsforwarder.push.PushRetryWorker
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Shared SMS processing logic used by both SmsReceiver (broadcast) and
 * ServiceKeepAliveWorker (periodic catch-up scan).
 */
object SmsProcessor {

    /** Serialize dedup-check + insert to prevent race between concurrent paths. */
    private val dedupLock = Mutex()

    /**
     * Process a single SMS: dedup, store, evaluate rules, and forward.
     * Returns true if the SMS was new and processed, false if duplicate.
     */
    suspend fun process(context: Context, sender: String, body: String, timestamp: Long): Boolean {
        val app = SmsForwarderApp.instance

        // Atomic dedup check + insert under lock to prevent race conditions
        // between SmsReceiver, SmsNotificationListener, and CatchUpScanner.
        val isNew = dedupLock.withLock {
            val receivedSmsDao = app.database.receivedSmsDao()
            val window = 5 * 60 * 1000L // 5 minutes
            if (receivedSmsDao.countByWindow(sender, body, timestamp - window, timestamp + window) > 0) {
                false
            } else {
                receivedSmsDao.insert(ReceivedSms(sender = sender, body = body, timestamp = timestamp))
                receivedSmsDao.pruneOld()
                true
            }
        }
        if (!isNew) return false

        // Evaluate rules — first match wins (rules evaluated in config order)
        val config = app.configManager.load()
        val rule = app.ruleEngine.evaluateFirst(config.rules, body)

        if (rule != null) {
            val dao = app.database.smsLogDao()
            val pusher = FeishuPusher(app.httpClient)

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
