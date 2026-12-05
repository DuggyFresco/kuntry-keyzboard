package com.aimoji.keyboard

// ── KUNTRY KEYZBOARD — customize here ──
object ThemeConfig {
    var appName = "Kuntry Keyzboard"
    // Your colors: Carolina / Sky blue first, then black, then red
    var accentHex = "#4B9CD3"      // Carolina blue
    var accent2Hex = "#87CEEB"     // Sky blue
    var bgHex = "#0A0A0A"          // black
    var keyHex = "#EAF6FD"         // pale blue-white keys
    var keyTextHex = "#0A0A0A"
    var redHex = "#C41E3A"         // Kuntry red (accents / enter key)
    var keyHeightDp = 58
    var fontScale = 1.0f
    var vibrateMs = 15L
    var showNumberRow = true
    var aiEndpoint = ""
    var aiApiKey = ""
    var defaultSkinTone = "🏾"     // dark tone by default

    // Most popular / most-used emojis (2024-2026 global top), defaulted to dark skin tone where applicable
    val popular = listOf(
        "😂","❤️","🤣","😍","🙏🏾","🔥","🥰","😭","😎","🤔",
        "👍🏾","👏🏾","🙌🏾","💯","✨","🎉","😩","🥺","🤦🏾‍♀️","💀",
        "😅","🥵","🤝🏾","🫶🏾","👀","💋","😤","🤑","🥷🏾","😴"
    )
    val emojiPacks = mapOf(
        "Popular" to listOf("😂","❤️","🤣","😍","🙏🏾","🔥","🥰","😭","👍🏾","👏🏾","🙌🏾","💯","✨","🎉","😩","🥺","💀","🫶🏾"),
        "Hands & People 🏾" to listOf("👋🏾","🤚🏾","🖐🏾","✌🏾","🤞🏾","🤟🏾","🤘🏾","👌🏾","👍🏾","👎🏾","👏🏾","🙌🏾","🙏🏾","🤝🏾","💪🏾","🫶🏾","👀","🙋🏾‍♀️","🙋🏾‍♂️","💃🏾","🕺🏾"),
        "Faces & Vibes" to listOf("🥰","😎","🤔","😩","🥺","😤","🥵","😅","🤯","🥷","😴","🤠","🥳","😇","🤪","😜","🤩","🫡"),
        "Extra" to listOf("🪩","🧸","🍀","🌙","⭐","🎮","🎧","📸","💡","🎁","💎","👑","🦋","🪐","🦖","🐙","🍉","⚡","🌊","🏝️","🎃","🎄","🎈")
    )

    val themes = mapOf(
        "Carolina" to Pair("#0A0A0A", "#4B9CD3"),   // black bg, Carolina blue
        "Sky" to Pair("#0A1628", "#87CEEB"),        // midnight + sky
        "Kuntry Red" to Pair("#0A0A0A", "#C41E3A"), // black + red
        "Carolina Ice" to Pair("#EAF6FD", "#4B9CD3")// light mode
    )
}
