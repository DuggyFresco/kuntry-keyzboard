package com.aimoji.keyboard

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.inputmethod.InputMethodManager
import android.widget.*

class MainActivity : Activity() {
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(18), dp(16), dp(18), dp(18))
        background = GradientDrawable().apply {
            cornerRadius = dp(18).toFloat()
            setColor(Color.parseColor("#151515"))
            setStroke(dp(1), Color.parseColor("#2A2A2A"))
        }
        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        lp.bottomMargin = dp(14)
        layoutParams = lp
    }

    private fun heading(text: String): TextView = TextView(this).apply {
        this.text = text
        textSize = 17f
        setTextColor(Color.WHITE)
        setPadding(0, 0, 0, dp(8))
    }

    private fun body(text: String): TextView = TextView(this).apply {
        this.text = text
        textSize = 13f
        setTextColor(Color.parseColor("#B8C4CC"))
        setPadding(0, 0, 0, dp(10))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ThemeConfig.load(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(26), dp(18), dp(26))
            setBackgroundColor(Color.parseColor(ThemeConfig.bgHex))
        }

        root.addView(TextView(this).apply {
            text = "Kuntry Keyzboard"
            textSize = 27f
            setTextColor(Color.WHITE)
        })
        root.addView(TextView(this).apply {
            text = "Serious typing. Playful expression. Kuntry in every pixel."
            textSize = 14f
            setTextColor(Color.parseColor(ThemeConfig.accent2Hex))
            setPadding(0, dp(2), 0, dp(18))
        })

        val setup = card()
        setup.addView(heading("1. Turn on the keyboard"))
        setup.addView(body("Enable Kuntry Keyzboard in your phone's keyboard settings, then switch to it in any text box."))
        val enable = Button(this).apply {
            text = "Open keyboard settings"
            setTextColor(Color.parseColor("#0A0A0A"))
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor(ThemeConfig.accentHex))
            }
        }
        enable.setOnClickListener { startActivity(android.content.Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) }
        setup.addView(enable)
        val switch = Button(this).apply {
            text = "Switch keyboard"
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#2A2A2A"))
            }
        }
        switch.setOnClickListener {
            (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
        }
        setup.addView(switch)
        root.addView(setup)

        val size = card()
        size.addView(heading("Keyboard size"))
        size.addView(body("Bigger keys are easier to hit. Changes apply the next time the keyboard opens."))
        val heightLabel = TextView(this).apply { textSize = 14f; setTextColor(Color.WHITE) }
        fun showHeight() { heightLabel.text = "Key height: ${ThemeConfig.keyHeightDp}dp" }
        showHeight()
        size.addView(heightLabel)
        val heightBar = SeekBar(this).apply { max = 44; progress = ThemeConfig.keyHeightDp - 44 }
        heightBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                ThemeConfig.keyHeightDp = 44 + p
                showHeight()
                ThemeConfig.save(this@MainActivity)
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
        size.addView(heightBar)
        val radiusLabel = TextView(this).apply { textSize = 14f; setTextColor(Color.WHITE) }
        fun showRadius() { radiusLabel.text = "Key shape: ${ThemeConfig.keyRadiusDp}dp corners" }
        showRadius()
        size.addView(radiusLabel)
        val radiusBar = SeekBar(this).apply { max = 26; progress = ThemeConfig.keyRadiusDp }
        radiusBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                ThemeConfig.keyRadiusDp = p
                showRadius()
                ThemeConfig.save(this@MainActivity)
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
        size.addView(radiusBar)
        root.addView(size)

        val toneCard = card()
        toneCard.addView(heading("Emoji skin tone"))
        toneCard.addView(body("Applies to hand and people emojis. Default keeps the standard yellow."))
        val toneRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val toneLabels = listOf(
            "Default" to "\uD83D\uDC4B", "Light" to "\uD83D\uDC4B\uD83C\uDFFB",
            "Med-Light" to "\uD83D\uDC4B\uD83C\uDFFC", "Medium" to "\uD83D\uDC4B\uD83C\uDFFD",
            "Med-Dark" to "\uD83D\uDC4B\uD83C\uDFFE", "Dark" to "\uD83D\uDC4B\uD83C\uDFFF"
        )
        val toneButtons = mutableListOf<Button>()
        fun refreshToneButtons() {
            toneButtons.forEachIndexed { idx, btn ->
                btn.background = GradientDrawable().apply {
                    cornerRadius = dp(10).toFloat()
                    setColor(Color.parseColor(if (idx == ThemeConfig.emojiTone) "#2E5F7A" else "#222222"))
                    setStroke(dp(1), Color.parseColor(if (idx == ThemeConfig.emojiTone) "#87CEEB" else "#3A3A3A"))
                }
            }
        }
        for ((idx, pair) in toneLabels.withIndex()) {
            val b = Button(this).apply {
                text = pair.second
                textSize = 18f
                setPadding(0, 0, 0, 0)
                layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f).apply { setMargins(dp(2), dp(2), dp(2), dp(2)) }
            }
            b.setOnClickListener {
                ThemeConfig.emojiTone = idx
                ThemeConfig.save(this@MainActivity)
                refreshToneButtons()
            }
            toneButtons.add(b)
            toneRow.addView(b)
        }
        refreshToneButtons()
        toneCard.addView(toneRow)
        root.addView(toneCard)

        val clipCard = card()
        clipCard.addView(heading("Clipboard history"))
        clipCard.addView(body("Off by default. When on, the clipboard panel keeps up to 12 recent items and up to 20 pins on this device. It never saves text copied while you are in a password field or a field marked private. Turning this off clears saved history and pins."))
        val clipSwitch = Switch(this).apply {
            text = "Save clipboard history on this device"
            textSize = 14f
            setTextColor(Color.WHITE)
            isChecked = ThemeConfig.clipboardHistoryEnabled
        }
        clipSwitch.setOnCheckedChangeListener { _, checked ->
            ThemeConfig.clipboardHistoryEnabled = checked
            ThemeConfig.save(this)
            if (!checked) {
                getSharedPreferences("aimoji", MODE_PRIVATE).edit()
                    .remove("clip_history").remove("clip_pinned").apply()
            }
            Toast.makeText(
                this,
                if (checked) "Clipboard history on" else "Clipboard history off - saved history cleared",
                Toast.LENGTH_SHORT
            ).show()
        }
        clipCard.addView(clipSwitch)
        root.addView(clipCard)

        val colors = card()
        colors.addView(heading("Colors"))
        colors.addView(body("Pick a Kuntry palette. Your keyboard updates the next time it opens."))
        val row = GridLayout(this).apply { columnCount = 3 }
        for ((name, pair) in ThemeConfig.themes) {
            val b = Button(this).apply {
                text = name
                textSize = 10f
                setTextColor(Color.WHITE)
                setPadding(dp(2), 0, dp(2), 0)
                background = GradientDrawable().apply {
                    cornerRadius = dp(10).toFloat()
                    setColor(Color.parseColor(pair.second))
                }
                val lp = GridLayout.LayoutParams()
                lp.width = 0
                lp.height = dp(52)
                lp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                lp.rowSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                lp.setMargins(dp(3), dp(3), dp(3), dp(3))
                layoutParams = lp
            }
            b.setOnClickListener {
                ThemeConfig.bgHex = pair.first
                ThemeConfig.accentHex = pair.second
                ThemeConfig.save(this)
                Toast.makeText(this, "$name selected", Toast.LENGTH_SHORT).show()
                recreate()
            }
            row.addView(b)
        }
        colors.addView(row)
        val more = Button(this).apply {
            text = "More colors"
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#2A2A2A"))
            }
        }
        more.setOnClickListener { startActivity(android.content.Intent(this, ColorsActivity::class.java)) }
        colors.addView(more)
        root.addView(colors)

        val test = card()
        test.addView(heading("Try your keyboard"))
        test.addView(body("Tap below to test the keys, size, and shape."))
        test.addView(EditText(this).apply {
            hint = "Type here..."
            minLines = 3
            gravity = Gravity.TOP
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#77828A"))
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#0A0A0A"))
                setStroke(dp(1), Color.parseColor("#333333"))
            }
            setPadding(dp(12), dp(12), dp(12), dp(12))
        })
        root.addView(test)

        val diag = card()
        diag.addView(heading("Swipe diagnostics"))
        diag.addView(body("Swipe a word, then share the last trace with support to improve recognition."))
        val share = Button(this).apply {
            text = "Share last swipe trace"
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#2A2A2A"))
            }
        }
        share.setOnClickListener {
            val trace = getSharedPreferences("aimoji", Context.MODE_PRIVATE)
                .getString("last_swipe_trace", "")
            if (trace.isNullOrEmpty()) {
                Toast.makeText(this, "No swipe recorded yet", Toast.LENGTH_SHORT).show()
            } else {
                val i = android.content.Intent(android.content.Intent.ACTION_SEND)
                i.type = "text/plain"
                i.putExtra(android.content.Intent.EXTRA_SUBJECT, "Kuntry Keyzboard swipe trace")
                i.putExtra(android.content.Intent.EXTRA_TEXT, trace)
                startActivity(android.content.Intent.createChooser(i, "Share swipe trace"))
            }
        }
        diag.addView(share)
        root.addView(diag)

        root.addView(TextView(this).apply {
            text = "Kuntry Keyzboard ${appVersionLabel()}  •  Your typing stays on your phone."
            textSize = 11f
            setTextColor(Color.parseColor("#77828A"))
            gravity = Gravity.CENTER
            setPadding(0, dp(10), 0, dp(10))
        })
        val scrollRoot = ScrollView(this)
        scrollRoot.addView(root)
        try {
            androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(scrollRoot) { view, insets ->
                val bars = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars())
                view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
                insets
            }
            androidx.core.view.ViewCompat.requestApplyInsets(scrollRoot)
        } catch (e: Exception) {}
        setContentView(scrollRoot)
    }

    // Read the installed build instead of a hardcoded label, so Settings always matches the APK.
    private fun appVersionLabel(): String = try {
        val pm = packageManager
        val info = if (android.os.Build.VERSION.SDK_INT >= 33) {
            pm.getPackageInfo(packageName, android.content.pm.PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(packageName, 0)
        }
        val name = info.versionName ?: ""
        val code = if (android.os.Build.VERSION.SDK_INT >= 28) {
            info.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }
        if (name.isEmpty()) code.toString() else "$name ($code)"
    } catch (e: Exception) {
        ""
    }
}
