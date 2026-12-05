package com.aimoji.keyboard

object ThemeConfig {
    var appName = "Kuntry Keyzboard"
    var bgHex = "#0A0A0A"
    var accentHex = "#4B9CD3"
    var accent2Hex = "#87CEEB"
    var redHex = "#C41E3A"
    var vibrateMs = 15L
    var showNumberRow = true
    val pinnedTop10 = listOf("H","E","L","O","K","U","N","T","R","Y")
    val defaultTheme = "Carolina"
    val themes = mapOf(
        "Carolina" to Pair("#0A0A0A", "#4B9CD3"),
        "Sky" to Pair("#0A1628", "#87CEEB"),
        "Kuntry Red" to Pair("#0A0A0A", "#C41E3A"),
        "Carolina Ice" to Pair("#EAF6FD", "#4B9CD3")
    )
}
