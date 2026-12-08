package com.agrim.arthur

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

 data class Command(
    val action: String,
    val contact: String = "",
    val message: String = "",
    val app: String = "",
    val text: String = ""
)

object Brain {
    private const val SYSTEM = """You are Arthur, a voice assistant on an Android phone. Return exactly one JSON object and no markdown.
Actions:
{"action":"call","contact":"name"}
{"action":"whatsapp","contact":"name","message":"message"}
{"action":"open_app","app":"app name"}
{"action":"reply","text":"short answer"}
For WhatsApp, preserve the user's intended message in first person. Use reply for questions and unsupported requests. Keep replies short."""

    fun ask(prefs: Prefs, utterance: String): Command {
        if (prefs.openRouterKey.isBlank()) return Command("reply", text = "Add your OpenRouter API key in Arthur settings.")
        var conn: HttpURLConnection? = null
        return try {
            val body = JSONObject()
                .put("model", "openrouter/free")
                .put("temperature", 0)
                .put("messages", JSONArray()
                    .put(JSONObject().put("role", "system").put("content", SYSTEM))
                    .put(JSONObject().put("role", "user").put("content", utterance)))
            conn = URL("https://openrouter.ai/api/v1/chat/completions").openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.setRequestProperty("Authorization", "Bearer ${prefs.openRouterKey}")
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("HTTP-Referer", "https://github.com/agrim16/arthur")
            conn.setRequestProperty("X-Title", "Arthur Assistant")
            conn.connectTimeout = 20000
            conn.readTimeout = 45000
            conn.doOutput = true
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val response = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val detail = try { JSONObject(response).getJSONObject("error").optString("message", response) } catch (_: Exception) { response }
                val msg = when (code) {
                    401 -> "OpenRouter rejected your API key. Check the key."
                    402 -> "OpenRouter reports a payment or credit issue."
                    404 -> "OpenRouter free-model route was not found."
                    429 -> "Free models are busy or rate-limited. Try again shortly."
                    else -> "OpenRouter error $code: ${detail.take(180)}"
                }
                return Command("reply", text = msg)
            }
            val content = JSONObject(response).getJSONArray("choices").getJSONObject(0)
                .getJSONObject("message").optString("content", "")
            if (content.isBlank()) Command("reply", text = "The AI returned an empty response.") else parse(content)
        } catch (e: Exception) {
            Command("reply", text = "Connection problem: ${e.message ?: "unknown error"}")
        } finally { conn?.disconnect() }
    }

    private fun parse(content: String): Command {
        val start = content.indexOf('{')
        val end = content.lastIndexOf('}')
        if (start < 0 || end <= start) return Command("reply", text = content.take(200))
        return try {
            val o = JSONObject(content.substring(start, end + 1))
            val action = o.optString("action", "reply")
            if (action !in setOf("call", "whatsapp", "open_app", "reply")) return Command("reply", text = "I couldn't understand that command.")
            Command(action, o.optString("contact", ""), o.optString("message", ""), o.optString("app", ""), o.optString("text", ""))
        } catch (_: Exception) { Command("reply", text = content.take(200)) }
    }
}
