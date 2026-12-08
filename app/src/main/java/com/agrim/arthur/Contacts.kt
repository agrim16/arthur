package com.agrim.arthur

import android.content.Context
import android.provider.ContactsContract

object Contacts {
    data class Hit(val name: String, val number: String)

    private val synonyms = mapOf(
        "dad" to listOf("papa", "pappa", "daddy", "pa", "father", "papaji", "pitaji"),
        "mom" to listOf("mummy", "mama", "mamma", "mother", "mum", "maa", "mommy", "mataji"),
        "brother" to listOf("bhai", "bro", "bhaiya"),
        "sister" to listOf("didi", "sis", "behen")
    )

    private fun norm(s: String): String =
        s.lowercase().filter { it.isLetterOrDigit() || it == ' ' }.trim().replace(Regex("\\s+"), " ")

    fun find(ctx: Context, spoken: String): Hit? {
        val want = norm(spoken)
        if (want.isEmpty()) return null

        val candidates = mutableListOf(want)
        for ((k, v) in synonyms) {
            if (want == k || want in v) {
                candidates.add(k)
                candidates.addAll(v)
            }
        }

        var best: Hit? = null
        var bestScore = Int.MAX_VALUE
        for (c in load(ctx)) {
            val n = norm(c.name)
            if (n.isEmpty()) continue
            val words = n.split(" ")
            for (w in candidates) {
                val score = when {
                    n == w -> 0
                    words.contains(w) -> 1
                    w.length >= 3 && n.contains(w) -> 2
                    w.length >= 4 && editDistance(n, w) <= 2 -> 3 + editDistance(n, w)
                    else -> Int.MAX_VALUE
                }
                if (score < bestScore) {
                    bestScore = score
                    best = c
                }
            }
        }
        return best
    }

    private fun load(ctx: Context): List<Hit> {
        val out = ArrayList<Hit>()
        val cursor = ctx.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            ),
            null, null, null
        )
        cursor?.use { c ->
            while (c.moveToNext()) {
                val name = c.getString(0) ?: continue
                val num = c.getString(1) ?: continue
                out.add(Hit(name, num))
            }
        }
        return out
    }

    private fun editDistance(a: String, b: String): Int {
        val dp = Array(a.length + 1) { IntArray(b.length + 1) }
        for (i in 0..a.length) dp[i][0] = i
        for (j in 0..b.length) dp[0][j] = j
        for (i in 1..a.length) {
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                dp[i][j] = minOf(dp[i - 1][j] + 1, dp[i][j - 1] + 1, dp[i - 1][j - 1] + cost)
            }
        }
        return dp[a.length][b.length]
    }
}
