package com.felix021.smsforwarder.push

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class FeishuPusher {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    fun push(webhookUrl: String, sender: String, body: String, ruleName: String, timestamp: Long): Result<String> {
        val json = buildCardJson(sender, body, ruleName, timestamp)
        val mediaType = "application/json; charset=utf-8".toMediaType()
        val requestBody = json.toRequestBody(mediaType)

        val request = Request.Builder()
            .url(webhookUrl)
            .post(requestBody)
            .build()

        return try {
            val response = client.newCall(request).execute()
            val responseBody = response.body?.string() ?: ""
            if (response.isSuccessful) {
                Result.success(responseBody)
            } else {
                Result.failure(Exception("HTTP ${response.code}: $responseBody"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    companion object {
        fun buildCardJson(sender: String, body: String, ruleName: String, timestamp: Long): String {
            val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(timestamp))

            val fields = JSONArray().apply {
                put(JSONObject().apply {
                    put("is_short", true)
                    put("text", JSONObject().apply {
                        put("tag", "lark_md")
                        put("content", "**Sender**\n$sender")
                    })
                })
                put(JSONObject().apply {
                    put("is_short", true)
                    put("text", JSONObject().apply {
                        put("tag", "lark_md")
                        put("content", "**Rule**\n$ruleName")
                    })
                })
                put(JSONObject().apply {
                    put("is_short", false)
                    put("text", JSONObject().apply {
                        put("tag", "lark_md")
                        put("content", "**Content**\n$body")
                    })
                })
                put(JSONObject().apply {
                    put("is_short", true)
                    put("text", JSONObject().apply {
                        put("tag", "lark_md")
                        put("content", "**Time**\n$dateStr")
                    })
                })
            }

            val card = JSONObject().apply {
                put("msg_type", "interactive")
                put("card", JSONObject().apply {
                    put("header", JSONObject().apply {
                        put("title", JSONObject().apply {
                            put("tag", "plain_text")
                            put("content", "SMS Forward Alert")
                        })
                        put("template", "blue")
                    })
                    put("elements", JSONArray().apply {
                        put(JSONObject().apply {
                            put("tag", "div")
                            put("fields", fields)
                        })
                    })
                })
            }

            return card.toString()
        }
    }
}
