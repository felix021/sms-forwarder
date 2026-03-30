package com.felix021.smsforwarder.ui.log

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.felix021.smsforwarder.SmsForwarderApp
import com.felix021.smsforwarder.model.SmsLogEntry
import kotlinx.coroutines.flow.Flow

class LogViewModel(application: Application) : AndroidViewModel(application) {
    private val dao = SmsForwarderApp.instance.database.smsLogDao()
    val logs: Flow<List<SmsLogEntry>> = dao.getRecentLogs()
}
