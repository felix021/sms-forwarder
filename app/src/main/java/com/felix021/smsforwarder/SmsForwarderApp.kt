package com.felix021.smsforwarder

import android.Manifest
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import com.felix021.smsforwarder.config.ConfigManager
import com.felix021.smsforwarder.db.AppDatabase
import com.felix021.smsforwarder.engine.RuleEngine
import com.felix021.smsforwarder.service.SmsForwarderService
import com.felix021.smsforwarder.service.ServiceKeepAliveWorker
import java.io.File
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient

class SmsForwarderApp : Application() {

    lateinit var configManager: ConfigManager
        private set
    lateinit var database: AppDatabase
        private set
    val ruleEngine = RuleEngine()
    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    override fun onCreate() {
        super.onCreate()
        instance = this
        configManager = ConfigManager(File(filesDir, "config.yaml"))
        database = AppDatabase.getInstance(this)
        createNotificationChannel()
        ServiceKeepAliveWorker.schedule(this)
        tryStartForegroundService()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_description)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    fun tryStartForegroundService() {
        if (SmsForwarderService.isRunning) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECEIVE_SMS)
            != PackageManager.PERMISSION_GRANTED) return
        try {
            SmsForwarderService.start(this)
        } catch (e: Exception) {
            Log.e("SmsForwarderApp", "Failed to start foreground service: ${e.message}")
        }
    }

    companion object {
        const val CHANNEL_ID = "sms_forwarder_service"
        lateinit var instance: SmsForwarderApp
            private set
    }
}
