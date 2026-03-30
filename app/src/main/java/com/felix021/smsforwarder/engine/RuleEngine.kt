package com.felix021.smsforwarder.engine

import com.felix021.smsforwarder.model.ForwardRule

class RuleEngine {

    fun evaluate(rules: List<ForwardRule>, messageBody: String): List<ForwardRule> {
        return rules.filter { rule ->
            rule.enabled && rule.patterns.any { pattern ->
                try {
                    Regex(pattern).containsMatchIn(messageBody)
                } catch (e: Exception) {
                    false
                }
            }
        }
    }
}
