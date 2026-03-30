package com.felix021.smsforwarder.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "received_sms")
data class ReceivedSms(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sender: String,
    val body: String,
    val timestamp: Long = System.currentTimeMillis()
)
