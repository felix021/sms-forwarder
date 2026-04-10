package com.felix021.smsforwarder.engine

import com.felix021.smsforwarder.model.ForwardRule
import java.util.concurrent.ConcurrentHashMap

class RuleEngine {

    // Use a sentinel to represent invalid patterns, since ConcurrentHashMap does not allow null values
    private val invalidSentinel = Regex("")
    private val regexCache = ConcurrentHashMap<String, Regex>()

    private fun getRegex(pattern: String): Regex? {
        val cached = regexCache[pattern]
        if (cached != null) {
            return if (cached === invalidSentinel) null else cached
        }
        val compiled = try {
            Regex(pattern)
        } catch (e: Exception) {
            invalidSentinel
        }
        regexCache.putIfAbsent(pattern, compiled)
        return if (compiled === invalidSentinel) null else compiled
    }

    fun evaluate(rules: List<ForwardRule>, messageBody: String): List<ForwardRule> {
        return rules.filter { rule ->
            rule.enabled && rule.patterns.any { pattern ->
                getRegex(pattern)?.containsMatchIn(messageBody) == true
            }
        }
    }

    /**
     * Return the first matching enabled rule, or null.
     * Rules are evaluated in config order — first match wins.
     */
    fun evaluateFirst(rules: List<ForwardRule>, messageBody: String): ForwardRule? {
        return rules.firstOrNull { rule ->
            rule.enabled && rule.patterns.any { pattern ->
                getRegex(pattern)?.containsMatchIn(messageBody) == true
            }
        }
    }
}
