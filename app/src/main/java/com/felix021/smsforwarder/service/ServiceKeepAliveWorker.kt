package com.felix021.smsforwarder.service

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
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
            CatchUpScanner.scan(applicationContext)
        }

        return Result.success()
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
