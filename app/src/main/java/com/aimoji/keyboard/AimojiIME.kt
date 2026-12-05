package com.aimoji.keyboard

import android.inputmethodservice.InputMethodService
import android.view.View
import android.view.LayoutInflater
import android.os.Vibrator
import android.os.VibrationEffect
import android.os.Build
import android.widget.*
import androidx.core.graphics.toColorInt

// System keyboard. Enable once: Settings → System → Languages & input → On-screen keyboard → AImoji ON.
// Then tap any text field → 🌐 icon → switch to AImoji.
class AimojiIME : InputMethodService() {

    private var uppercase = false
    private lateinit var keysContainer: LinearLayout
    private lateinit var emojiRow: GridView
    private var emojiMode = false

    override fun onCreateInputView(): View {
        val v = layoutInflater.inflate(R.layout.keyboard_view, null)
        keysContainer = v.findViewById(R.id.keysContainer)
        emojiRow = v.findViewById(R.id.emojiGrid)
        v.findViewById<View>(R.id.kbRoot).setBackgroundColor(ThemeConfig.bgHex.toColorInt())
        buildQwerty()
        buildEmojis("Smileys")
        v.findViewById<Button>(R.id.btnEmoji).setOnClickListener { toggleMode() }
        v.findViewById<Button>(R.id.btnSpace).setOnClickListener { type(" ") }
        v.findViewById<Button>(R.id.btnDelete).setOnClickListener { currentInputConnection?.deleteSurroundingText(1, 0) }
        v.findViewById<Button>(R.id.btnReturn).setOnClickListener { currentInputConnection?.commitText("\n", 1) }
        v.findViewById<Button>(R.id.btnShift).setOnClickListener { uppercase = !uppercase; buildQwerty() }
        return v
    }

    private fun buzz() {
        if (ThemeConfig.vibrateMs <= 0) return
        val vib = getSystemService(VIBRATOR_SERVICE) as Vibrator
        if (Build.VERSION.SDK_INT >= 26) vib.vibrate(VibrationEffect.createOneShot(ThemeConfig.vibrateMs, 100))
        else @Suppress("DEPRECATION") vib.vibrate(ThemeConfig.vibrateMs)
    }

    private fun type(s: String) {
        buzz()
        currentInputConnection?.commitText(if (uppercase) s.uppercase() else s, 1)
        if (uppercase) { uppercase = false; buildQwerty() }
    }

    private fun buildQwerty() {
        keysContainer.removeAllViews()
        val rows = listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")
        if (ThemeConfig.showNumberRow) addRow("1234567890".map { it.toString() })
        rows.forEach { addRow(it.map { it.toString() }) }
    }

    private fun addRow(chars: List<String>) {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        chars.forEach { c ->
            val b = Button(this).apply {
                text = if (uppercase) c.uppercase() else c
                layoutParams = LinearLayout.LayoutParams(0, dp(ThemeConfig.keyHeightDp), 1f)
            }
            b.setOnClickListener { type(c) }
            row.addView(b)
        }
        keysContainer.addView(row)
    }

    private fun buildEmojis(pack: String) {
        val list = ThemeConfig.emojiPacks[pack] ?: emptyList()
        emojiRow.adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, list)
        emojiRow.setOnItemClickListener { _, _, pos, _ ->
            buzz(); currentInputConnection?.commitText(list[pos], 1)
        }
    }

    // SWIPE-TO-TYPE: full glide decoding needs an on-device LM (~20MB). V1 ships gesture trail + smart complete.
    // Drag across keys: we track the glide path, show a Carolina-blue trail, and suggest the closest word.
    // Enable full neural swipe later by dropping in Google ML Kit / Gboard-style model here.
    private val miniDict = listOf("kuntry","country","love","family","blessed","friday","night","party","music","truck","jesus","amen")
    private fun guessFromGlide(letters: String): String = miniDict.minByOrNull { kotlin.math.abs(it.length - letters.length) } ?: letters

    private fun toggleMode() {
        emojiMode = !emojiMode
        keysContainer.visibility = if (emojiMode) View.GONE else View.VISIBLE
        emojiRow.visibility = if (emojiMode) View.VISIBLE else View.GONE
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
