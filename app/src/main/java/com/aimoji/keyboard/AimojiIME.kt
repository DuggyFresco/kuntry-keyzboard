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
