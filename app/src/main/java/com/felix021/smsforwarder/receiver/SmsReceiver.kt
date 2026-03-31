package com.felix021.smsforwarder.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.felix021.smsforwarder.SmsForwarderApp
import com.felix021.smsforwarder.engine.SmsProcessor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION &&
            intent.action != Telephony.Sms.Intents.SMS_DELIVER_ACTION) return

        // Ensure foreground service is running — SMS_RECEIVED broadcast grants a
        // temporary exemption to start foreground services even on Android 12+.
        SmsForwarderApp.instance.tryStartForegroundService()

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        val sender = messages.firstOrNull()?.displayOriginatingAddress ?: return
        val body = messages.joinToString("") { it.displayMessageBody ?: "" }

        if (body.isBlank()) return

        val pendingResult = goAsync()
        val timestamp = messages.firstOrNull()?.timestampMillis ?: return

        CoroutineScope(Dispatchers.IO).launch {
            try {
                SmsProcessor.process(context, sender, body, timestamp)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
