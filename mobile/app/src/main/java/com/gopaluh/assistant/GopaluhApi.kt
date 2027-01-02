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

    private fun request(path: String, method: String, body: String?): String {
        val root = baseUrl.trim().trimEnd('/')
        require(root.startsWith("https://") || root.startsWith("http://127.0.0.1") || root.startsWith("http://localhost")) {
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
