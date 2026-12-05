package com.aimoji.keyboard

import android.inputmethodservice.InputMethodService
import android.view.View
import android.widget.Button
import android.widget.LinearLayout

class AimojiIME : InputMethodService() {
    override fun onCreateInputView(): View {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val b1 = Button(this).apply { text = "Kuntry" }
        b1.setOnClickListener { currentInputConnection?.commitText("Kuntry ", 1) }
        val b2 = Button(this).apply { text = "emoji" }
        b2.setOnClickListener { currentInputConnection?.commitText("\uD83D\uDE00", 1) }
        val b3 = Button(this).apply { text = "space" }
        b3.setOnClickListener { currentInputConnection?.commitText(" ", 1) }
        val b4 = Button(this).apply { text = "del" }
        b4.setOnClickListener { currentInputConnection?.deleteSurroundingText(1, 0) }
        row.addView(b1); row.addView(b2); row.addView(b3); row.addView(b4)
        return row
    }
}
