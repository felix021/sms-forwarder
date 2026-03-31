package com.felix021.smsforwarder.service

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.felix021.smsforwarder.SmsForwarderApp
import com.felix021.smsforwarder.engine.SmsProcessor
import java.util.concurrent.TimeUnit

class ServiceKeepAliveWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        // Restart foreground service if killed
        if (!SmsForwarderService.isRunning) {
            Log.w(TAG, "Foreground service not running, restarting")
            try {
                SmsForwarderService.start(applicationContext)
            } catch (e: Exception) {
                // On Android 12+, starting foreground services from background may throw
                // ForegroundServiceStartNotAllowedException. Log and continue with catch-up scan.
                Log.e(TAG, "Failed to restart foreground service: ${e.message}")
            }
        }

        // Catch-up scan: process any SMS missed due to deferred broadcasts
        if (ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.READ_SMS)
            == PackageManager.PERMISSION_GRANTED) {
            scanForMissedSms()
        }

        return Result.success()
    }

    private suspend fun scanForMissedSms() {
        // Only scan SMS newer than what we've already processed.
        // On fresh install (no entries), skip entirely to avoid forwarding old SMS.
        val lastProcessed = SmsForwarderApp.instance.database.receivedSmsDao().getMaxTimestamp()
            ?: return

        val cursor = applicationContext.contentResolver.query(
            Uri.parse("content://sms/inbox"),
            arrayOf("address", "body", "date"),
            "date > ?",
            arrayOf(lastProcessed.toString()),
            "date DESC LIMIT 20"
        ) ?: return

        var processed = 0
        cursor.use {
            val addrIdx = it.getColumnIndexOrThrow("address")
            val bodyIdx = it.getColumnIndexOrThrow("body")
            val dateIdx = it.getColumnIndexOrThrow("date")
            while (it.moveToNext()) {
                val sender = it.getString(addrIdx) ?: continue
                val body = it.getString(bodyIdx) ?: continue
                val timestamp = it.getLong(dateIdx)
                if (body.isBlank()) continue

                // SmsProcessor.process handles dedup — already-processed SMS are skipped
                if (SmsProcessor.process(applicationContext, sender, body, timestamp)) {
                    processed++
                }
            }
        }
        if (processed > 0) {
            Log.i(TAG, "Catch-up scan processed $processed missed SMS")
        }
    }

    companion object {
        private const val TAG = "ServiceKeepAlive"
        private const val WORK_NAME = "service_keep_alive"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<ServiceKeepAliveWorker>(
                15, TimeUnit.MINUTES
            ).build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
