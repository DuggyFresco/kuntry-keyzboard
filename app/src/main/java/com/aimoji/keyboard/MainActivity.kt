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
        root.addView(TextView(this).apply { text = "Kuntry Keyzboard"; textSize = 22f })
        val enable = Button(this).apply { text = "1 Enable keyboard" }
        enable.setOnClickListener { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) }
        val switcher = Button(this).apply { text = "2 Switch to Kuntry" }
        switcher.setOnClickListener { (getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager).showInputMethodPicker() }
        root.addView(enable); root.addView(switcher)
        root.addView(TextView(this).apply { text = "AI Emoji (offline)"; textSize = 18f })
        val prompt = EditText(this).apply { hint = "e.g. happy cat"; setText("happy cat") }
        root.addView(prompt)
        val grid = GridLayout(this).apply { columnCount = 4 }
        root.addView(grid)
        val gen = Button(this).apply { text = "Generate" }
        gen.setOnClickListener {
            val results = AiEngine.offlineGenerate(prompt.text.toString())
            grid.removeAllViews()
            for (e in results) {
                val b = Button(this).apply { text = e; textSize = 26f }
                b.setOnClickListener {
                    (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("e", e))
                    Toast.makeText(this, e + " copied", Toast.LENGTH_SHORT).show()
                }
                grid.addView(b)
            }
        }
        root.addView(gen)
        setContentView(ScrollView(this).apply { addView(root) })
    }
}
