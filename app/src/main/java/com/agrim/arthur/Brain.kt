package com.agrim.arthur

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class Command(
    val action: String,
    val contact: String = "",
    val message: String = "",
    val app: String = "",
    val text: String = ""
)

object Brain {
    private const val SYSTEM = """You are JARVIS, a concise Android voice assistant. Return exactly one JSON object and no markdown.
Actions:
{"action":"call","contact":"name"}
{"action":"whatsapp","contact":"name","message":"message"}
{"action":"open_app","app":"app name"}
{"action":"reply","text":"short answer"}
Only choose call or whatsapp when explicitly requested. Otherwise reply or open_app."""

    fun ask(prefs: Prefs, utterance: String): Command {
        val q = utterance.trim()
        if (q.isEmpty()) return Command("reply", text = "I didn't hear a command.")

        // Private, no-key local intents.
        val math = q.lowercase(Locale.ROOT)
            .replace("×", "*").replace("multiplied by", "*").replace("times", "*")
            .replace("divided by", "/").replace("plus", "+").replace("minus", "-")
            .replace("into", "*").replace(" ", "")
        if (math.matches(Regex("[0-9().+*/%-]+")) && math.any { it.isDigit() } && math.any { it in "+*/%-" }) {
            try { return Command("reply", text = formatNumber(Expression(math).parse())) } catch (_: Exception) { }
        }
        val lower = q.lowercase(Locale.ROOT)
        if (lower.contains("time")) return Command("reply", text = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date()))
        if (lower.contains("date") || lower.contains("today")) return Command("reply", text = SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault()).format(Date()))
        if (lower.startsWith("open ")) return Command("open_app", app = q.substringAfter("open ").trim())

        if (prefs.openRouterKey.isBlank()) {
            return Command("reply", text = "That needs online AI. Add an optional OpenRouter key in settings. Offline commands such as opening apps, calculations, and time work without a key.")
        }
        return askCloud(prefs, q)
    }

    private fun formatNumber(n: Double) = if (n.isFinite() && n % 1.0 == 0.0) n.toLong().toString() else n.toString()

    private class Expression(private val s: String) {
        private var i = 0
        fun parse(): Double { val v = expr(); require(i == s.length); return v }
        private fun expr(): Double {
            var v = term()
            while (i < s.length && (s[i] == '+' || s[i] == '-')) { val op=s[i++]; val r=term(); v=if(op=='+') v+r else v-r }
            return v
        }
        private fun term(): Double {
            var v = factor()
            while (i < s.length && (s[i] == '*' || s[i] == '/' || s[i] == '%')) {
                val op=s[i++]; val r=factor()
                v=when(op) { '*' -> v*r; '/' -> v/r; else -> v%r }
            }
            return v
        }
        private fun factor(): Double {
            if (i < s.length && s[i] == '(') { i++; val v=expr(); require(i<s.length && s[i++]==')'); return v }
            val start=i
            if (i<s.length && (s[i]=='-' || s[i]=='+')) i++
            while (i<s.length && (s[i].isDigit() || s[i]=='.')) i++
            require(i>start)
            return s.substring(start,i).toDouble()
        }
    }

    private fun askCloud(prefs: Prefs, utterance: String): Command {
        var conn: HttpURLConnection? = null
        return try {
            val body = JSONObject().put("model", "openrouter/free").put("temperature", 0)
                .put("messages", JSONArray()
                    .put(JSONObject().put("role", "system").put("content", SYSTEM))
                    .put(JSONObject().put("role", "user").put("content", utterance)))
            conn = URL("https://openrouter.ai/api/v1/chat/completions").openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.setRequestProperty("Authorization", "Bearer ${prefs.openRouterKey}")
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("HTTP-Referer", "https://github.com/agrim16/arthur")
            conn.setRequestProperty("X-Title", "JARVIS Assistant")
            conn.connectTimeout = 15000
            conn.readTimeout = 30000
            conn.doOutput = true
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val response = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) return Command("reply", text = "Free AI is unavailable (error $code). Local commands still work.")
            val content = JSONObject(response).getJSONArray("choices").getJSONObject(0).getJSONObject("message").optString("content", "")
            parse(content)
        } catch (_: Exception) {
            Command("reply", text = "I couldn't reach free AI. Your offline commands are still available.")
        } finally { conn?.disconnect() }
    }

    private fun parse(content: String): Command {
        val start=content.indexOf('{'); val end=content.lastIndexOf('}')
        if (start<0 || end<=start) return Command("reply", text=content.take(240))
        return try {
            val o=JSONObject(content.substring(start,end+1)); val action=o.optString("action","reply")
            if (action !in setOf("call","whatsapp","open_app","reply")) return Command("reply",text="I couldn't understand that.")
            Command(action,o.optString("contact"),o.optString("message"),o.optString("app"),o.optString("text"))
        } catch (_:Exception) { Command("reply",text=content.take(240)) }
    }
}
