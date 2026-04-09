package com.felix021.smsforwarder.receiver

import android.content.ComponentName
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.felix021.smsforwarder.SmsForwarderApp
import com.felix021.smsforwarder.engine.SmsProcessor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class SmsNotificationListener : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        Log.i(TAG, "Notification listener connected")
    }

    override fun onListenerDisconnected() {
        Log.w(TAG, "Notification listener disconnected, requesting rebind")
        requestRebind(ComponentName(this, this::class.java))
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return

        // Only process notifications from the default SMS app
        val smsPackages = setOf("com.google.android.apps.messaging", "com.android.mms")
        if (sbn.packageName !in smsPackages) return

        val extras = sbn.notification.extras ?: return
        val title = extras.getCharSequence("android.title")?.toString() ?: return
        val text = extras.getCharSequence("android.text")?.toString() ?: return

        if (text.isBlank()) return

        Log.d(TAG, "SMS notification from $title: ${text.take(30)}...")

        val timestamp = sbn.postTime

        CoroutineScope(Dispatchers.IO).launch {
            try {
                // Ensure service is running
                SmsForwarderApp.instance.tryStartForegroundService()
                SmsProcessor.process(this@SmsNotificationListener, title, text, timestamp)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to process SMS notification: ${e.message}")
            }
        }
    }

    companion object {
        private const val TAG = "SmsNotificationLstnr"

        fun isNotificationAccessEnabled(context: Context): Boolean {
            val cn = ComponentName(context, SmsNotificationListener::class.java)
            val enabledListeners = android.provider.Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ) ?: return false
            return enabledListeners.contains(cn.flattenToString())
        }
    }
}
