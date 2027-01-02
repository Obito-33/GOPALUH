package com.gopaluh.assistant

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class GopaluhApi(private val baseUrl: String, private val token: String) {
    fun chat(message: String): String {
        val body = JSONObject().put("message", message).toString()
        val response = request("/api/chat", "POST", body)
        return JSONObject(response).optString("response", "பதில் கிடைக்கவில்லை.")
    }

    fun health(): String = request("/api/health", "GET", null)

    fun speak(text: String): ByteArray {
        require(text.isNotBlank() && text.length <= 3000) { "Speech text must be 1–3000 characters." }
        val root = baseUrl.trim().trimEnd('/')
        require(root.startsWith("https://")) { "Voice API requires HTTPS." }
        val c = (URL(root + "/api/voice/speak").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15000
            readTimeout = 120000
            setRequestProperty("Accept", "audio/wav")
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            if (token.isNotBlank()) setRequestProperty("Authorization", "Bearer $token")
            doOutput = true
        }
        try {
            val body = JSONObject().put("text", text).toString()
            c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val status = c.responseCode
            if (status !in 200..299) {
                val detail = c.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                error("Male voice service unavailable: HTTP $status $detail")
            }
            return c.inputStream.use { it.readBytes() }.also {
                require(it.size > 44) { "Male voice service returned empty audio." }
            }
        } finally { c.disconnect() }
    }

    private fun request(path: String, method: String, body: String?): String {
        val root = baseUrl.trim().trimEnd('/')
        require(root.startsWith("https://")) {
            "Network access requires HTTPS. Plain HTTP is allowed only on this device's localhost."
        }
        val c = (URL(root + path).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 10000
            readTimeout = 60000
            instanceFollowRedirects = false
            setRequestProperty("Accept", "application/json")
            if (token.isNotBlank()) setRequestProperty("Authorization", "Bearer $token")
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        try {
            if (body != null) c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val status = c.responseCode
            val stream = if (status in 200..299) c.inputStream else c.errorStream
            val result = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (status !in 200..299) {
                val detail = runCatching { JSONObject(result).optString("detail") }.getOrNull()
                error(detail?.takeIf { it.isNotBlank() } ?: "GOPALUH API error: HTTP $status")
            }
            return result
        } finally { c.disconnect() }
    }
}
