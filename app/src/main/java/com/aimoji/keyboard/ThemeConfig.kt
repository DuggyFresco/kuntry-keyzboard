package com.aimoji.keyboard

import android.content.Context

object ThemeConfig {
    var appName = "Kuntry Keyzboard"
    var bgHex = "#0A0A0A"
    var accentHex = "#4B9CD3"
    var accent2Hex = "#87CEEB"
    var redHex = "#C41E3A"
    var vibrateMs = 15L
    var keyHeightDp = 64
    var keyRadiusDp = 12
    var showNumberRow = true

    val pinnedTop10 = listOf(
        "\uD83D\uDE4F\uD83C\uDFFE","\u2764","\uD83D\uDE02","\uD83D\uDD25","\uD83D\uDC4F\uD83C\uDFFE",
        "\uD83E\uDEF6\uD83C\uDFFE","\uD83D\uDC4D\uD83C\uDFFE","\uD83E\uDD70","\uD83D\uDCAF","\uD83D\uDE2D",
        "\uD83D\uDE0D","\uD83D\uDE0E","\uD83D\uDE29","\uD83E\uDD72","\uD83D\uDCAA\uD83C\uDFFE",
        "\uD83D\uDE4C\uD83C\uDFFE","\uD83D\uDC40","\uD83D\uDE18","\uD83E\uDD37\uD83C\uDFFE","\uD83D\uDC4B\uD83C\uDFFE"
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
                .apply()
        } catch (e: Exception) {}
    }
}
