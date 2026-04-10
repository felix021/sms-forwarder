package com.felix021.smsforwarder.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import com.felix021.smsforwarder.MainActivity
import com.felix021.smsforwarder.R
import com.felix021.smsforwarder.SmsForwarderApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar

class SmsForwarderService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var mediaPlayer: MediaPlayer? = null
    private var isAggressiveMode = false
    private val coroutineScope = CoroutineScope(Dispatchers.IO)

    private val scheduleCheckRunnable = object : Runnable {
        override fun run() {
            val wasAggressive = isAggressiveMode
            isAggressiveMode = isInAggressiveHours()
            if (wasAggressive != isAggressiveMode) {
                Log.i(TAG, "Aggressive mode changed to $isAggressiveMode")
                updateAudioState()
            }
            handler.postDelayed(this, 60_000) // check every minute
        }
    }

    private val catchUpRunnable = object : Runnable {
        override fun run() {
            Log.d(TAG, "Running in-service catch-up scan")
            coroutineScope.launch {
                try {
                    CatchUpScanner.scan(this@SmsForwarderService)
                } catch (e: Exception) {
                    Log.e(TAG, "Catch-up scan failed: ${e.message}")
                }
            }
            val interval = if (isAggressiveMode) 5 * 60_000L else 15 * 60_000L
            handler.postDelayed(this, interval)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        isRunning = true
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
        stopSilentAudio()
        isRunning = false
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = createNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        // Start scheduling
        isAggressiveMode = isInAggressiveHours()
        updateAudioState()
        handler.removeCallbacksAndMessages(null)
        handler.post(scheduleCheckRunnable)
        // First catch-up scan runs quickly (30s) to pick up any SMS missed during startup;
        // subsequent scans use the normal interval.
        handler.postDelayed(catchUpRunnable, 30_000L)

        return START_STICKY
    }

    private fun isInAggressiveHours(): Boolean {
        val config = SmsForwarderApp.instance.configManager.load().keepalive ?: return false
        val start = parseHourMinute(config.aggressiveStart) ?: return false
        val end = parseHourMinute(config.aggressiveEnd) ?: return false

        val now = Calendar.getInstance()
        val currentMinutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        return currentMinutes in start..end
    }

    private fun parseHourMinute(time: String): Int? {
        val parts = time.split(":")
        if (parts.size != 2) return null
        val hour = parts[0].toIntOrNull() ?: return null
        val minute = parts[1].toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return hour * 60 + minute
    }

    private fun updateAudioState() {
        if (isAggressiveMode) {
            startSilentAudio()
        } else {
            stopSilentAudio()
        }
    }

    private fun startSilentAudio() {
        if (mediaPlayer != null) return
        try {
            val mp = MediaPlayer.create(this, R.raw.silence)
            if (mp == null) {
                Log.e(TAG, "Failed to create MediaPlayer for silent audio")
                return
            }
            mp.isLooping = true
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION_SIGNALLING)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            mp.start()
            mediaPlayer = mp
            Log.i(TAG, "Silent audio started (aggressive mode)")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start silent audio: ${e.message}")
        }
    }

    private fun stopSilentAudio() {
        mediaPlayer?.let {
            try {
                it.stop()
                it.release()
            } catch (e: Exception) {
                Log.w(TAG, "Error stopping silent audio: ${e.message}")
            }
        }
        mediaPlayer = null
    }

    private fun createNotification(): Notification {
        val pendingIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, SmsForwarderApp.CHANNEL_ID)
            .setContentTitle(getString(R.string.service_notification_title))
            .setContentText(getString(R.string.service_notification_text))
            .setSmallIcon(R.drawable.ic_notification)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }

    companion object {
        private const val TAG = "SmsForwarderService"
        const val NOTIFICATION_ID = 1
        var isRunning: Boolean = false
            private set

        fun start(context: Context) {
            val intent = Intent(context, SmsForwarderService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, SmsForwarderService::class.java))
        }
    }
}
