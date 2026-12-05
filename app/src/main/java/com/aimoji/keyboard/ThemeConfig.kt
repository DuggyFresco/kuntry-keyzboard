package com.aimoji.keyboard

object ThemeConfig {
    var appName = "Kuntry Keyzboard"
    var bgHex = "#0A0A0A"
    var accentHex = "#4B9CD3"
    var accent2Hex = "#87CEEB"
    var redHex = "#C41E3A"
    var vibrateMs = 15L
    var showNumberRow = true
    val pinnedTop10 = listOf("\uD83D\uDE4F\uD83C\uDFFE", "\u2764", "\uD83D\uDE02", "\uD83D\uDD25", "\uD83D\uDC4F\uD83C\uDFFE", "\uD83E\uDEF6\uD83C\uDFFE", "\uD83D\uDC4D\uD83C\uDFFE", "\uD83E\uDD70", "\uD83D\uDCAF", "\uD83D\uDE2D")
    val defaultTheme = "Carolina"
    val themes = mapOf(
        "Carolina" to Pair("#0A0A0A", "#4B9CD3"),
        "Sky" to Pair("#0A1628", "#87CEEB"),
        "Kuntry Red" to Pair("#0A0A0A", "#C41E3A"),
        "Carolina Ice" to Pair("#EAF6FD", "#4B9CD3")
    )
}
