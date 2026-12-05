package com.aimoji.keyboard

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

// Personal customization + AI Emoji screen — everything stays on your phone.
class MainActivity : AppCompatActivity() {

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
            grid.removeAllViews()
            results.forEach { e ->
                val b = Button(this).apply { text = e; textSize = 26f }
                b.setOnClickListener {
                    copy(e)
                    AiEngine.saveFavorite(this, e)
                    Toast.makeText(this, "$e copied + saved to ❤ Favorites in keyboard", Toast.LENGTH_SHORT).show()
                }
                grid.addView(b)
            }
        }
        root.addView(gen)

        // Optional online image AI
        root.addView(TextView(this).apply { text = "\nOptional: real image-AI (needs your own key)"; textSize = 14f })
        val endpoint = EditText(this).apply { hint = "https://your-server/generate (optional)" }
        val key = EditText(this).apply { hint = "API key (stored only on phone)" }
        root.addView(endpoint); root.addView(key)
        val onlineBtn = Button(this).apply { text = "Generate online (advanced)" }
        onlineBtn.setOnClickListener {
            lifecycleScope.launch {
                val r = AiEngine.onlineGenerate(prompt.text.toString(), endpoint.text.toString(), key.text.toString())
                Toast.makeText(this@MainActivity, if (r.isEmpty()) "Online failed — check URL/key. Offline still works." else "Got ${r.size}: ${r.take(4)}", Toast.LENGTH_LONG).show()
            }
        }
        root.addView(onlineBtn)

        root.addView(TextView(this).apply {
            text = "\nPrivacy: offline AI never uses internet. Online only contacts YOUR endpoint. Favorites live in keyboard under ❤."
            textSize = 12f
        })
        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun copy(s: String) {
        (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
            .setPrimaryClip(ClipData.newPlainText("emoji", s))
    }
}
