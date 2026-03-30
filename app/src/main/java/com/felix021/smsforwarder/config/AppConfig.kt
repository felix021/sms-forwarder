package com.felix021.smsforwarder.config

import com.felix021.smsforwarder.model.ForwardRule

data class AppConfig(
    val rules: List<ForwardRule> = emptyList(),
    val remoteConfigUrl: String = ""
)
