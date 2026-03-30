package com.felix021.smsforwarder.ui.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.felix021.smsforwarder.SmsForwarderApp
import com.felix021.smsforwarder.service.SmsForwarderService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import com.felix021.smsforwarder.model.ForwardRule
import okhttp3.Request

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val configManager = SmsForwarderApp.instance.configManager

    private val _remoteUrl = MutableStateFlow("")
    val remoteUrl: StateFlow<String> = _remoteUrl.asStateFlow()

    private val _syncStatus = MutableStateFlow("")
    val syncStatus: StateFlow<String> = _syncStatus.asStateFlow()

    private val _pendingRules = MutableStateFlow<List<com.felix021.smsforwarder.model.ForwardRule>?>(null)
    val pendingRules: StateFlow<List<com.felix021.smsforwarder.model.ForwardRule>?> = _pendingRules.asStateFlow()

    private val _isServiceRunning = MutableStateFlow(false)
    val isServiceRunning: StateFlow<Boolean> = _isServiceRunning.asStateFlow()

    init {
        val config = configManager.load()
        _remoteUrl.value = config.remoteConfigUrl
        checkServiceRunning()
    }

    fun checkServiceRunning() {
        _isServiceRunning.value = SmsForwarderService.isRunning
    }

    fun toggleService() {
        val context = getApplication<Application>()
        if (_isServiceRunning.value) {
            SmsForwarderService.stop(context)
            _isServiceRunning.value = false
        } else {
            SmsForwarderService.start(context)
            _isServiceRunning.value = true
        }
    }

    fun updateRemoteUrl(url: String) {
        _remoteUrl.value = url
        val config = configManager.load()
        configManager.save(config.copy(remoteConfigUrl = url))
    }

    fun fetchRemoteConfig() {
        val url = _remoteUrl.value
        if (url.isBlank()) {
            _syncStatus.value = "No remote URL configured"
            return
        }

        _syncStatus.value = "Fetching..."
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val request = Request.Builder().url(url).build()
                val response = SmsForwarderApp.instance.httpClient.newCall(request).execute()
                val body = response.body?.string() ?: ""
                if (response.isSuccessful) {
                    val remoteConfig = configManager.parseYaml(body)
                    _pendingRules.value = remoteConfig.rules
                    _syncStatus.value = "Fetched ${remoteConfig.rules.size} rule(s) — confirm to apply"
                } else {
                    _syncStatus.value = "Failed: HTTP ${response.code}"
                }
            } catch (e: Exception) {
                _syncStatus.value = "Failed: ${e.message}"
            }
        }
    }

    fun confirmSync() {
        val rules = _pendingRules.value ?: return
        val localConfig = configManager.load()
        configManager.save(localConfig.copy(rules = rules))
        _syncStatus.value = "Applied: ${rules.size} rule(s)"
        _pendingRules.value = null
    }

    fun cancelSync() {
        _pendingRules.value = null
        _syncStatus.value = ""
    }
}
