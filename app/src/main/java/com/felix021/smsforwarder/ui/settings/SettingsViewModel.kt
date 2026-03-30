package com.felix021.smsforwarder.ui.settings

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.felix021.smsforwarder.SmsForwarderApp
import com.felix021.smsforwarder.service.SmsForwarderService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.Request

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val configManager = SmsForwarderApp.instance.configManager

    private val _remoteUrl = MutableStateFlow("")
    val remoteUrl: StateFlow<String> = _remoteUrl.asStateFlow()

    private val _syncStatus = MutableStateFlow("")
    val syncStatus: StateFlow<String> = _syncStatus.asStateFlow()

    private val _isServiceRunning = MutableStateFlow(false)
    val isServiceRunning: StateFlow<Boolean> = _isServiceRunning.asStateFlow()

    init {
        val config = configManager.load()
        _remoteUrl.value = config.remoteConfigUrl
        checkServiceRunning()
    }

    fun checkServiceRunning() {
        val manager = getApplication<Application>().getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
        _isServiceRunning.value = manager.getRunningServices(Int.MAX_VALUE)
            .any { it.service.className == "com.felix021.smsforwarder.service.SmsForwarderService" }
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

    fun syncRemoteConfig() {
        val url = _remoteUrl.value
        if (url.isBlank()) {
            _syncStatus.value = "No remote URL configured"
            return
        }

        _syncStatus.value = "Syncing..."
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val request = Request.Builder().url(url).build()
                val response = SmsForwarderApp.instance.httpClient.newCall(request).execute()
                val body = response.body?.string() ?: ""
                if (response.isSuccessful) {
                    val remoteConfig = configManager.parseYaml(body)
                    val localConfig = configManager.load()
                    configManager.save(localConfig.copy(rules = remoteConfig.rules))
                    _syncStatus.value = "Synced: ${remoteConfig.rules.size} rule(s) loaded"
                } else {
                    _syncStatus.value = "Failed: HTTP ${response.code}"
                }
            } catch (e: Exception) {
                _syncStatus.value = "Failed: ${e.message}"
            }
        }
    }
}
