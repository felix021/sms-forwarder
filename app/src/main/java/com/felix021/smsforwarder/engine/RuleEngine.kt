package com.felix021.smsforwarder.engine

import com.felix021.smsforwarder.model.ForwardRule
import java.util.concurrent.ConcurrentHashMap

class RuleEngine {

    private val regexCache = ConcurrentHashMap<String, Regex?>()

    private fun getRegex(pattern: String): Regex? {
        return regexCache.getOrPut(pattern) {
            try {
                Regex(pattern)
            } catch (e: Exception) {
                null
            }
        }
    }

    fun evaluate(rules: List<ForwardRule>, messageBody: String): List<ForwardRule> {
        return rules.filter { rule ->
            rule.enabled && rule.patterns.any { pattern ->
                getRegex(pattern)?.containsMatchIn(messageBody) == true
            }
        }
    }
}
