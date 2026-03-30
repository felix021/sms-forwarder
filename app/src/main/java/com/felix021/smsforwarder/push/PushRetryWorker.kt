package com.felix021.smsforwarder.push

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.felix021.smsforwarder.SmsForwarderApp
import com.felix021.smsforwarder.db.AppDatabase
import com.felix021.smsforwarder.model.PushStatus
import java.util.concurrent.TimeUnit

class PushRetryWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val logId = inputData.getLong(KEY_LOG_ID, -1)
        val webhookUrl = inputData.getString(KEY_WEBHOOK_URL) ?: return Result.failure()
        val sender = inputData.getString(KEY_SENDER) ?: return Result.failure()
        val body = inputData.getString(KEY_BODY) ?: return Result.failure()
        val ruleName = inputData.getString(KEY_RULE_NAME) ?: return Result.failure()
        val timestamp = inputData.getLong(KEY_TIMESTAMP, System.currentTimeMillis())

        val dao = AppDatabase.getInstance(applicationContext).smsLogDao()
        val pusher = FeishuPusher(SmsForwarderApp.instance.httpClient)

        val result = pusher.push(webhookUrl, sender, body, ruleName, timestamp)

        return if (result.isSuccess) {
            if (logId > 0) dao.updateStatus(logId, PushStatus.SUCCESS)
            Result.success()
        } else {
            if (runAttemptCount >= MAX_RETRIES - 1) {
                if (logId > 0) dao.updateStatus(logId, PushStatus.FAILED, result.exceptionOrNull()?.message)
                Result.failure()
            } else {
                Result.retry()
            }
        }
    }

    companion object {
        const val KEY_LOG_ID = "log_id"
        const val KEY_WEBHOOK_URL = "webhook_url"
        const val KEY_SENDER = "sender"
        const val KEY_BODY = "body"
        const val KEY_RULE_NAME = "rule_name"
        const val KEY_TIMESTAMP = "timestamp"
        const val MAX_RETRIES = 3

        fun enqueue(context: Context, logId: Long, webhookUrl: String, sender: String, body: String, ruleName: String, timestamp: Long) {
            val data = Data.Builder()
                .putLong(KEY_LOG_ID, logId)
                .putString(KEY_WEBHOOK_URL, webhookUrl)
                .putString(KEY_SENDER, sender)
                .putString(KEY_BODY, body)
                .putString(KEY_RULE_NAME, ruleName)
                .putLong(KEY_TIMESTAMP, timestamp)
                .build()

            val request = OneTimeWorkRequestBuilder<PushRetryWorker>()
                .setInputData(data)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()

            WorkManager.getInstance(context).enqueue(request)
        }
    }
}
