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
import com.felix021.smsforwarder.config.KeepaliveConfig
import com.felix021.smsforwarder.receiver.SmsNotificationListener
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.os.Build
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

    private val _aggressiveEnabled = MutableStateFlow(false)
    val aggressiveEnabled: StateFlow<Boolean> = _aggressiveEnabled.asStateFlow()

    private val _aggressiveStart = MutableStateFlow("10:00")
    val aggressiveStart: StateFlow<String> = _aggressiveStart.asStateFlow()

    private val _aggressiveEnd = MutableStateFlow("21:00")
    val aggressiveEnd: StateFlow<String> = _aggressiveEnd.asStateFlow()

    private val _notificationAccessGranted = MutableStateFlow(false)
    val notificationAccessGranted: StateFlow<Boolean> = _notificationAccessGranted.asStateFlow()

    val isOnePlusOrOppo: Boolean
        get() = Build.MANUFACTURER.equals("OnePlus", ignoreCase = true) ||
                Build.MANUFACTURER.equals("OPPO", ignoreCase = true) ||
                Build.MANUFACTURER.equals("OPLUS", ignoreCase = true)

    private val _debugLog = MutableStateFlow(false)
    val debugLog: StateFlow<Boolean> = _debugLog.asStateFlow()

    init {
        val config = configManager.load()
        _remoteUrl.value = config.remoteConfigUrl
        _debugLog.value = config.debugLog
        checkServiceRunning()
        val kaConfig = config.keepalive
        if (kaConfig != null) {
            _aggressiveEnabled.value = true
            _aggressiveStart.value = kaConfig.aggressiveStart
            _aggressiveEnd.value = kaConfig.aggressiveEnd
        }
        checkNotificationAccess()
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

    fun checkNotificationAccess() {
        _notificationAccessGranted.value = SmsNotificationListener.isNotificationAccessEnabled(getApplication())
    }

    fun toggleAggressive(enabled: Boolean) {
        _aggressiveEnabled.value = enabled
        saveKeepaliveConfig()
        // Restart service to apply changes immediately
        if (SmsForwarderService.isRunning) {
            val context = getApplication<Application>()
            SmsForwarderService.stop(context)
            SmsForwarderService.start(context)
        }
    }

    fun updateAggressiveStart(time: String) {
        _aggressiveStart.value = time
        saveKeepaliveConfig()
    }

    fun updateAggressiveEnd(time: String) {
        _aggressiveEnd.value = time
        saveKeepaliveConfig()
    }

    fun openNotificationAccessSettings() {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        getApplication<Application>().startActivity(intent)
    }

    fun openAutoStartSettings() {
        val intent = Intent().apply {
            component = when {
                Build.MANUFACTURER.equals("OnePlus", ignoreCase = true) ->
                    ComponentName("com.oneplus.security", "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity")
                Build.MANUFACTURER.equals("OPPO", ignoreCase = true) ||
                Build.MANUFACTURER.equals("OPLUS", ignoreCase = true) ->
                    ComponentName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity")
                else -> return
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            getApplication<Application>().startActivity(intent)
        } catch (e: Exception) {
            // Fallback: open generic app settings
            val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${getApplication<Application>().packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            getApplication<Application>().startActivity(fallback)
        }
    }

    fun toggleDebugLog(enabled: Boolean) {
        _debugLog.value = enabled
        val config = configManager.load()
        synchronized(configManager) {
            configManager.save(config.copy(debugLog = enabled))
        }
    }

    private fun saveKeepaliveConfig() {
        val config = configManager.load()
        val kaConfig = if (_aggressiveEnabled.value) {
            KeepaliveConfig(
                aggressiveStart = _aggressiveStart.value,
                aggressiveEnd = _aggressiveEnd.value
            )
        } else null
        synchronized(configManager) {
            configManager.save(config.copy(keepalive = kaConfig))
        }
    }
}
