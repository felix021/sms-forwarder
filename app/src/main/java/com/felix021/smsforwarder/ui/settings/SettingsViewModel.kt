package com.felix021.smsforwarder.ui.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.felix021.smsforwarder.SmsForwarderApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val configManager = SmsForwarderApp.instance.configManager

    private val _remoteUrl = MutableStateFlow("")
    val remoteUrl: StateFlow<String> = _remoteUrl.asStateFlow()

    private val _syncStatus = MutableStateFlow("")
    val syncStatus: StateFlow<String> = _syncStatus.asStateFlow()

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    init {
        val config = configManager.load()
        _remoteUrl.value = config.remoteConfigUrl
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
                val response = client.newCall(request).execute()
                val body = response.body?.string() ?: ""
                if (response.isSuccessful) {
                    val remoteConfig = configManager.parseYaml(body)
                    configManager.save(remoteConfig)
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
