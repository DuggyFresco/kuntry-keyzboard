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
        try {
            v.findViewById<View>(R.id.kbRoot).setBackgroundColor(ThemeConfig.bgHex.toColorInt())
        } catch (e: Exception) {}
        buildQwerty()
        buildEmojis()
        try {
            val be = v.findViewById<Button>(R.id.btnEmoji)
            be.text = "\uD83D\uDE00"
            be.setBackgroundResource(R.drawable.key_bg)
            val bs = v.findViewById<Button>(R.id.btnShift)
            bs.text = "\u21E7"
            bs.setBackgroundResource(R.drawable.key_bg)
            val bd = v.findViewById<Button>(R.id.btnDelete)
            bd.text = "\u232B"
            bd.setBackgroundResource(R.drawable.key_bg)
            val br = v.findViewById<Button>(R.id.btnReturn)
            br.text = "\u23CE"
            br.setBackgroundResource(R.drawable.key_action_bg)
            v.findViewById<Button>(R.id.btnSpace).setBackgroundResource(R.drawable.key_bg)
            v.findViewById<View>(R.id.kbRoot).setBackgroundResource(R.drawable.kb_bg)
        } catch (e: Exception) {}
        v.findViewById<Button>(R.id.btnEmoji).setOnClickListener { toggleMode() }
        v.findViewById<Button>(R.id.btnSpace).setOnClickListener { type(" ") }
        v.findViewById<Button>(R.id.btnDelete).setOnClickListener {
            try { currentInputConnection?.deleteSurroundingText(1, 0) } catch (e: Exception) {}
        }
        v.findViewById<Button>(R.id.btnReturn).setOnClickListener {
            try { currentInputConnection?.commitText("\n", 1) } catch (e: Exception) {}
        }
        v.findViewById<Button>(R.id.btnShift).setOnClickListener {
            uppercase = !uppercase
            buildQwerty()
        }
