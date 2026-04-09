package com.felix021.smsforwarder.config

import com.felix021.smsforwarder.model.ForwardRule

data class KeepaliveConfig(
    val aggressiveStart: String = "10:00",
    val aggressiveEnd: String = "21:00"
)

data class AppConfig(
    val rules: List<ForwardRule> = emptyList(),
    val remoteConfigUrl: String = "",
    val keepalive: KeepaliveConfig? = null,
    val debugLog: Boolean = false
)
