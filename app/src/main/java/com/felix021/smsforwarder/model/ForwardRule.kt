package com.felix021.smsforwarder.model

data class ForwardRule(
    val name: String = "",
    val patterns: List<String> = emptyList(),
    val webhook: String = "",
    val enabled: Boolean = true
)
