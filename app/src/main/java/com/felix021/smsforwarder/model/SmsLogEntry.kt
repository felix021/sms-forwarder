package com.felix021.smsforwarder.model

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class PushStatus {
    PENDING, SUCCESS, FAILED, NO_MATCH
}

@Entity(tableName = "sms_log")
data class SmsLogEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sender: String,
    val body: String,
    val matchedRule: String,
    val webhookUrl: String,
    val status: PushStatus = PushStatus.PENDING,
    val timestamp: Long = System.currentTimeMillis(),
    val processedAt: Long = System.currentTimeMillis(),
    val errorMessage: String? = null
)
