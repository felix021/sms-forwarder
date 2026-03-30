package com.felix021.smsforwarder.push

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class FeishuPusherTest {

    @Test
    fun `buildCardJson produces valid feishu card`() {
        val json = FeishuPusher.buildCardJson(
            sender = "10086",
            body = "Your code is 123456",
            ruleName = "OTP",
            timestamp = 1711785600000L
        )

        val obj = JSONObject(json)
        assertEquals("interactive", obj.getString("msg_type"))

        val card = obj.getJSONObject("card")
        val header = card.getJSONObject("header")
        assertEquals("SMS Forward Alert", header.getJSONObject("title").getString("content"))

        val fields = card.getJSONArray("elements")
            .getJSONObject(0)
            .getJSONArray("fields")
        assertEquals(4, fields.length())

        val senderField = fields.getJSONObject(0).getJSONObject("text").getString("content")
        assertTrue(senderField.contains("10086"))

        val ruleField = fields.getJSONObject(1).getJSONObject("text").getString("content")
        assertTrue(ruleField.contains("OTP"))

        val contentField = fields.getJSONObject(2).getJSONObject("text").getString("content")
        assertTrue(contentField.contains("Your code is 123456"))
    }
}
