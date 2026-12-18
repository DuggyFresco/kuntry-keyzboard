package com.aimoji.keyboard

object AiEngine {
    // Keyword -> picture/emoji suggestions shown in the strip for typed or swiped words.
    private val pictures = mapOf(
        "cat" to listOf("🐱", "😺", "🐈", "🐾"),
        "dog" to listOf("🐶", "🐕", "🐾", "🦴"),
        "kitten" to listOf("🐱", "😺", "🐾"),
        "puppy" to listOf("🐶", "🐕", "🦴"),
        "robot" to listOf("🤖", "👽", "🦾"),
        "love" to listOf("❤️", "💖", "💕", "😍"),
        "heart" to listOf("❤️", "💔", "💖", "💘"),
        "fire" to listOf("🔥", "⚡", "🌶️"),
        "hot" to listOf("🔥", "🌶️", "🥵", "☀️"),
        "cold" to listOf("❄️", "🥶", "⛄", "🧊"),
        "snow" to listOf("❄️", "⛄", "☃️"),
        "rain" to listOf("🌧️", "☔", "🌂"),
        "sun" to listOf("☀️", "🌞", "🌻", "🕶️"),
        "moon" to listOf("🌙", "🌚", "⭐"),
        "star" to listOf("⭐", "🌟", "💫", "✨"),
        "music" to listOf("🎵", "🎶", "🎧", "🎤"),
        "guitar" to listOf("🎸", "🎵", "🎶"),
        "song" to listOf("🎵", "🎤", "🎶"),
        "truck" to listOf("🚚", "🚛", "🚗", "🛻"),
        "car" to listOf("🚗", "🚙", "🏎️", "🚕"),
        "race" to listOf("🏎️", "🏁", "🚗"),
        "football" to listOf("🏈", "⚽", "🏆"),
        "soccer" to listOf("⚽", "🥅", "🏆"),
        "baseball" to listOf("⚾", "🧢"),
        "basketball" to listOf("🏀", "⛹️"),
        "beer" to listOf("🍺", "🍻", "🥂"),
        "wine" to listOf("🍷", "🍇", "🥂"),
        "coffee" to listOf("☕", "🫘", "🥐"),
        "tea" to listOf("🍵", "🫖", "☕"),
        "pizza" to listOf("🍕", "🧀"),
        "burger" to listOf("🍔", "🍟"),
        "taco" to listOf("🌮", "🌯"),
        "cake" to listOf("🎂", "🍰", "🧁"),
        "birthday" to listOf("🎂", "🎉", "🎈", "🎁"),
        "christmas" to listOf("🎄", "🎅", "🎁", "⛄"),
        "halloween" to listOf("🎃", "👻", "🦇", "🕷️"),
        "fish" to listOf("🐟", "🐠", "🎣"),
        "bird" to listOf("🐦", "🐤", "🦅", "🕊️"),
        "horse" to listOf("🐴", "🐎", "🏇"),
        "cow" to listOf("🐮", "🐄", "🥛"),
        "pig" to listOf("🐷", "🐽", "🐖"),
        "duck" to listOf("🦆", "🐤"),
        "frog" to listOf("🐸", "🪷"),
        "butterfly" to listOf("🦋", "🌸"),
        "flower" to listOf("🌹", "🌻", "🌷", "🌸"),
        "tree" to listOf("🌲", "🌳", "🍃"),
        "money" to listOf("💰", "💵", "💸", "🤑"),
        "rich" to listOf("💰", "🤑", "👑", "💎"),
        "king" to listOf("👑", "🤴", "♛"),
        "queen" to listOf("👑", "👸", "♕"),
        "angel" to listOf("👼", "😇", "🪽"),
        "ghost" to listOf("👻", "🎃", "💀"),
        "party" to listOf("🎉", "🎊", "🎈", "🥳"),
        "dance" to listOf("💃", "🕺", "🎵"),
        "sleep" to listOf("😴", "💤", "🌙", "🛏️"),
        "tired" to listOf("😩", "🥱", "😴"),
        "happy" to listOf("😊", "😄", "🥳", "🤗"),
        "sad" to listOf("😢", "😭", "😞"),
        "cry" to listOf("😭", "😢", "💧"),
        "laugh" to listOf("😂", "🤣", "😆"),
        "smile" to listOf("😊", "😁", "🙂"),
        "angry" to listOf("😡", "😠", "🤬"),
        "cool" to listOf("😎", "🕶️", "🧊"),
        "beautiful" to listOf("😍", "🌹", "✨", "💖"),
        "pretty" to listOf("😍", "🌸", "💖"),
        "god" to listOf("🙏", "✝️", "👼", "🌟"),
        "pray" to listOf("🙏", "🤲", "✝️"),
        "amen" to listOf("🙏", "✝️", "🤲"),
        "family" to listOf("👨‍👩‍👧‍👦", "🏠", "❤️", "👪"),
        "friend" to listOf("🤝", "❤️", "👬", "🫂"),
        "home" to listOf("🏠", "🏡", "🛋️"),
        "baby" to listOf("👶", "🍼", "🧸"),
        "wedding" to listOf("💍", "👰", "🤵", "💒")
    )

    fun hasPictures(word: String): Boolean = pictures.containsKey(word.lowercase().trim())

    fun offlineGenerate(prompt: String): List<String> {
        val p = prompt.lowercase().trim()
        val out = mutableListOf<String>()
        pictures[p]?.let { out += it }
        if (out.isEmpty()) {
            for ((key, value) in pictures) {
                if (p.contains(key)) out += value
            }
        }
        if (out.isEmpty()) out += listOf("✨", "😀", "🦄", "🌈", "🍩", "💎")
        return out.distinct().take(8)
    }
}
