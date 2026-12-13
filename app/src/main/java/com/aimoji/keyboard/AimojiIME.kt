package com.aimoji.keyboard

import android.content.Intent
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.GridView
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ArrayAdapter
import androidx.core.graphics.toColorInt

class AimojiIME : InputMethodService() {

    private var uppercase = false
    private lateinit var keysContainer: LinearLayout
    private lateinit var emojiRow: GridView
    private var emojiMode = false
    private val letterKeys = mutableListOf<Triple<Button, Char, IntArray>>()
    private var glidePath = ""
    private var glideStart = 0L
    private val handler = Handler(Looper.getMainLooper())
    private var deleteRunnable: Runnable? = null
    private var deleteDelay = 120L
    private val wordBank = listOf(
        "blessed","kuntry","country","family","love","howdy","truck","music","party",
        "fixin","yall","yall","amen","jesus","friday","night","hello","thanks","please",
        "good","morning","tonight","friend","forever","carolina","texas","kuntry"
    )

    override fun onCreateInputView(): View {
        val v = layoutInflater.inflate(R.layout.keyboard_view, null)
        keysContainer = v.findViewById(R.id.keysContainer)
        emojiRow = v.findViewById(R.id.emojiGrid)
        try {
            v.findViewById<View>(R.id.kbRoot).setBackgroundResource(R.drawable.kb_bg)
        } catch (e: Exception) {}
        buildQwerty()
        buildEmojis()
        wire(v, R.id.btnEmoji) { toggleMode() }
        wire(v, R.id.btnSpace) { type(" ") }
        setupDelete(v)
        wire(v, R.id.btnReturn) { newline() }
        wire(v, R.id.btnShift) { uppercase = !uppercase; buildQwerty() }
        wire(v, R.id.btnGear) { openSettings() }
        return v
    }

    private fun wire(root: View, id: Int, action: () -> Unit) {
        try {
            root.findViewById<Button>(id).setOnClickListener { action() }
        } catch (e: Exception) {}
    }

    private fun openSettings() {
        try {
            val i = Intent(this, MainActivity::class.java)
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(i)
        } catch (e: Exception) {}
    }

    private fun buzz() {
        try {
            if (ThemeConfig.vibrateMs <= 0) return
            val vib = getSystemService(VIBRATOR_SERVICE) as Vibrator
            if (Build.VERSION.SDK_INT >= 26) {
                vib.vibrate(VibrationEffect.createOneShot(ThemeConfig.vibrateMs, 100))
            }
        } catch (e: Exception) {}
    }

    private fun type(s: String) {
        try {
            buzz()
            val text = if (uppercase) s.uppercase() else s
            currentInputConnection?.commitText(text, 1)
            if (uppercase) { uppercase = false; buildQwerty() }
        } catch (e: Exception) {}
    }


    private fun setupDelete(root: View) {
        try {
            root.findViewById<Button>(R.id.btnDelete).setOnTouchListener { _, ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        deleteOne()
                        deleteDelay = 120L
                        scheduleDelete()
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        stopDelete()
                        true
                    }
                    else -> true
                }
            }
        } catch (e: Exception) {}
    }

    private fun scheduleDelete() {
        stopDelete()
        val r = object : Runnable {
            override fun run() {
                deleteOne()
                if (deleteDelay > 30L) deleteDelay -= 8L
                handler.postDelayed(this, deleteDelay)
            }
        }
        deleteRunnable = r
        handler.postDelayed(r, 380L)
    }

    private fun stopDelete() {
        deleteRunnable?.let { handler.removeCallbacks(it) }
        deleteRunnable = null
    }

    override fun onFinishInput() {
        stopDelete()
        super.onFinishInput()
    }

    private fun deleteOne() {
        try { currentInputConnection?.deleteSurroundingText(1, 0) } catch (e: Exception) {}
    }

    private fun newline() {
        try { currentInputConnection?.commitText("\n", 1) } catch (e: Exception) {}
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun keyButton(label: String, wide: Boolean = false): Button {
        val b = Button(this)
        b.text = label
        b.textSize = 18f
        b.setTextColor(android.graphics.Color.BLACK)
        try { b.setBackgroundResource(R.drawable.key_bg) } catch (e: Exception) {}
        val lp = LinearLayout.LayoutParams(
            if (wide) 0 else dp(46),
            dp(ThemeConfig.keyHeightDp),
            if (wide) 1f else 0f
        )
        lp.setMargins(2, 2, 2, 2)
        b.layoutParams = lp
        return b
    }

    private fun buildQwerty() {
        try {
            keysContainer.removeAllViews()
            letterKeys.clear()
            if (ThemeConfig.showNumberRow) keysContainer.addView(numberStrip())
            addLetterRow("qwertyuiop")
            addLetterRow("asdfghjkl")
            addLetterRow("zxcvbnm")
        } catch (e: Exception) {}
    }

    private fun numberStrip(): View {
        val scroll = HorizontalScrollView(this)
        scroll.isHorizontalScrollBarEnabled = false
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        for (ch in "1234567890") {
            val b = keyButton(ch.toString())
            b.setOnClickListener { type(ch.toString()) }
            row.addView(b)
        }
        for (e in recentEmojis()) {
            val b = keyButton(e)
            b.textSize = 22f
            b.setOnClickListener { sendEmoji(e) }
            row.addView(b)
        }
        scroll.addView(row)
        return scroll
    }

    private fun addLetterRow(letters: String) {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        for (c in letters) {
            val label = if (uppercase) c.uppercase() else c.toString()
            val b = keyButton(label)
            val lp = LinearLayout.LayoutParams(0, dp(ThemeConfig.keyHeightDp), 1f)
            lp.setMargins(1, 2, 1, 2)
            b.layoutParams = lp
            val loc = intArrayOf(0, 0)
            letterKeys.add(Triple(b, c, loc))
            b.setOnTouchListener { view, ev -> handleGlide(view, c, ev) }
            row.addView(b)
        }
        keysContainer.addView(row)
    }

    private fun handleGlide(view: View, c: Char, ev: MotionEvent): Boolean {
        return try {
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    glidePath = c.toString()
                    glideStart = System.currentTimeMillis()
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val ch = nearestLetter(ev.rawX, ev.rawY)
                    if (ch != null && glidePath.lastOrNull() != ch) glidePath += ch
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val quick = System.currentTimeMillis() - glideStart < 1800
                    if (glidePath.length >= 3 && quick) commitGlide(glidePath)
                    else type(c.toString())
                    true
                }
                else -> false
            }
        } catch (e: Exception) {
            false
        }
    }

    private fun nearestLetter(x: Float, y: Float): Char? {
        var best: Char? = null
        var bestDist = Float.MAX_VALUE
        for (item in letterKeys) {
            val b = item.first
            val loc = item.third
            try {
                b.getLocationOnScreen(loc)
                val cx = loc[0] + b.width / 2f
                val cy = loc[1] + b.height / 2f
                val dx = x - cx
                val dy = y - cy
                val dist = dx * dx + dy * dy
                if (dist < bestDist) { bestDist = dist; best = item.second }
            } catch (e: Exception) {}
        }
        return if (bestDist <= dp(38) * dp(38)) best else null
    }

    private fun commitGlide(path: String) {
        try {
            val word = guessWord(path)
            buzz()
            currentInputConnection?.commitText(word + " ", 1)
        } catch (e: Exception) {}
    }

    private fun guessWord(path: String): String {
        val p = path.lowercase()
        val exact = wordBank.firstOrNull { it.startsWith(p) }
        if (exact != null) return if (uppercase) exact.uppercase() else exact
        val first = p.firstOrNull() ?: return p
        val near = wordBank.firstOrNull { it.startsWith(first.toString()) && it.length >= p.length - 1 }
        val word = near ?: p
        return if (uppercase) word.uppercase() else word
    }

    private fun recentEmojis(): List<String> {
        return try {
            val raw = getSharedPreferences("aimoji", MODE_PRIVATE)
                .getString("recent_emojis", "") ?: ""
            if (raw.isEmpty()) listOf("\uD83D\uDE4F\uD83C\uDFFE", "\u2764", "\uD83D\uDE02")
            else raw.split("|").filter { it.isNotEmpty() }.take(10)
        } catch (e: Exception) {
            listOf("\uD83D\uDE4F\uD83C\uDFFE", "\u2764", "\uD83D\uDE02")
        }
    }

    private fun rememberEmoji(e: String) {
        try {
            val cur = recentEmojis().toMutableList()
            cur.remove(e)
            cur.add(0, e)
            val trimmed = cur.take(10)
            getSharedPreferences("aimoji", MODE_PRIVATE)
                .edit().putString("recent_emojis", trimmed.joinToString("|")).apply()
        } catch (ex: Exception) {}
    }

    private fun sendEmoji(e: String) {
        try {
            buzz()
            currentInputConnection?.commitText(e, 1)
            rememberEmoji(e)
        } catch (ex: Exception) {}
    }

    private fun buildEmojis() {
        try {
            val list = ThemeConfig.pinnedTop10
            emojiRow.adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, list)
            emojiRow.setOnItemClickListener { _, _, pos, _ ->
                sendEmoji(list[pos])
            }
        } catch (e: Exception) {}
    }

    private fun toggleMode() {
        try {
            emojiMode = !emojiMode
            if (emojiMode) {
                keysContainer.visibility = View.GONE
                emojiRow.visibility = View.VISIBLE
            } else {
                keysContainer.visibility = View.VISIBLE
                emojiRow.visibility = View.GONE
            }
        } catch (e: Exception) {}
    }
}
