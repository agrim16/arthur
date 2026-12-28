package com.agrim.arthur

import android.content.Context

class Prefs(ctx: Context) {
    private val sp = ctx.applicationContext.getSharedPreferences("jarvis", Context.MODE_PRIVATE)
    private fun s(k: String, d: String): String = sp.getString(k, d) ?: d
    private fun put(k: String, v: String) = sp.edit().putString(k, v.trim()).apply()

    // Optional: offline features work without a key.
    var openRouterKey: String
        get() = s("or_key", "")
        set(v) = put("or_key", v)

    var model: String
        get() = "openrouter/free"
        set(_) { }

    var elevenKey: String
        get() = s("el_key", "")
        set(v) = put("el_key", v)

    var elevenVoice: String
        get() = s("el_voice", "JBFqnCBsd6RMkjVDRZzb")
        set(v) = put("el_voice", v)

    var countryCode: String
        get() = s("cc", "91")
        set(v) = put("cc", v)
}
