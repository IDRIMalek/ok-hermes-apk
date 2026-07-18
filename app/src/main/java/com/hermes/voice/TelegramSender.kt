package com.hermes.voice

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

object TelegramSender {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .build()

    private val JSON = "application/json; charset=utf-8".toMediaType()

    /**
     * Send a text message to a Telegram bot.
     * Uses the /sendMessage endpoint.
     */
    fun send(token: String, chatId: String, text: String) {
        val url = "https://api.telegram.org/bot${token}/sendMessage"

        val json = """
            {
                "chat_id": "$chatId",
                "text": ${jsonEscape(text)},
                "parse_mode": "Markdown"
            }
        """.trimIndent()

        val body = json.toRequestBody(JSON)
        val request = Request.Builder()
            .url(url)
            .post(body)
            .build()

        val response = client.newCall(request).execute()
        if (!response.isSuccessful) {
            throw RuntimeException("Telegram API error: ${response.code} ${response.body?.string()}")
        }
        response.close()
    }

    private fun jsonEscape(s: String): String {
        val escaped = s
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
            .replace("\t", "\\t")
        return "\"$escaped\""
    }
}