package com.aimoji.keyboard

import android.content.Context
import android.graphics.*
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

// AI emoji: 100% offline by default (safe).
// Optionally connects to YOUR server / OpenAI-compatible endpoint if you set it in Settings.
object AiEngine {

    // OFFLINE: turn any prompt into emoji combos deterministically — no internet needed.
    fun offlineGenerate(prompt: String): List<String> {
        val p = prompt.lowercase()
        val out = mutableListOf<String>()
        fun has(vararg keys: String) = keys.any { p.contains(it) }
        // themed picks
        if (has("cat","kitty")) out += listOf("🐱","😻","🐈‍⬛")
        if (has("dog","puppy")) out += listOf("🐶","🐕","🦴")
        if (has("robot")) out += listOf("🤖","👾","⚙️")
        if (has("space","astro","planet")) out += listOf("🚀","🪐","🌙","⭐")
        if (has("love","heart")) out += listOf("❤️","💖","🫶","💋")
        if (has("fire","hot")) out += listOf("🔥","⚡","❤️‍🔥")
        if (has("pizza","food","eat")) out += listOf("🍕","🍔","🌮")
        if (has("sad","cry")) out += listOf("😭","🥺","💧")
        if (has("happy","joy","lol")) out += listOf("😂","🥳","🤣")
        if (has("ninja","cool")) out += listOf("🥷","😎","⚔️")
        // fallback: hash-pick combos so every prompt gives something
        if (out.isEmpty()) {
            val bank = listOf("✨","😀","🦄","🍩","🌈","💎","👻","🐼","🍓","🪐","🔥","⭐")
            var h = p.fold(0) { a, c -> (a * 31 + c.code) % 997 }
            repeat(6) { out += bank[(h + it * 7) % bank.size]; h += 13 }
        }
        // combos: pair them like "cat astronaut" -> 🐱‍🚀 style
        val combos = out.take(4).toMutableList()
        if (out.size >= 2) combos += out[0] + out[1]
        return combos.distinct().take(8)
    }

    // Draw a simple sticker PNG from emoji text (for sharing as image later)
    fun renderSticker(emoji: String, size: Int = 512): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val paint = Paint().apply { textSize = size * 0.7f; textAlign = Paint.Align.CENTER; isAntiAlias = true }
        c.drawText(emoji, size / 2f, size * 0.72f, paint)
        return bmp
    }

    // OPTIONAL online: POST {"prompt": "..."} to your endpoint, expect {"emojis":["..."]} or {"images":["url"]}
    // Keys stay on YOUR phone in SharedPreferences — never hardcoded.
    suspend fun onlineGenerate(prompt: String, endpoint: String, apiKey: String): List<String> =
        withContext(Dispatchers.IO) {
            try {
                val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"; connectTimeout = 15000; readTimeout = 30000
                    setRequestProperty("Content-Type", "application/json")
                    if (apiKey.isNotBlank()) setRequestProperty("Authorization", "Bearer $apiKey")
                    doOutput = true
                }
                val body = JSONObject().put("prompt", "cute emoji sticker, $prompt").toString()
                conn.outputStream.use { it.write(body.toByteArray()) }
                val res = conn.inputStream.bufferedReader().readText()
                val json = JSONObject(res)
                val arr = when {
                    json.has("emojis") -> json.getJSONArray("emojis")
                    json.has("images") -> json.getJSONArray("images")
                    else -> null
                } ?: return@withContext emptyList()
                List(arr.length()) { arr.getString(it) }
            } catch (e: Exception) {
                Log.e("AiEngine", "online failed", e); emptyList()
            }
        }

    fun saveFavorite(ctx: Context, emoji: String) {
        val p = ctx.getSharedPreferences("aimoji", Context.MODE_PRIVATE)
        val cur = p.getStringSet("favs", mutableSetOf())?.toMutableSet() ?: mutableSetOf()
        cur.add(emoji)
        p.edit().putStringSet("favs", cur).apply()
    }
    fun getFavorites(ctx: Context): List<String> =
        ctx.getSharedPreferences("aimoji", Context.MODE_PRIVATE).getStringSet("favs", emptySet())?.toList() ?: emptyList()
}
