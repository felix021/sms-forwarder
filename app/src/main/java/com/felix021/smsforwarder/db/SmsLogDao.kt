package com.felix021.smsforwarder.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.felix021.smsforwarder.model.PushStatus
import com.felix021.smsforwarder.model.SmsLogEntry
import kotlinx.coroutines.flow.Flow

@Dao
interface SmsLogDao {
    @Insert
    suspend fun insert(entry: SmsLogEntry): Long

    @Update
    suspend fun update(entry: SmsLogEntry)

    @Query("SELECT * FROM sms_log ORDER BY timestamp DESC LIMIT 500")
    fun getRecentLogs(): Flow<List<SmsLogEntry>>

    @Query("UPDATE sms_log SET status = :status, errorMessage = :errorMessage WHERE id = :id")
    suspend fun updateStatus(id: Long, status: PushStatus, errorMessage: String? = null)

    @Query("DELETE FROM sms_log WHERE id NOT IN (SELECT id FROM sms_log ORDER BY timestamp DESC LIMIT 500)")
    suspend fun pruneOldEntries()

    @Query("SELECT * FROM sms_log WHERE id = :id")
    suspend fun getById(id: Long): SmsLogEntry?
}
