package com.felix021.smsforwarder.receiver

import android.content.ComponentName
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.felix021.smsforwarder.SmsForwarderApp
import com.felix021.smsforwarder.service.CatchUpScanner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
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

        // Only react to notifications from the default SMS app
        val smsPackages = setOf("com.google.android.apps.messaging", "com.android.mms")
        if (sbn.packageName !in smsPackages) return

        Log.d(TAG, "SMS notification detected from ${sbn.packageName}, triggering catch-up scan")

        // Don't extract text from the notification — it may be truncated and would
        // match different rules than the real SMS body.  Instead, trigger a catch-up
        // scan that reads the actual SMS from the system inbox.
        CoroutineScope(Dispatchers.IO).launch {
            try {
                SmsForwarderApp.instance.tryStartForegroundService()
                // Small delay so the SMS has time to appear in content://sms/inbox
                delay(2000)
                CatchUpScanner.scan(this@SmsNotificationListener)
            } catch (e: Exception) {
                Log.e(TAG, "Catch-up scan from notification failed: ${e.message}")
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
