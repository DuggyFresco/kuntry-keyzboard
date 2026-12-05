package com.aimoji.keyboard

import android.inputmethodservice.InputMethodService
import android.view.View
import android.os.Vibrator
import android.os.VibrationEffect
import android.os.Build
import android.widget.*
import androidx.core.graphics.toColorInt

class AimojiIME : InputMethodService() {
    private var uppercase = false
    private lateinit var keysContainer: LinearLayout
    private lateinit var emojiRow: GridView
    private var emojiMode = false
    override fun onCreateInputView(): View {
        val v = layoutInflater.inflate(R.layout.keyboard_view, null)
        keysContainer = v.findViewById(R.id.keysContainer)
        emojiRow = v.findViewById(R.id.emojiGrid)
        try { v.findViewById<View>(R.id.kbRoot).setBackgroundColor(ThemeConfig.bgHex.toColorInt()) } catch (e: Exception) {}
        buildQwerty()
        buildEmojis()
        v.findViewById<Button>(R.id.btnEmoji).setOnClickListener { toggleMode() }
        v.findViewById<Button>(R.id.btnSpace).setOnClickListener { type(" ") }
        v.findViewById<Button>(R.id.btnDelete).setOnClickListener { try { currentInputConnection?.deleteSurroundingText(1, 0) } catch (e: Exception) {} }
        v.findViewById<Button>(R.id.btnReturn).setOnClickListener { try { currentInputConnection?.commitText("\n", 1) } catch (e: Exception) {} }
        v.findViewById<Button>(R.id.btnShift).setOnClickListener { uppercase = !uppercase; buildQwerty() }
        return v
    }
    private fun buzz() {
        try {
            if (ThemeConfig.vibrateMs <= 0) return
            val vib = getSystemService(VIBRATOR_SERVICE) as Vibrator
            if (Build.VERSION.SDK_INT >= 26) vib.vibrate(VibrationEffect.createOneShot(ThemeConfig.vibrateMs, 100))
        } catch (e: Exception) {}
    }
    private fun type(s: String) {
        try {
            buzz()
            currentInputConnection?.commitText(if (uppercase) s.uppercase() else s, 1)
            if (uppercase) { uppercase = false; buildQwerty() }
        } catch (e: Exception) {}
    }
    private fun buildQwerty() {
        try {
            keysContainer.removeAllViews()
            if (ThemeConfig.showNumberRow) addRow("1234567890".map { it.toString() })
            for (r in listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")) addRow(r.map { it.toString() })
        } catch (e: Exception) {}
    }
    private fun addRow(chars: List<String>) {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        for (c in chars) {
            val b = Button(this).apply { text = if (uppercase) c.uppercase() else c; layoutParams = LinearLayout.LayoutParams(0, dp(58), 1f) }
            b.setOnClickListener { type(c) }
            row.addView(b)
        }
        keysContainer.addView(row)
    }
    private fun buildEmojis() {
        try {
            val list = ThemeConfig.pinnedTop10
            emojiRow.adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, list)
            emojiRow.setOnItemClickListener { _, _, pos, _ -> try { currentInputConnection?.commitText(list[pos], 1) } catch (e: Exception) {} }
        } catch (e: Exception) {}
    }
    private fun toggleMode() {
        try {
            emojiMode = !emojiMode
            keysContainer.visibility = if (emojiMode) View.GONE else View.VISIBLE
            emojiRow.visibility = if (emojiMode) View.VISIBLE else View.GONE
        } catch (e: Exception) {}
    }
    private fun dp(v: Int): Int { return (v * resources.displayMetrics.density).toInt() }
}
