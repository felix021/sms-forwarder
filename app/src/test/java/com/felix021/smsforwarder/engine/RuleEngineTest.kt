package com.felix021.smsforwarder.engine

import com.felix021.smsforwarder.model.ForwardRule
import org.junit.Assert.*
import org.junit.Test

class RuleEngineTest {

    private val engine = RuleEngine()

    @Test
    fun `matches rule when any pattern matches`() {
        val rule = ForwardRule(
            name = "OTP",
            patterns = listOf("\\d{6}", "验证码"),
            webhook = "https://hook.example.com",
            enabled = true
        )
        val results = engine.evaluate(listOf(rule), "Your code is 123456")
        assertEquals(1, results.size)
        assertEquals("OTP", results[0].name)
    }

    @Test
    fun `does not match disabled rule`() {
        val rule = ForwardRule(
            name = "Disabled",
            patterns = listOf(".*"),
            webhook = "https://hook.example.com",
            enabled = false
        )
        val results = engine.evaluate(listOf(rule), "anything")
        assertTrue(results.isEmpty())
    }

    @Test
    fun `returns empty when no patterns match`() {
        val rule = ForwardRule(
            name = "Bank",
            patterns = listOf("余额", "转账"),
            webhook = "https://hook.example.com",
            enabled = true
        )
        val results = engine.evaluate(listOf(rule), "Hello world")
        assertTrue(results.isEmpty())
    }

    @Test
    fun `matches multiple rules independently`() {
        val rules = listOf(
            ForwardRule("A", listOf("hello"), "https://a.com", true),
            ForwardRule("B", listOf("world"), "https://b.com", true),
            ForwardRule("C", listOf("xyz"), "https://c.com", true)
        )
        val results = engine.evaluate(rules, "hello world")
        assertEquals(2, results.size)
        assertEquals(listOf("A", "B"), results.map { it.name })
    }

    @Test
    fun `evaluateFirst returns first matching rule only`() {
        val rules = listOf(
            ForwardRule("A", listOf("hello"), "https://a.com", true),
            ForwardRule("B", listOf("world"), "https://b.com", true),
            ForwardRule("C", listOf("xyz"), "https://c.com", true)
        )
        val result = engine.evaluateFirst(rules, "hello world")
        assertNotNull(result)
        assertEquals("A", result!!.name)
    }

    @Test
    fun `evaluateFirst returns null when no match`() {
        val rules = listOf(
            ForwardRule("A", listOf("hello"), "https://a.com", true)
        )
        val result = engine.evaluateFirst(rules, "goodbye")
        assertNull(result)
    }

    @Test
    fun `handles invalid regex gracefully`() {
        val rule = ForwardRule(
            name = "BadRegex",
            patterns = listOf("[invalid"),
            webhook = "https://hook.example.com",
            enabled = true
        )
        val results = engine.evaluate(listOf(rule), "test")
        assertTrue(results.isEmpty())
    }
}
