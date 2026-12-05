package com.aimoji.keyboard

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.*

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(32,48,32,32) }
        root.addView(TextView(this).apply { text = "Kuntry Keyzboard"; textSize = 24f })
        root.addView(TextView(this).apply { text = "Carolina blue / Black / Red - dark-tone default"; textSize = 13f })
        val enable = Button(this).apply { text = "1 Enable keyboard" }
        enable.setOnClickListener { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) }
        val switcher = Button(this).apply { text = "2 Switch to Kuntry" }
        switcher.setOnClickListener { (getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager).showInputMethodPicker() }
        root.addView(enable); root.addView(switcher)
        root.addView(TextView(this).apply { text = "\nPinned Top 10 (dark-tone):"; textSize = 16f })
        val pin = GridLayout(this).apply { columnCount = 5 }
        for (e in ThemeConfig.pinnedTop10) {
            val b = Button(this).apply { text = e; textSize = 24f }
            b.setOnClickListener { (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("e", e)); Toast.makeText(this, e+" copied", Toast.LENGTH_SHORT).show() }
            pin.addView(b)
        }
        root.addView(pin)
        root.addView(TextView(this).apply { text = "\nAI Emoji (offline):"; textSize = 16f })
        val prompt = EditText(this).apply { hint = "happy cat"; setText("happy cat") }
        root.addView(prompt)
        val grid = GridLayout(this).apply { columnCount = 4 }
        root.addView(grid)
        val gen = Button(this).apply { text = "Generate" }
        gen.setOnClickListener {
            val results = AiEngine.offlineGenerate(prompt.text.toString())
            grid.removeAllViews()
            for (e in results) {
                val b = Button(this).apply { text = e; textSize = 24f }
                b.setOnClickListener { (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("e", e)); Toast.makeText(this, e+" copied", Toast.LENGTH_SHORT).show() }
                grid.addView(b)
            }
        }
        root.addView(gen)
        root.addView(TextView(this).apply { text = "\nThemes: Carolina / Sky / Kuntry Red"; textSize = 14f })
        val themes = GridLayout(this).apply { columnCount = 3 }
        for ((name, pair) in ThemeConfig.themes) {
            val b = Button(this).apply { text = name; textSize = 12f }
            b.setOnClickListener { ThemeConfig.bgHex = pair.first; ThemeConfig.accentHex = pair.second; Toast.makeText(this, name+" theme set - reopen keyboard to see", Toast.LENGTH_LONG).show() }
            themes.addView(b)
        }
        root.addView(themes)
        setContentView(ScrollView(this).apply { addView(root) })
    }
}
