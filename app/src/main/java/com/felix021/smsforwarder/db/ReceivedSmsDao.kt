package com.felix021.smsforwarder.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.felix021.smsforwarder.model.ReceivedSms

@Dao
interface ReceivedSmsDao {
    @Insert
    suspend fun insert(sms: ReceivedSms): Long

    @Query("SELECT * FROM received_sms ORDER BY timestamp DESC LIMIT 100")
    suspend fun getRecent(): List<ReceivedSms>

    @Query("DELETE FROM received_sms WHERE id NOT IN (SELECT id FROM received_sms ORDER BY timestamp DESC LIMIT 100)")
    suspend fun pruneOld()

    @Query("SELECT COUNT(*) FROM received_sms WHERE sender = :sender AND body = :body AND timestamp BETWEEN :minTime AND :maxTime")
    suspend fun countByWindow(sender: String, body: String, minTime: Long, maxTime: Long): Int

    @Query("SELECT MAX(timestamp) FROM received_sms")
    suspend fun getMaxTimestamp(): Long?
}
