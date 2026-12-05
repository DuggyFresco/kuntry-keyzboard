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
        try { return safeView() } catch (e: Exception) { android.util.Log.e("Kuntry","IME crash", e) }
        return layoutInflater.inflate(android.R.layout.simple_list_item_1, null)
    }
    private fun safeView(): View {
        val v = layoutInflater.inflate(R.layout.keyboard_view, null)
        keysContainer = v.findViewById(R.id.keysContainer)
        emojiRow = v.findViewById(R.id.emojiGrid)
        v.findViewById<View>(R.id.kbRoot).setBackgroundColor(ThemeConfig.bgHex.toColorInt())
        buildQwerty()
        buildEmojis("Popular")
        v.findViewById<Button>(R.id.btnEmoji).setOnClickListener { toggleMode() }
        v.findViewById<Button>(R.id.btnSpace).setOnClickListener { type(" ") }
        v.findViewById<Button>(R.id.btnDelete).setOnClickListener { currentInputConnection?.deleteSurroundingText(1, 0) }
        v.findViewById<Button>(R.id.btnReturn).setOnClickListener { currentInputConnection?.commitText("\n", 1) }
        v.findViewById<Button>(R.id.btnShift).setOnClickListener { uppercase = !uppercase; buildQwerty() }
        return v
    }


    private fun buzz() {
