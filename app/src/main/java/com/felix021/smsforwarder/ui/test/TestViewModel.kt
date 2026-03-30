package com.felix021.smsforwarder.ui.test

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.felix021.smsforwarder.SmsForwarderApp
import com.felix021.smsforwarder.model.ForwardRule
import com.felix021.smsforwarder.push.FeishuPusher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class SmsMessage(
    val id: Long,
    val sender: String,
    val body: String,
    val timestamp: Long
)

enum class PushState { IDLE, PUSHING, SUCCESS, FAILED }

data class RuleTestResult(
    val id: Int,
    val rule: ForwardRule,
    val matched: Boolean,
    val isFirstMatch: Boolean = false,
    val pushState: PushState = PushState.IDLE,
    val errorMessage: String? = null
)

class TestViewModel(application: Application) : AndroidViewModel(application) {

    private val app = SmsForwarderApp.instance
    private var nextResultId = 0

    private val _inboxMessages = MutableStateFlow<List<SmsMessage>>(emptyList())
    val inboxMessages: StateFlow<List<SmsMessage>> = _inboxMessages.asStateFlow()

    private val _testResults = MutableStateFlow<List<RuleTestResult>>(emptyList())
    val testResults: StateFlow<List<RuleTestResult>> = _testResults.asStateFlow()

    private val _sender = MutableStateFlow("")
    val sender: StateFlow<String> = _sender.asStateFlow()

    private val _body = MutableStateFlow("")
    val body: StateFlow<String> = _body.asStateFlow()

    private val _hasReadSmsPermission = MutableStateFlow(false)
    val hasReadSmsPermission: StateFlow<Boolean> = _hasReadSmsPermission.asStateFlow()

    fun checkPermission() {
        _hasReadSmsPermission.value = ContextCompat.checkSelfPermission(
            getApplication(), Manifest.permission.READ_SMS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun updateSender(value: String) { _sender.value = value }
    fun updateBody(value: String) { _body.value = value }

    fun selectMessage(msg: SmsMessage) {
        _sender.value = msg.sender
        _body.value = msg.body
    }

    fun loadInbox() {
        checkPermission()

        viewModelScope.launch(Dispatchers.IO) {
            val messages = mutableListOf<SmsMessage>()

            // Load from app's own received SMS log (captures verification codes the OS hides)
            val receivedDao = app.database.receivedSmsDao()
            val received = receivedDao.getRecent()
            var id = 0L
            received.forEach {
                messages.add(SmsMessage(id = id++, sender = it.sender, body = it.body, timestamp = it.timestamp))
            }

            // Also load from system SMS if permission granted (use content://sms for ALL categories)
            if (_hasReadSmsPermission.value) {
                val existingKeys = messages.map { "${it.sender}|${it.body}|${it.timestamp}" }.toSet()
                val context = getApplication<Application>()
                val cursor = context.contentResolver.query(
                    Uri.parse("content://sms"),
                    arrayOf("address", "body", "date"),
                    null, null, "date DESC LIMIT 50"
                )
                cursor?.use {
                    val addrIdx = it.getColumnIndexOrThrow("address")
                    val bodyIdx = it.getColumnIndexOrThrow("body")
                    val dateIdx = it.getColumnIndexOrThrow("date")
                    while (it.moveToNext()) {
                        val sender = it.getString(addrIdx) ?: ""
                        val body = it.getString(bodyIdx) ?: ""
                        val date = it.getLong(dateIdx)
                        val key = "$sender|$body|$date"
                        if (key !in existingKeys) {
                            messages.add(SmsMessage(id = id++, sender = sender, body = body, timestamp = date))
                        }
                    }
                }
            }

            // Sort by timestamp descending
            messages.sortByDescending { it.timestamp }
            _inboxMessages.value = messages
        }
    }

    fun runTest() {
        val config = app.configManager.load()
        val allEnabledRules = config.rules.filter { it.enabled }
        val matchedRules = app.ruleEngine.evaluate(allEnabledRules, _body.value)
        val matchedNames = matchedRules.map { it.name }.toSet()
        val firstMatch = matchedRules.firstOrNull()?.name

        _testResults.value = allEnabledRules.map { rule ->
            val matched = rule.name in matchedNames
            val isFirst = rule.name == firstMatch
            RuleTestResult(id = nextResultId++, rule = rule, matched = matched, isFirstMatch = isFirst)
        }
    }

    fun pushToFeishu(resultId: Int) {
        val currentResults = _testResults.value
        val idx = currentResults.indexOfFirst { it.id == resultId }
        if (idx < 0) return
        val result = currentResults[idx]

        _testResults.value = currentResults.toMutableList().also {
            it[idx] = result.copy(pushState = PushState.PUSHING)
        }

        viewModelScope.launch(Dispatchers.IO) {
            val pusher = FeishuPusher(app.httpClient)
            val pushResult = pusher.push(
                result.rule.webhook, _sender.value, _body.value,
                result.rule.name, System.currentTimeMillis()
            )

            val updatedResults = _testResults.value.toMutableList()
            val currentIdx = updatedResults.indexOfFirst { it.id == resultId }
            if (currentIdx >= 0) {
                updatedResults[currentIdx] = updatedResults[currentIdx].copy(
                    pushState = if (pushResult.isSuccess) PushState.SUCCESS else PushState.FAILED,
                    errorMessage = pushResult.exceptionOrNull()?.message
                )
                _testResults.value = updatedResults
            }
        }
    }
}
