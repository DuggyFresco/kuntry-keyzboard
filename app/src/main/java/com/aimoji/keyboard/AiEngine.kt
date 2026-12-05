package com.aimoji.keyboard

object AiEngine {
    fun offlineGenerate(prompt: String): List<String> {
        val p = prompt.lowercase()
        val out = mutableListOf<String>()
        fun has(vararg keys: String) = keys.any { p.contains(it) }
        if (has("cat")) out += listOf("\uD83D\uDC31","\uDE3B","\uD83D\uDC08")
        if (has("dog")) out += listOf("\uD83D\uDC36","\uD83D\uDC15")
        if (has("robot")) out += listOf("\uD83E\uDD16","\uD83D\uDC7E")
        if (has("love","heart")) out += listOf("\u2764","\uD83D\uDC96")
        if (has("fire","hot")) out += listOf("\uD83D\uDD25","\u26A1")
        if (out.isEmpty()) out += listOf("\u2728","\uD83D\uDE00","\uD83E\uDD84","\uD83C\uDF69","\uD83C\uDF08","\uD83D\uDC8E")
        return out.distinct().take(8)
    }
}
