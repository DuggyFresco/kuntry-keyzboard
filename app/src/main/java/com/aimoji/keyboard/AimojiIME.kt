package com.aimoji.keyboard

import android.inputmethodservice.InputMethodService
import android.view.View
import android.os.Vibrator
import android.os.VibrationEffect
import android.os.Build
import android.widget.*
import androidx.core.graphics.toColorInt

// Kuntry Keyzboard system keyboard.
// Settings -> System -> Languages & input -> On-screen keyboard -> Kuntry ON.
class AimojiIME : InputMethodService() {

    private var uppercase = false
    private lateinit var keysContainer: LinearLayout
    private lateinit var emojiRow: GridView
    private var emojiMode = false

    override fun onCreateInputView(): View {
        val v = layoutInflater.inflate(R.layout.keyboard_view, null)
        keysContainer = v.findViewById(R.id.keysContainer)
        emojiRow = v.findViewById(R.id.emojiGrid)
        try {
            v.findViewById<View>(R.id.kbRoot)
                .setBackgroundColor(ThemeConfig.bgHex.toColorInt())
        } catch (e: Exception) {}
        buildQwerty()
        buildEmojis()
        v.findViewById<Button>(R.id.btnEmoji).setOnClickListener { toggleMode() }
        v.findViewById<Button>(R.id.btnSpace).setOnClickListener { type(" ") }
        v.findViewById<Button>(R.id.btnDelete).setOnClickListener {
            try {
                currentInputConnection?.deleteSurroundingText(1, 0)
            } catch (e: Exception) {}
        }
        v.findViewById<Button>(R.id.btnReturn).setOnClickListener {
            try {
                currentInputConnection?.commitText("\n", 1)
            } catch (e: Exception) {}
        }
        v.findViewById<Button>(R.id.btnShift).setOnClickListener {
            uppercase = !uppercase
            buildQwerty()
        }
        return v
    }

    private fun buzz() {
        try {
            if (ThemeConfig.vibrateMs <= 0) return
            val vib = getSystemService(VIBRATOR_SERVICE) as Vibrator
            if (Build.VERSION.SDK_INT >= 26) {
                vib.vibrate(VibrationEffect.createOneShot(ThemeConfig.vibrateMs, 100))
            }
        } catch (e: Exception) {}
    }

    private fun type(s: String) {
        try {
            buzz()
            val text = if (uppercase) s.uppercase() else s
            currentInputConnection?.commitText(text, 1)
            if (uppercase) {
                uppercase = false
                buildQwerty()
            }
        } catch (e: Exception) {}
    }

    private fun buildQwerty() {
        try {
            keysContainer.removeAllViews()
            if (ThemeConfig.showNumberRow) {
                addRow("1234567890".map { it.toString() })
            }
            addRow("qwertyuiop".map { it.toString() })
            addRow("asdfghjkl".map { it.toString() })
            addRow("zxcvbnm".map { it.toString() })
        } catch (e: Exception) {}
    }

    private fun addRow(chars: List<String>) {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        for (c in chars) {
            val b = Button(this)
            b.text = if (uppercase) c.uppercase() else c
            b.layoutParams = LinearLayout.LayoutParams(
                0,
                dp(ThemeConfig.keyHeightDp),
                1f
            )
            b.textSize = 18f
            try {
                b.setBackgroundColor(ThemeConfig.accentHex.toColorInt())
                b.setTextColor(android.graphics.Color.BLACK)
            } catch (e: Exception) {}
            b.setOnClickListener { type(c) }
            row.addView(b)
        }
        keysContainer.addView(row)
    }

    private fun buildEmojis() {
        try {
            val list = ThemeConfig.pinnedTop10
            emojiRow.adapter =
                ArrayAdapter(this, android.R.layout.simple_list_item_1, list)
            emojiRow.setOnItemClickListener { _, _, pos, _ ->
                try {
                    buzz()
                    currentInputConnection?.commitText(list[pos], 1)
                } catch (e: Exception) {}
            }
        } catch (e: Exception) {}
    }

    private fun toggleMode() {
        try {
            emojiMode = !emojiMode
            if (emojiMode) {
                keysContainer.visibility = View.GONE
                emojiRow.visibility = View.VISIBLE
            } else {
                keysContainer.visibility = View.VISIBLE
                emojiRow.visibility = View.GONE
            }
        } catch (e: Exception) {}
    }

    private fun dp(v: Int): Int {
        return (v * resources.displayMetrics.density).toInt()
    }
}
