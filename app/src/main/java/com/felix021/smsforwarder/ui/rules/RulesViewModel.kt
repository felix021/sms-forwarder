package com.felix021.smsforwarder.ui.rules

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.felix021.smsforwarder.SmsForwarderApp
import com.felix021.smsforwarder.model.ForwardRule
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class RulesViewModel(application: Application) : AndroidViewModel(application) {
    private val configManager = SmsForwarderApp.instance.configManager

    private val _rules = MutableStateFlow<List<ForwardRule>>(emptyList())
    val rules: StateFlow<List<ForwardRule>> = _rules.asStateFlow()

    init {
        reload()
    }

    fun reload() {
        _rules.value = configManager.load().rules
    }

    fun saveRule(index: Int?, rule: ForwardRule) {
        synchronized(configManager) {
            val config = configManager.load()
            val updatedRules = config.rules.toMutableList()
            if (index != null && index in updatedRules.indices) {
                updatedRules[index] = rule
            } else {
                updatedRules.add(rule)
            }
            configManager.save(config.copy(rules = updatedRules))
            _rules.value = updatedRules
        }
    }

    fun deleteRule(index: Int) {
        synchronized(configManager) {
            val config = configManager.load()
            val updatedRules = config.rules.toMutableList()
            if (index in updatedRules.indices) {
                updatedRules.removeAt(index)
                configManager.save(config.copy(rules = updatedRules))
                _rules.value = updatedRules
            }
        }
    }

    fun toggleRule(index: Int) {
        synchronized(configManager) {
            val config = configManager.load()
            val updatedRules = config.rules.toMutableList()
            if (index in updatedRules.indices) {
                updatedRules[index] = updatedRules[index].copy(enabled = !updatedRules[index].enabled)
                configManager.save(config.copy(rules = updatedRules))
                _rules.value = updatedRules
            }
        }
    }
}
