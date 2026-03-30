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
    val sender: String,
    val body: String,
    val timestamp: Long
)

data class RuleTestResult(
    val rule: ForwardRule,
    val matched: Boolean,
    val pushStatus: String = "" // "", "pushing", "success", "failed: ..."
)

class TestViewModel(application: Application) : AndroidViewModel(application) {

    private val app = SmsForwarderApp.instance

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
        if (!_hasReadSmsPermission.value) return

        viewModelScope.launch(Dispatchers.IO) {
            val messages = mutableListOf<SmsMessage>()
            val context = getApplication<Application>()
            val cursor = context.contentResolver.query(
                Uri.parse("content://sms/inbox"),
                arrayOf("address", "body", "date"),
                null, null, "date DESC LIMIT 50"
            )
            cursor?.use {
                val addrIdx = it.getColumnIndexOrThrow("address")
                val bodyIdx = it.getColumnIndexOrThrow("body")
                val dateIdx = it.getColumnIndexOrThrow("date")
                while (it.moveToNext()) {
                    messages.add(SmsMessage(
                        sender = it.getString(addrIdx) ?: "",
                        body = it.getString(bodyIdx) ?: "",
                        timestamp = it.getLong(dateIdx)
                    ))
                }
            }
            _inboxMessages.value = messages
        }
    }

    fun runTest() {
        val config = app.configManager.load()
        val matchedRules = app.ruleEngine.evaluate(config.rules, _body.value)
        val matchedNames = matchedRules.map { it.name }.toSet()

        _testResults.value = config.rules.filter { it.enabled }.map { rule ->
            RuleTestResult(rule = rule, matched = rule.name in matchedNames)
        }
    }

    fun pushToFeishu(ruleName: String) {
        val result = _testResults.value.find { it.rule.name == ruleName } ?: return
        val idx = _testResults.value.indexOf(result)

        _testResults.value = _testResults.value.toMutableList().also {
            it[idx] = result.copy(pushStatus = "pushing")
        }

        viewModelScope.launch(Dispatchers.IO) {
            val pusher = FeishuPusher(app.httpClient)
            val pushResult = pusher.push(
                result.rule.webhook, _sender.value, _body.value,
                result.rule.name, System.currentTimeMillis()
            )
            _testResults.value = _testResults.value.toMutableList().also {
                it[idx] = result.copy(
                    pushStatus = if (pushResult.isSuccess) "success"
                    else "failed: ${pushResult.exceptionOrNull()?.message}"
                )
            }
        }
    }
}
