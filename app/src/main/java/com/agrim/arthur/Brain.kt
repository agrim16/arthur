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
    private const val SYSTEM = """You are Arthur, a voice assistant on an Android phone. Turn the user's spoken request into ONE JSON object and output nothing else: no markdown, no code fences.
Actions:
{"action":"call","contact":"<name as spoken>"}
{"action":"whatsapp","contact":"<name as spoken>","message":"<message text>"}
{"action":"open_app","app":"<app name>"}
{"action":"reply","text":"<short spoken answer>"}
Rules: for whatsapp, write the message in first person exactly as the user wants it sent, fixing obvious speech-recognition mistakes. Use reply for questions, chit-chat, or anything you cannot do. Keep every reply under two sentences."""

    // Call this from a background thread.
    fun ask(prefs: Prefs, utterance: String): Command {
        if (prefs.openRouterKey.isEmpty()) {
            return Command("reply", text = "Add your OpenRouter key in the Arthur app first.")
        }
        return try {
            val body = JSONObject()
                .put("model", prefs.model)
                .put("temperature", 0)
                .put(
                    "messages", JSONArray()
                        .put(JSONObject().put("role", "system").put("content", SYSTEM))
                        .put(JSONObject().put("role", "user").put("content", utterance))
                )

            val conn = URL("https://openrouter.ai/api/v1/chat/completions").openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.setRequestProperty("Authorization", "Bearer " + prefs.openRouterKey)
            conn.setRequestProperty("Content-Type", "application/json")
            conn.connectTimeout = 15000
            conn.readTimeout = 30000
            conn.doOutput = true
            conn.outputStream.use { it.write(body.toString().toByteArray()) }

            val code = conn.responseCode
            if (code !in 200..299) {
                return Command("reply", text = "OpenRouter returned error $code. Check your key and model.")
            }
            val resp = conn.inputStream.bufferedReader().use { it.readText() }
            val content = JSONObject(resp)
                .getJSONArray("choices").getJSONObject(0)
                .getJSONObject("message").getString("content")
            parse(content)
        } catch (e: Exception) {
            Command("reply", text = "I couldn't reach the internet.")
        }
    }

    private fun parse(content: String): Command {
        val start = content.indexOf('{')
        val end = content.lastIndexOf('}')
        if (start < 0 || end <= start) return Command("reply", text = content.take(200))
        return try {
            val o = JSONObject(content.substring(start, end + 1))
            Command(
                action = o.optString("action", "reply"),
                contact = o.optString("contact", ""),
                message = o.optString("message", ""),
                app = o.optString("app", ""),
                text = o.optString("text", "")
            )
        } catch (e: Exception) {
            Command("reply", text = content.take(200))
        }
    }
}
