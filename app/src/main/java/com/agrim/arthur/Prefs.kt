package com.agrim.arthur

import android.content.Context

class Prefs(ctx: Context) {
    private val sp = ctx.applicationContext.getSharedPreferences("arthur", Context.MODE_PRIVATE)

    private fun s(k: String, d: String): String = sp.getString(k, d) ?: d
    private fun put(k: String, v: String) = sp.edit().putString(k, v.trim()).apply()

    // OpenRouter key: paste it in the app's Settings card
    var openRouterKey: String
        get() = s("or_key", "")
        set(v) = put("or_key", v)

    var model: String
        get() = s("model", "meta-llama/llama-3.3-70b-instruct:free").ifBlank { "meta-llama/llama-3.3-70b-instruct:free" }
        set(v) = put("model", v)

    // Optional: if empty, Arthur uses Android's built-in voice
    var elevenKey: String
        get() = s("el_key", "")
        set(v) = put("el_key", v)

    var elevenVoice: String
        get() = s("el_voice", "JBFqnCBsd6RMkjVDRZzb").ifBlank { "JBFqnCBsd6RMkjVDRZzb" }
        set(v) = put("el_voice", v)

    // Used to turn 10-digit contact numbers into WhatsApp numbers
    var countryCode: String
        get() = s("cc", "91").ifBlank { "91" }
        set(v) = put("cc", v)
}
