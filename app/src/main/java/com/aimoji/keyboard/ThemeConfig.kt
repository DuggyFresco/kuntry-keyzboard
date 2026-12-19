package com.aimoji.keyboard

import android.content.Context

object ThemeConfig {
    var appName = "Kuntry Keyzboard"
    var bgHex = "#0A0A0A"
    var accentHex = "#4B9CD3"
    var accent2Hex = "#87CEEB"
    var redHex = "#C41E3A"
    var vibrateMs = 15L
    var emojiTone = 0
    var clipboardHistoryEnabled = false
    var keyHeightDp = 64
    var keyRadiusDp = 12
    var showNumberRow = true

    val pinnedTop10 = listOf(
        "🙏", "❤️", "😂", "🔥", "👏", "🫶", "👍", "🥰", "💯", "😭", "😍", "😎", "😩", "🥲", "💪", "🙌", "👀", "😘", "🤷", "👋", "😀", "😁", "🤣", "😃", "😄", "😅", "😆", "😉", "😊", "😗", "😙", "😚", "🙂", "🤗", "🤩", "🤔", "🤨", "😐", "😑", "😶", "🙄", "😏", "😣", "😥", "😮", "🤐", "😯", "😪", "😫", "🥱", "😴", "😌", "😛", "😜", "😝", "🤪", "😒", "😞", "😔", "😟", "😕", "🙁", "☹️", "😖", "🥺", "😢", "😤", "😡", "🤬", "😠", "😈", "💀", "💩", "🤡", "👻", "👽", "🤖", "🎃", "😺", "😸", "😹", "😻", "😼", "😽", "🙀", "😿", "😾", "🤚", "🖐️", "✋", "🖖", "👌", "🤌", "🤏", "✌️", "🤞", "🫰", "🤟", "🤘", "🤙", "👈", "👉", "👆", "👇", "☝️", "👎", "👊", "✊", "🤛", "🤜", "👐", "🤲", "🤝", "🦾", "🖕", "✍️", "💅", "🤳", "🧡", "💛", "💚", "💙", "💜", "🖤", "🤍", "🤎", "💔", "❣️", "💕", "💞", "💓", "💗", "💖", "💘", "💝", "💟", "🐶", "🐺", "🦊", "🐱", "🐈", "🦁", "🐯", "🐴", "🦄", "🐷", "🐮", "🐂", "🐄", "🐽", "🐸", "🐵", "🐒", "🦍", "🐔", "🐧", "🐦", "🐤", "🦆", "🦅", "🦉", "🦇", "🐝", "🐛", "🦋", "🐌", "🐞", "🐜", "🦗", "🕷️", "🦂", "🐢", "🐍", "🦎", "🐙", "🦑", "🦐", "🦞", "🐠", "🐟", "🐡", "🦈", "🐳", "🐋", "🐊", "🐆", "🦓", "🦒", "🐘", "🦏", "🐫", "🐪", "🦛", "🦘", "🍎", "🍐", "🍊", "🍋", "🍌", "🍉", "🍇", "🍓", "🫐", "🍒", "🍑", "🥭", "🍍", "🥥", "🥝", "🍅", "🥑", "🥦", "🥕", "🌽", "🌶️", "🍔", "🍟", "🍕", "🌭", "🥪", "🌮", "🌯", "🥗", "🍿", "🍩", "🍪", "🎂", "🍰", "🍫", "🍬", "🍭", "☕", "🍵", "🍺", "🍻", "🥂", "🍷", "🥃", "⚽", "🏀", "🏈", "⚾", "🎾", "🏐", "🎱", "🏓", "🏸", "🥊", "🎸", "🎺", "🎻", "🥁", "🎮", "🎲", "🚗", "🚕", "🚙", "🚌", "🚓", "🚑", "🚒", "🚲", "🏍️", "✈️", "🚀", "⛵", "🏠", "🏡", "⛪", "🗽", "🎡", "🎢", "🎠", "🎪", "🎭", "🎨", "🎬", "🎤", "🎧", "📱", "💻", "⌚", "📸", "💡", "🔑", "💰", "💵", "💎", "🔨", "⚖️", "✂️", "📌", "✏️", "📝", "📚", "💼", "📢", "📣", "🔔", "🎵", "🎶", "💧", "🌊", "🌍", "🌎", "🌏", "⭐", "🌟", "💫", "☀️", "🌙", "🌈", "☁️", "☔", "⛄", "⚡", "❄️", "🎄", "🎁", "🎈", "🎉", "🎊", "🏆", "🥇", "👑", "💍", "👗", "👔", "👟", "🎩", "🧢", "👓", "🕶️", "🌹", "🌻", "🌷", "🌲", "🌵", "🍀", "🍁", "🍂", "🍃"
    )
    val defaultTheme = "Carolina"
    val themes = mapOf(
        "Carolina" to Pair("#0A0A0A", "#4B9CD3"),
        "Sky" to Pair("#0A1628", "#87CEEB"),
        "Kuntry Red" to Pair("#0A0A0A", "#C41E3A"),
        "Carolina Ice" to Pair("#EAF6FD", "#4B9CD3"),
        "Violet" to Pair("#0D0618", "#8A2BE2"),
        "Psychedelic Purple" to Pair("#12001F", "#B026FF"),
        "Bright Purple" to Pair("#0A0A0A", "#D500F9")
    )

    fun load(c: Context) {
        try {
            val p = c.getSharedPreferences("aimoji", Context.MODE_PRIVATE)
            keyHeightDp = p.getInt("key_height_dp", 64).coerceIn(44, 88)
            keyRadiusDp = p.getInt("key_radius_dp", 12).coerceIn(0, 26)
            bgHex = p.getString("bg_hex", bgHex) ?: bgHex
            accentHex = p.getString("accent_hex", accentHex) ?: accentHex
            accent2Hex = p.getString("accent2_hex", accent2Hex) ?: accent2Hex
            showNumberRow = p.getBoolean("number_row", true)
            vibrateMs = p.getLong("vibrate_ms", 15L)
            emojiTone = p.getInt("emoji_tone", 0).coerceIn(0, 5)
            clipboardHistoryEnabled = p.getBoolean("clipboard_history_enabled", false)
            if (!clipboardHistoryEnabled && (p.contains("clip_history") || p.contains("clip_pinned"))) {
                p.edit().remove("clip_history").remove("clip_pinned").apply()
            }
        } catch (e: Exception) {}
    }

    fun save(c: Context) {
        try {
            c.getSharedPreferences("aimoji", Context.MODE_PRIVATE).edit()
                .putInt("key_height_dp", keyHeightDp)
                .putInt("key_radius_dp", keyRadiusDp)
                .putString("bg_hex", bgHex)
                .putString("accent_hex", accentHex)
                .putString("accent2_hex", accent2Hex)
                .putBoolean("number_row", showNumberRow)
                .putLong("vibrate_ms", vibrateMs)
                .putInt("emoji_tone", emojiTone)
                .putBoolean("clipboard_history_enabled", clipboardHistoryEnabled)
                .apply()
        } catch (e: Exception) {}
    }

    // Skin-tone support: only people/hand emojis take a modifier. Faces, animals and
    // objects are returned unchanged, and ZWJ sequences are left alone.
    private val toneSupported = setOf(
        0x261D, 0x270A, 0x270B, 0x270C, 0x270D,
        0x1F385, 0x1F3C2, 0x1F3C3, 0x1F3C4, 0x1F3CA, 0x1F3CC,
        0x1F44A, 0x1F44B, 0x1F44C, 0x1F44D, 0x1F44E, 0x1F44F, 0x1F450,
        0x1F485, 0x1F446, 0x1F447, 0x1F448, 0x1F449,
        0x1F466, 0x1F467, 0x1F468, 0x1F469, 0x1F46E, 0x1F470, 0x1F471, 0x1F472, 0x1F473, 0x1F474, 0x1F475, 0x1F476, 0x1F477, 0x1F478, 0x1F47C, 0x1F481, 0x1F482,
        0x1F4AA, 0x1F590, 0x1F595, 0x1F596,
        0x1F645, 0x1F646, 0x1F647, 0x1F64B, 0x1F64C, 0x1F64D, 0x1F64E, 0x1F64F,
        0x1F6A3, 0x1F6B4, 0x1F6B5, 0x1F6B6, 0x1F6C0,
        0x1F918, 0x1F919, 0x1F91A, 0x1F91B, 0x1F91C, 0x1F91D, 0x1F91E, 0x1F91F,
        0x1F926, 0x1F930, 0x1F931, 0x1F932, 0x1F933, 0x1F934, 0x1F935, 0x1F936, 0x1F937,
        0x1F90C, 0x1F90F, 0x1F9BE,
        0x1FAF0, 0x1FAF6, 0x1FAF7, 0x1FAF8
    )

    fun applySkinTone(emoji: String): String {
        return try {
            if (emojiTone !in 1..5) return emoji
            if (emoji.contains('\u200D')) return emoji
            val cps = emoji.codePoints().toArray()
            if (cps.isEmpty()) return emoji
            val cleaned = cps.filter { it !in 0x1F3FB..0x1F3FF }
            val base = cleaned.firstOrNull() ?: return emoji
            if (base !in toneSupported) return emoji
            val modifier = 0x1F3FA + emojiTone
            val out = StringBuilder()
            out.appendCodePoint(base)
            out.appendCodePoint(modifier)
            for (cp in cleaned.drop(1)) out.appendCodePoint(cp)
            out.toString()
        } catch (e: Exception) {
            emoji
        }
    }
}
