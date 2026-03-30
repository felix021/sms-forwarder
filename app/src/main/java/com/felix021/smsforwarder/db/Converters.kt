package com.felix021.smsforwarder.db

import androidx.room.TypeConverter
import com.felix021.smsforwarder.model.PushStatus

class Converters {
    @TypeConverter
    fun fromPushStatus(status: PushStatus): String = status.name

    @TypeConverter
    fun toPushStatus(value: String): PushStatus = PushStatus.valueOf(value)
}
