package com.aimoji.keyboard


import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.*
import android.app.Activity
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch


// Personal customization + AI Emoji screen — everything stays on your phone.
class MainActivity : Activity() {


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(32, 48, 32, 32) }


        root.addView(TextView(this).apply { text = "✨ ${ThemeConfig.appName} — Your Keyboard"; textSize = 22f })
        val enable = Button(this).apply { text = "1️⃣ Enable keyboard" }
        enable.setOnClickListener { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) }
        val switcher = Button(this).apply { text = "2️⃣ Switch to AImoji" }
        switcher.setOnClickListener { (getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager).showInputMethodPicker() }
        root.addView(enable); root.addView(switcher)


        // ── AI EMOJI ──
        root.addView(TextView(this).apply { text = "\n✨ AI Emoji (offline, private)"; textSize = 18f })
        val prompt = EditText(this).apply { hint = "e.g. happy robot cat"; setText("happy robot cat") }
        root.addView(prompt)
        val grid = GridLayout(this).apply { columnCount = 4 }
        root.addView(grid)
        val gen = Button(this).apply { text = "Generate ✨" }
        gen.setOnClickListener {
            val results = AiEngine.offlineGenerate(prompt.text.toString())
