package com.felix021.smsforwarder.service

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Log
import androidx.core.content.ContextCompat
import com.felix021.smsforwarder.SmsForwarderApp
import com.felix021.smsforwarder.engine.SmsProcessor

object CatchUpScanner {

    private const val TAG = "CatchUpScanner"

    suspend fun scan(context: Context) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS)
            != PackageManager.PERMISSION_GRANTED) return

        val lastProcessed = SmsForwarderApp.instance.database.receivedSmsDao().getMaxTimestamp()
            ?: return

        val cursor = context.contentResolver.query(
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

                if (SmsProcessor.process(context, sender, body, timestamp)) {
                    processed++
                }
            }
        }
        if (processed > 0) {
            Log.i(TAG, "Catch-up scan processed $processed missed SMS")
        }
    }
}
