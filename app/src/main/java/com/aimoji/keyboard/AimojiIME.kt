package com.aimoji.keyboard

import android.content.Intent
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.StateListDrawable
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.GridView
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import androidx.core.graphics.toColorInt

class AimojiIME : InputMethodService() {

    private var uppercase = false
    private var shiftLocked = false
    private var symbolsMode = false
    private var lastSpaceTime = 0L
    private var lastWasSpace = false
    private var editorAction: Int = 0
    private var multiLineField: Boolean = false
    private var noEnterAction: Boolean = false
    private val learnedWords = mutableSetOf<String>()
    private lateinit var keysContainer: LinearLayout
    private lateinit var emojiRow: GridView
    private var emojiMode = false
    private var clipScroll: ScrollView? = null
    private var clipInner: LinearLayout? = null
    private var clipMode = false
    private var clipListenerRegistered = false
    private var rootView: View? = null
    private var feedbackView: KeyFeedbackDrawable? = null
    private var feedbackClearRun: Runnable? = null
    private var suggestRow: LinearLayout? = null
    private var lastWordLen = 0
    private var preview: PopupWindow? = null
    private var previewChar: Char? = null

    private val letterKeys = mutableListOf<Triple<Button, Char, IntArray>>()
    private var glidePath = ""
    private var glideStart = 0L
    private val glidePoints = mutableListOf<FloatArray>()
    private var glideEndChar: Char? = null
    private var glideLastX = 0f
    private var glideLastY = 0f

    private val handler = Handler(Looper.getMainLooper())
    private var deleteRunnable: Runnable? = null
    private var deleteHeld = false
    private var deleteDelay = 95L

    private val dictionary by lazy { (Words.list + wordBank).distinct() }

    private val wordBank = listOf(
        "blessed", "kuntry", "country", "family", "love", "howdy", "truck", "music",
        "party", "fixin", "yall", "amen", "jesus", "friday", "night", "hello", "thanks",
        "please", "good", "morning", "tonight", "friend", "forever", "carolina", "texas",
        "hi", "me", "go", "my", "we", "he", "be", "do", "so", "to", "up", "us", "it", "is",
        "in", "on", "at", "as", "an", "or", "of", "if", "no", "by", "oh", "ok",
        "let's", "don't", "can't", "won't", "isn't", "i'm", "you're", "we're",
        "they're", "i'll", "we'll", "that's", "it's", "you'll", "he's", "she's"
    )

    override fun onCreateInputView(): View {
        val v = layoutInflater.inflate(R.layout.keyboard_view, null)
        rootView = v
        applyEdgeToEdgeInsets(v)
        keysContainer = v.findViewById(R.id.keysContainer)
        emojiRow = v.findViewById(R.id.emojiGrid)
        ThemeConfig.load(this)
        try {
            learnedWords.addAll(getSharedPreferences("aimoji", MODE_PRIVATE).getStringSet("swipe_learned", emptySet()) ?: emptySet())
        } catch (e: Exception) {}

        try {
            v.findViewById<View>(R.id.kbRoot).setBackgroundColor(ThemeConfig.bgHex.toColorInt())
        } catch (e: Exception) {}

        setupSuggestionRow(v)
        buildQwerty()
        buildEmojis()
        wire(v, R.id.btnEmoji) { toggleMode() }
        wire(v, R.id.btnSpace) { onSpace() }
        wire(v, R.id.btnReturn) { handleEnter() }
        wire(v, R.id.btnSearch) { onSearchKey() }
        wire(v, R.id.btnClip) { toggleClipboard() }
        setupClipboardPanel(v)
        registerClipboardListener()
        wire(v, R.id.btnShift) { onShift() }
        wire(v, R.id.btnGear) { openSettings() }
        setupDelete(v)
        styleBottom(v)
        updateShift()
        val fb = KeyFeedbackDrawable(this, v)
        try { v.overlay.add(fb) } catch (e: Exception) {}
        feedbackView = fb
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
            clearSuggestions()
            buzz()
            // Punctuation hugs the previous word: "word ," becomes "word,".
            val isPunct = s.length == 1 && !s[0].isLetterOrDigit() && s != " "
            if (isPunct) {
                val ic = currentInputConnection
                val lastChar = ic?.getTextBeforeCursor(1, 0)?.toString()?.lastOrNull()
                    ?: ic?.getTextBeforeCursor(8, 0)?.toString()?.lastOrNull()
                if (lastChar == ' ') ic?.deleteSurroundingText(1, 0)
            }
            val text = if (uppercase || shiftLocked) s.uppercase() else s
            currentInputConnection?.commitText(text, 1)
            if (s.length == 1 && s[0].isLetter()) {
                val typedWord = Regex("[A-Za-z]+$")
                    .find(currentInputConnection?.getTextBeforeCursor(30, 0)?.toString().orEmpty())
                    ?.value?.lowercase()
                if (typedWord != null) showPicSuggestions(typedWord)
            }
            lastWasSpace = false
            if (uppercase && !shiftLocked) {
                uppercase = false
                buildQwerty()
                updateShift()
            }
        } catch (e: Exception) {}
    }

    private fun onShift() {
        try {
            if (shiftLocked) {
                shiftLocked = false
                uppercase = false
            } else if (uppercase) {
                shiftLocked = true
                uppercase = true
            } else {
                uppercase = true
            }
            buildQwerty()
            updateShift()
            buzz()
        } catch (e: Exception) {}
    }


    private val nextWordMap = mapOf(
        "i" to listOf("am", "have", "love", "need", "want"),
        "you" to listOf("are", "can", "have", "know", "too"),
        "we" to listOf("are", "can", "will", "have", "need"),
        "they" to listOf("are", "have", "will", "can"),
        "how" to listOf("are", "is", "do", "about"),
        "what" to listOf("is", "are", "do", "about"),
        "thank" to listOf("you"),
        "let's" to listOf("go", "see", "do", "pray"),
        "good" to listOf("morning", "night", "job", "day"),
        "god" to listOf("bless", "is", "loves"),
        "love" to listOf("you", "it", "this"),
        "see" to listOf("you", "it"),
        "the" to listOf("best", "same", "lord", "world"),
        "my" to listOf("wife", "family", "heart", "friend"),
        "your" to listOf("own", "heart", "family"),
        "have" to listOf("a", "to", "been"),
        "going" to listOf("to", "home", "back"),
        "cant" to listOf("wait", "believe", "stop"),
        "can't" to listOf("wait", "believe", "stop")
    )
    private val commonNext = listOf("the", "and", "you", "to", "it", "is", "a", "that")

    private fun predictNext(prev: String): List<String> {
        val p = prev.lowercase().trim()
        val mapped = nextWordMap[p]
        return if (mapped != null) (mapped + commonNext).distinct().take(6)
        else commonNext
    }

    private fun showNextWordSuggestions() {
        try {
            val before = currentInputConnection?.getTextBeforeCursor(40, 0)?.toString() ?: return
            val prev = before.trim().split(Regex("\\s+")).lastOrNull()?.trim() ?: return
            if (prev.isEmpty()) return
            lastWordLen = 0
            showMixedSuggestions(emptyList(), prev.lowercase())
        } catch (e: Exception) {}
    }

    private fun onSpace() {
        try {
            clearSuggestions()
            buzz()
            val now = System.currentTimeMillis()
            if (lastWasSpace && now - lastSpaceTime < 650L) {
                currentInputConnection?.deleteSurroundingText(1, 0)
                currentInputConnection?.commitText(". ", 1)
                lastWasSpace = false
                autoCapNext()
            } else {
                autocorrectPreviousWord()
                currentInputConnection?.commitText(" ", 1)
                lastWasSpace = true
                lastSpaceTime = now
                showNextWordSuggestions()
            }
        } catch (e: Exception) {}
    }

    private fun shouldAutoCapitalize(): Boolean {
        return try {
            val before = currentInputConnection?.getTextBeforeCursor(4, 0)?.toString() ?: return false
            if (before.isEmpty()) return true
            val trimmed = before.trimEnd()
            if (trimmed.isEmpty()) return true
            val last = trimmed.last()
            last == '\n' || last == '.' || last == '!' || last == '?'
        } catch (e: Exception) { false }
    }

    private fun autoCapNext() {
        try {
            if (shiftLocked || uppercase) return
            if (shouldAutoCapitalize()) {
                uppercase = true
                buildQwerty()
                updateShift()
            }
        } catch (e: Exception) {}
    }

    private fun updateShift() {
        try {
            val b = rootView?.findViewById<Button>(R.id.btnShift) ?: return
            b.text = if (shiftLocked) "\u21EA" else "\u21E7"
            b.setTextColor(if (shiftLocked) Color.parseColor("#0A0A0A") else keyTextColor())
            b.background = InsetDrawable(
                if (shiftLocked) shiftLockedDrawable() else keyDrawable(), dp(1), 0, dp(1), 0
            )
        } catch (e: Exception) {}
    }

    private fun shiftLockedDrawable(): android.graphics.drawable.Drawable {
        val r = dp(ThemeConfig.keyRadiusDp).toFloat()
        val normal = GradientDrawable().apply {
            cornerRadius = r
            setColor(Color.parseColor(ThemeConfig.accent2Hex))
            setStroke(dp(1), Color.WHITE)
        }
        return normal
    }

    private fun newline() {
        try {
            clearSuggestions()
            currentInputConnection?.commitText("\n", 1)
            lastWasSpace = false
            autoCapNext()
        } catch (e: Exception) {}
    }

    private fun captureEditorInfo(info: android.view.inputmethod.EditorInfo?) {
        try {
            if (info == null) return
            val action = info.imeOptions and android.view.inputmethod.EditorInfo.IME_MASK_ACTION
            multiLineField = (info.inputType and android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0
            noEnterAction =
                (info.imeOptions and android.view.inputmethod.EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
            editorAction = if (action == android.view.inputmethod.EditorInfo.IME_ACTION_NONE) 0 else action
        } catch (e: Exception) {}
    }

    private fun enterLabel(): String = when {
        multiLineField -> "Enter"
        editorAction == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH -> "Search"
        editorAction == android.view.inputmethod.EditorInfo.IME_ACTION_SEND -> "Send"
        editorAction == android.view.inputmethod.EditorInfo.IME_ACTION_GO -> "Go"
        editorAction == android.view.inputmethod.EditorInfo.IME_ACTION_NEXT -> "Next"
        editorAction == android.view.inputmethod.EditorInfo.IME_ACTION_DONE -> "Done"
        else -> "Enter"
    }

    // Read the field's action live at press time. A cached copy can be stale and made the
    // Enter key silently do nothing in some apps.
    private fun liveEditorInfo(): android.view.inputmethod.EditorInfo? = currentInputEditorInfo

    private fun liveAction(): Int {
        return try {
            val info = liveEditorInfo() ?: return 0
            val action = info.imeOptions and android.view.inputmethod.EditorInfo.IME_MASK_ACTION
            if (action == android.view.inputmethod.EditorInfo.IME_ACTION_NONE) 0 else action
        } catch (e: Exception) {
            0
        }
    }

    private fun liveMultiLine(): Boolean {
        return try {
            val info = liveEditorInfo() ?: return false
            (info.inputType and android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0
        } catch (e: Exception) {
            false
        }
    }

    // Enter should submit when the field asks for an action. A raw newline is turned into a
    // space by single-line search and chat fields, which is why it appeared to do nothing.
    private fun handleEnter() {
        try {
            clearSuggestions()
            buzz()
            val ic = currentInputConnection ?: return
            val action = liveAction()
            val info = liveEditorInfo()
            val noAction = info != null &&
                (info.imeOptions and android.view.inputmethod.EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
            when {
                action != 0 -> ic.performEditorAction(action)
                liveMultiLine() && !noAction -> ic.commitText("\n", 1)
                else -> {
                    if (!sendEnterKeyEvent(ic)) ic.performEditorAction(android.view.inputmethod.EditorInfo.IME_ACTION_DONE)
                }
            }
            lastWasSpace = false
            autoCapNext()
        } catch (e: Exception) {}
    }

    private fun sendEnterKeyEvent(ic: android.view.inputmethod.InputConnection): Boolean {
        return try {
            val now = android.os.SystemClock.uptimeMillis()
            ic.sendKeyEvent(android.view.KeyEvent(now, now, android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_ENTER, 0))
            ic.sendKeyEvent(android.view.KeyEvent(now, now, android.view.KeyEvent.ACTION_UP, android.view.KeyEvent.KEYCODE_ENTER, 0))
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun textToSearch(): String {
        return try {
            val selected = currentInputConnection?.getSelectedText(0)?.toString()
            if (!selected.isNullOrBlank()) return selected.trim()
            val before = currentInputConnection?.getTextBeforeCursor(120, 0)?.toString().orEmpty()
            val words = before.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            // A short phrase reads better as a query than its final word alone.
            if (words.size in 1..6) words.joinToString(" ") else words.lastOrNull().orEmpty()
        } catch (e: Exception) {
            ""
        }
    }

    private fun openWebSearch(query: String) {
        try {
            val url = if (query.isBlank()) "https://www.google.com"
            else "https://www.google.com/search?q=" + android.net.Uri.encode(query)
            val i = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url))
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(i)
        } catch (e: Exception) {}
    }

    // The search key must always do something visible. If the app declares a search/send/go
    // action we fire it; otherwise we search the current word on the web.
    private fun onSearchKey() {
        try {
            clearSuggestions()
            buzz()
            val ic = currentInputConnection
            val action = liveAction()
            // Only a real search action belongs here. Send/Next/Done must never fire from the
            // search key, or it just sends the message the user was still writing.
            if (action == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH && ic != null) {
                ic.performEditorAction(action)
            } else {
                openWebSearch(textToSearch())
            }
            lastWasSpace = false
        } catch (e: Exception) {}
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun navBarHeightPx(): Int {
        return try {
            val id = resources.getIdentifier("navigation_bar_height", "dimen", "android")
            if (id > 0) resources.getDimensionPixelSize(id) else dp(48)
        } catch (e: Exception) {
            dp(48)
        }
    }

    // Android 16 draws apps edge to edge, so the keyboard would slide under the navigation
    // bar and clip the bottom row. Pad the root by the real system bar insets instead.
    private fun applyEdgeToEdgeInsets(v: View) {
        try {
            val root = v.findViewById<View>(R.id.kbRoot) ?: return
            androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
                try {
                    val bars = insets.getInsets(
                        androidx.core.view.WindowInsetsCompat.Type.systemBars() or
                            androidx.core.view.WindowInsetsCompat.Type.displayCutout()
                    )
                    val bottom = if (bars.bottom > 0) bars.bottom else navBarHeightPx()
                    view.setPadding(dp(6), dp(6), dp(6), dp(6) + bottom)
                } catch (e: Exception) {}
                insets
            }
            androidx.core.view.ViewCompat.requestApplyInsets(root)
        } catch (e: Exception) {}
    }

    private fun keyButton(label: String): Button {
        val b = Button(this)
        b.text = label
        b.textSize = 18f
        b.setTextColor(keyTextColor())
        try { b.background = InsetDrawable(keyDrawable(), dp(1), 0, dp(1), 0) } catch (e: Exception) {}
        val lp = LinearLayout.LayoutParams(dp(46), dp(ThemeConfig.keyHeightDp))
        lp.setMargins(0, 2, 0, 2)
        b.layoutParams = lp
        return b
    }

    private fun buildQwerty() {
        try {
            keysContainer.removeAllViews()
            letterKeys.clear()
            keysContainer.addView(punctuationRow())
            if (ThemeConfig.showNumberRow) keysContainer.addView(numberStrip())
            if (symbolsMode) {
                addSymbolRow(listOf("(", ")", "[", "]", "{", "}", "<", ">", "|"))
                addSymbolRow(listOf("\$", "¢", "€", "£", "¥", "%", "‰", "°", "^"))
                addSymbolRow(listOf("+", "=", "@", "#", "&", "*", "/", "\\", "~"))
                addSymbolRow(listOf("`", "_", "©", "®", "™", "✓", "•", "√", "π"))
            } else {
                addLetterRow("qwertyuiop", 0f)
                addLetterRow("asdfghjkl", 0.5f)
                addLetterRow("zxcvbnm", 1.5f)
            }
        } catch (e: Exception) {}
    }

    private fun punctuationRow(): View {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        for (symbol in listOf(",", ".", "?", "!", "'", "\"", "-", ":", ";")) {
            val b = keyButton(symbol)
            b.textSize = 16f
            b.layoutParams = LinearLayout.LayoutParams(0, dp(40), 1f).apply {
                setMargins(dp(1), dp(2), dp(1), dp(2))
            }
            b.setOnClickListener { type(symbol) }
            row.addView(b)
        }
        val toggle = keyButton(if (symbolsMode) "ABC" else "?123")
        toggle.textSize = 11f
        toggle.layoutParams = LinearLayout.LayoutParams(0, dp(40), 1f).apply {
            setMargins(dp(1), dp(2), dp(1), dp(2))
        }
        toggle.setOnClickListener {
            symbolsMode = !symbolsMode
            buildQwerty()
        }
        row.addView(toggle)
        return row
    }

    private fun addSymbolRow(symbols: List<String>) {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        for (symbol in symbols) {
            val b = keyButton(symbol)
            b.textSize = 18f
            b.layoutParams = LinearLayout.LayoutParams(0, dp(40), 1f).apply {
                setMargins(dp(1), dp(2), dp(1), dp(2))
            }
            b.setOnClickListener { type(symbol) }
            row.addView(b)
        }
        keysContainer.addView(row)
    }

    private fun stripKey(label: String, textSize: Float = 16f): Button {
        val b = keyButton(label)
        b.textSize = textSize
        b.layoutParams = LinearLayout.LayoutParams(dp(42), dp(40)).apply {
            setMargins(dp(1), dp(2), dp(1), dp(2))
        }
        return b
    }

    private fun numberStrip(): View {
        val scroll = HorizontalScrollView(this)
        scroll.isHorizontalScrollBarEnabled = false
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        for (ch in "1234567890") {
            val b = stripKey(ch.toString())
            b.setOnClickListener { type(ch.toString()) }
            row.addView(b)
        }
        val paste = stripKey("\uD83D\uDCCB", 20f)
        paste.setOnClickListener { pasteClipboard() }
        row.addView(paste)
        val copy = stripKey("\uD83D\uDCC4", 20f)
        copy.setOnClickListener { copySelection() }
        row.addView(copy)
        for (e in recentEmojis()) {
            val b = stripKey(e, 22f)
            b.setOnClickListener { sendEmoji(e) }
            row.addView(b)
        }
        scroll.addView(row)
        return scroll
    }

    private fun addLetterRow(letters: String, offset: Float) {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        if (offset > 0f) {
            val spacer = View(this)
            spacer.layoutParams = LinearLayout.LayoutParams(0, dp(ThemeConfig.keyHeightDp), offset)
            row.addView(spacer)
        }
        for (c in letters) {
            val label = if (uppercase || shiftLocked) c.uppercase() else c.toString()
            val b = keyButton(label)
            val lp = LinearLayout.LayoutParams(0, dp(ThemeConfig.keyHeightDp), 1f)
            lp.setMargins(0, 2, 0, 2)
            b.layoutParams = lp
            val loc = intArrayOf(0, 0)
            letterKeys.add(Triple(b, c, loc))
            b.setOnTouchListener { view, ev -> handleGlide(view, c, ev) }
            row.addView(b)
        }
        if (offset > 0f) {
            val spacer = View(this)
            spacer.layoutParams = LinearLayout.LayoutParams(0, dp(ThemeConfig.keyHeightDp), offset)
            row.addView(spacer)
        }
        keysContainer.addView(row)
    }

    private fun pathTravelDistance(): Float {
        var total = 0f
        for (i in 1 until glidePoints.size) {
            val dx = glidePoints[i][0] - glidePoints[i - 1][0]
            val dy = glidePoints[i][1] - glidePoints[i - 1][1]
            total += kotlin.math.sqrt(dx * dx + dy * dy)
        }
        return total
    }

    private fun handleGlide(view: View, c: Char, ev: MotionEvent): Boolean {
        return try {
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    glidePath = c.toString()
                    glideEndChar = null
                    glideLastX = ev.rawX
                    glideLastY = ev.rawY
                    glidePoints.clear()
                    glidePoints.add(floatArrayOf(ev.rawX, ev.rawY))
                    glideStart = System.currentTimeMillis()
                    feedbackView?.show(glidePoints, c, ev.rawX, ev.rawY, dp(42))
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    captureSegment(glideLastX, glideLastY, ev.rawX, ev.rawY)
                    glideLastX = ev.rawX
                    glideLastY = ev.rawY
                    feedbackView?.show(glidePoints, glidePath.lastOrNull(), ev.rawX, ev.rawY, dp(42))
                    true
                }
                MotionEvent.ACTION_UP -> {
                    captureSegment(glideLastX, glideLastY, ev.rawX, ev.rawY)
                    glideLastX = ev.rawX
                    glideLastY = ev.rawY
                    glideEndChar = nearestKeyAny(ev.rawX, ev.rawY)
                    val travelled = pathTravelDistance()
                    val durationMs = System.currentTimeMillis() - glideStart
                    val crossedKeys = glidePath.length > 1 ||
                        (glideEndChar != null && glideEndChar != c)
                    if (travelled > dp(24) && crossedKeys) {
                        commitGlide(glidePath, travelled, durationMs)
                    } else {
                        if (travelled > dp(10)) saveTrace(glidePath, emptyList(), travelled, durationMs, false)
                        type(c.toString())
                    }
                    feedbackClearRun?.let { handler.removeCallbacks(it) }
                    val clearRun = Runnable { feedbackView?.clear() }
                    feedbackClearRun = clearRun
                    handler.postDelayed(clearRun, 120L)
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    feedbackClearRun?.let { handler.removeCallbacks(it) }
                    feedbackView?.clear()
                    true
                }
                else -> false
            }
        } catch (e: Exception) {
            false
        }
    }



    private fun showPreview(ch: Char) {
        try {
            if (previewChar == ch) return
            previewChar = ch
            var anchor: Button? = null
            for (item in letterKeys) if (item.second == ch) { anchor = item.first; break }
            if (anchor == null) return
            val loc = IntArray(2)
            anchor.getLocationOnScreen(loc)
            val tv = TextView(this)
            tv.text = ch.uppercase()
            tv.textSize = 26f
            tv.gravity = Gravity.CENTER
            tv.setTextColor(keyTextColor())
            tv.background = keyDrawable()
            val w = anchor.width
            val h = dp(56)
            if (preview == null) {
                preview = PopupWindow(tv, w, h, false).apply {
                    isOutsideTouchable = false
                    isFocusable = false
                }
            } else {
                preview!!.width = w
                preview!!.height = h
                preview!!.contentView = tv
            }
            preview!!.showAtLocation(anchor, Gravity.NO_GRAVITY, loc[0], loc[1] - h - dp(4))
        } catch (e: Exception) {}
    }

    private fun dismissPreview() {
        try {
            preview?.dismiss()
            preview = null
            previewChar = null
        } catch (e: Exception) {}
    }

    private fun captureSegment(x1: Float, y1: Float, x2: Float, y2: Float) {
        try {
            val dx = x2 - x1
            val dy = y2 - y1
            val dist = kotlin.math.sqrt(dx * dx + dy * dy)
            val steps = kotlin.math.max(1, (dist / dp(5)).toInt())
            for (i in 1..steps) {
                val f = i.toFloat() / steps
                val x = x1 + dx * f
                val y = y1 + dy * f
                glidePoints.add(floatArrayOf(x, y))
                val ch = nearestLetter(x, y)
                if (ch != null && glidePath.lastOrNull() != ch) {
                    glidePath += ch
                    tick()
                }
            }
        } catch (e: Exception) {}
    }

    private fun nearestKeyAny(x: Float, y: Float): Char? {
        var best: Char? = null
        var bestDist = Float.MAX_VALUE
        for (item in letterKeys) {
            try {
                val b = item.first
                val loc = item.third
                b.getLocationOnScreen(loc)
                val dx = x - (loc[0] + b.width / 2f)
                val dy = y - (loc[1] + b.height / 2f)
                val dist = dx * dx + dy * dy
                if (dist < bestDist) { bestDist = dist; best = item.second }
            } catch (e: Exception) {}
        }
        return best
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
        return if (bestDist <= dp(30) * dp(30)) best else null
    }


    private var lastCenters: Map<Char, FloatArray> = emptyMap()
    private var lastKbWidth: Float = 0f

    private fun saveTrace(path: String, ranked: List<String>, travelPx: Float, durationMs: Long, wasSwipe: Boolean) {
        try {
            val sb = StringBuilder()
            sb.append("gesture=").append(if (wasSwipe) "swipe" else "tap-classified").append("\n")
            sb.append("travel_px=").append(travelPx.toInt()).append("\n")
            sb.append("duration_ms=").append(durationMs).append("\n")
            sb.append("letters=").append(path).append("\n")
            sb.append("end=").append(glideEndChar ?: '?').append("\n")
            sb.append("points=")
            var i = 0
            while (i < glidePoints.size) {
                val p = glidePoints[i]
                sb.append(p[0].toInt()).append(",").append(p[1].toInt()).append(";")
                i += 3
            }
            sb.append("\nranked=").append(ranked.take(8).joinToString("|"))
            // Record the geometry the decoder actually used, so a trace can be replayed exactly.
            sb.append("\nkbw=").append(lastKbWidth.toInt())
            sb.append("\nkeymap=")
            try {
                for (ch in ('a'..'z')) {
                    val c = lastCenters[ch] ?: continue
                    sb.append(ch).append(",").append(c[0].toInt()).append(",").append(c[1].toInt()).append(";")
                }
            } catch (e: Exception) {}
            getSharedPreferences("aimoji", MODE_PRIVATE).edit()
                .putString("last_swipe_trace", sb.toString()).apply()
        } catch (e: Exception) {}
    }

    private fun applyWordShift(word: String): String = when {
        shiftLocked -> word.uppercase()
        uppercase && word.isNotEmpty() -> word.replaceFirstChar { it.uppercase() }
        else -> word
    }

    private fun commitGlide(path: String, travelPx: Float, durationMs: Long) {
        try {
            val ranked = rankWords(path)
            val picked = ranked.firstOrNull() ?: guessWord(path)
            val word = applyWordShift(picked)
            buzz()
            currentInputConnection?.commitText(word + " ", 1)
            if (uppercase && !shiftLocked) {
                uppercase = false
                buildQwerty()
                updateShift()
            }
            lastWordLen = word.length + 1
            saveTrace(path, ranked, travelPx, durationMs, true)
            showMixedSuggestions(ranked.drop(1).take(2), picked.lowercase())
        } catch (e: Exception) {}
    }

    private fun lcs(a: String, b: String): Int {
        val dp = IntArray(b.length + 1)
        for (i in 1..a.length) {
            var prev = 0
            for (j in 1..b.length) {
                val tmp = dp[j]
                dp[j] = if (a[i - 1] == b[j - 1]) prev + 1 else maxOf(dp[j], dp[j - 1])
                prev = tmp
            }
        }
        return dp[b.length]
    }

    private fun samplePath(points: List<FloatArray>, n: Int): List<FloatArray> {
        if (points.isEmpty()) return emptyList()
        if (points.size == 1) return List(n) { points[0] }
        val out = ArrayList<FloatArray>(n)
        for (i in 0 until n) {
            val t = i.toFloat() / (n - 1) * (points.size - 1)
            val lo = t.toInt().coerceIn(0, points.size - 1)
            val hi = (lo + 1).coerceAtMost(points.size - 1)
            val f = t - lo
            out.add(floatArrayOf(
                points[lo][0] + (points[hi][0] - points[lo][0]) * f,
                points[lo][1] + (points[hi][1] - points[lo][1]) * f
            ))
        }
        return out
    }

    private fun keyCenters(): Map<Char, FloatArray> {
        val map = HashMap<Char, FloatArray>()
        for (item in letterKeys) {
            try {
                val b = item.first
                val loc = item.third
                b.getLocationOnScreen(loc)
                map.putIfAbsent(item.second, floatArrayOf(loc[0] + b.width / 2f, loc[1] + b.height / 2f))
            } catch (e: Exception) {}
        }
        return map
    }

    private fun dtw(a: List<FloatArray>, b: List<FloatArray>): Double {
        if (a.isEmpty() || b.isEmpty()) return Double.MAX_VALUE
        var prev = DoubleArray(b.size + 1) { Double.MAX_VALUE }
        prev[0] = 0.0
        for (i in 1..a.size) {
            val cur = DoubleArray(b.size + 1) { Double.MAX_VALUE }
            for (j in 1..b.size) {
                val dx = (a[i - 1][0] - b[j - 1][0]).toDouble()
                val dy = (a[i - 1][1] - b[j - 1][1]).toDouble()
                val cost = kotlin.math.sqrt(dx * dx + dy * dy)
                cur[j] = cost + minOf(prev[j], cur[j - 1], prev[j - 1])
            }
            prev = cur
        }
        return prev[b.size]
    }

    private fun rankWords(path: String): List<String> {
        val letters = buildString {
            for (ch in path.lowercase()) if (lastOrNull() != ch) append(ch)
        }
        if (letters.isEmpty()) return emptyList()
        val first = letters.first()
        val last = glideEndChar ?: letters.last()
        val centers = keyCenters()
        lastCenters = centers
        val actual = samplePath(glidePoints, 16)
        val kbWidth = (rootView?.width ?: 1).toFloat().coerceAtLeast(1f)
        lastKbWidth = kbWidth
        var actualLen = 0.0
        for (i in 1 until actual.size) {
            val dx = (actual[i][0] - actual[i - 1][0]).toDouble()
            val dy = (actual[i][1] - actual[i - 1][1]).toDouble()
            actualLen += kotlin.math.sqrt(dx * dx + dy * dy)
        }
        val directX = (actual.first()[0] - actual.last()[0]).toDouble()
        val directY = (actual.first()[1] - actual.last()[1]).toDouble()
        val directDist = kotlin.math.sqrt(directX * directX + directY * directY).coerceAtLeast(1.0)
        val straightness = actualLen / directDist
        val startCenter = centers[first]
        val endCenter = centers[last]
        val endpointSpan = if (startCenter != null && endCenter != null) kotlin.math.sqrt(
            (startCenter[0] - endCenter[0]) * (startCenter[0] - endCenter[0]) +
            (startCenter[1] - endCenter[1]) * (startCenter[1] - endCenter[1])
        ) else kbWidth
        val shortSwipe = endpointSpan < kbWidth * 0.45 && letters.length <= 9
        // Don't let a short-word prior beat a longer word that the captured path strongly supports.
        // Requiring 90% coverage preserves genuine short words when a longer candidate is missing a key.
        val hasStrongLongerMatch = dictionary.any { candidate ->
            val candidateLetters = candidate.filter { it.isLetter() }
            val matchLetters = buildString {
                for (ch in candidateLetters) if (lastOrNull() != ch) append(ch)
            }
            matchLetters.length > 3 && matchLetters.length <= 15 &&
                matchLetters.firstOrNull() == first && matchLetters.lastOrNull() == last &&
                lcs(letters, matchLetters).toDouble() / matchLetters.length >= 0.90
        }
        val scored = ArrayList<Pair<Double, String>>()
        // Preserve apostrophes in the displayed candidate, but match its letter sequence to the glide.
        // Avoid pruning longer words solely because the swipe starts and ends near each other.
        for ((idx, w) in dictionary.withIndex()) {
            val candidateLetters = w.filter { it.isLetter() }
            // A swipe cannot revisit a key, so doubled letters collapse on the path as well.
            // Without this, words like "will", "all" and "good" are unfairly penalized.
            val matchLetters = buildString {
                for (ch in candidateLetters) if (lastOrNull() != ch) append(ch)
            }
            if (matchLetters.length < 2 || matchLetters.length > 15) continue
            if (matchLetters[0] != first) continue
            val wPoints = ArrayList<FloatArray>(matchLetters.length)
            var missing = false
            for (ch in matchLetters) {
                val c = centers[ch]
                if (c == null) { missing = true; break }
                wPoints.add(c)
            }
            if (missing) continue
            var idealLen = 0.0
            for (i in 1 until wPoints.size) {
                val ix = (wPoints[i][0] - wPoints[i - 1][0]).toDouble()
                val iy = (wPoints[i][1] - wPoints[i - 1][1]).toDouble()
                idealLen += kotlin.math.sqrt(ix * ix + iy * iy)
            }
            val dtwDist = dtw(actual, wPoints) / kotlin.math.max(actual.size, wPoints.size)
            val shape = dtwDist / kbWidth
            // How far apart this word's own first and last keys are. The short-word bonus
            // should only apply to genuinely compact words, not to a long straight slide.
            val candidateSpan = if (wPoints.size >= 2) kotlin.math.sqrt(
                (wPoints.first()[0] - wPoints.last()[0]) * (wPoints.first()[0] - wPoints.last()[0]) +
                    (wPoints.first()[1] - wPoints.last()[1]) * (wPoints.first()[1] - wPoints.last()[1])
            ) else kbWidth
            val lenPenalty = if (idealLen < 1.0) 0.0 else kotlin.math.abs(actualLen / idealLen - 1.0)
            val endPenalty = if (w.last() == last) 0.0 else {
                val a = centers[last]
                val b = centers[w.last()]
                val adjacent = a != null && b != null && kotlin.math.sqrt(
                    (a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1])
                ) < kbWidth / 10f * 1.7f
                if (adjacent) 0.10 else 0.40
            }
            val l = lcs(letters, matchLetters)
            val charSupport = l.toDouble() / letters.length
            val wordCoverage = l.toDouble() / matchLetters.length
            var score = if (shortSwipe) {
                val lengthScore = kotlin.math.abs(matchLetters.length - letters.length) * 0.12
                shape * 1.4 + lenPenalty * 0.6 + lengthScore + endPenalty + (1.0 - charSupport) * 0.05 + idx * 0.0000002
            } else {
                val expectedLen = (actualLen / (kbWidth / 10f)).coerceIn(2.0, 14.0)
                val lengthScore = kotlin.math.abs(matchLetters.length - expectedLen) * 0.01
                shape * 2.2 + lenPenalty * 0.9 + lengthScore + endPenalty + (1.0 - charSupport) * 0.20 + idx * 0.0000002
            }
            // Swipe paths can include incidental keys; use candidate-letter coverage rather than requiring an exact path string.
            // Contractions are worth preferring only when the swipe actually supports them as a whole.
            // Requiring half the captured path to be explained stops "we'll" winning a long noisy glide.
            if (w.contains("'") && wordCoverage >= 0.75 && charSupport >= 0.5) score -= 1.1
            // A word you picked from the suggestion row should get a nudge, not a veto.
            // A flat boost let one mistaken pick keep winning swipes it barely fits forever.
            if (learnedWords.contains(w) && charSupport >= 0.30) score -= 0.5
            if (!hasStrongLongerMatch && w.length <= 3 && w.last() == last &&
                candidateSpan < kbWidth * 0.45 &&
                (endpointSpan < kbWidth * 0.45 || straightness < 1.22)) {
                score -= 2.2
            }
            scored.add(Pair(score, w))
        }
        scored.sortBy { it.first }
        val out = ArrayList<String>()
        for (p in scored) {
            if (!out.contains(p.second)) out.add(p.second)
            if (out.size >= 8) break
        }
        if (straightness < 1.18 && endpointSpan < kbWidth * 0.60) {
            val exact = dictionary.firstOrNull {
                it.length == 2 && it[0] == first && it[1] == last
            }
            if (exact != null) {
                out.remove(exact)
                out.add(0, exact)
            }
        }
        return out
    }

    private fun guessWord(path: String): String {
        val ranked = rankWords(path)
        return if (ranked.isNotEmpty()) ranked[0] else (glideEndChar?.let { path.first().toString() + it } ?: path)
    }

    private fun setupClipboardPanel(root: View) {
        try {
            if (clipScroll != null) return
            val container = root.findViewById<LinearLayout>(R.id.kbRoot) ?: return
            val inner = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(8), dp(8), dp(8), dp(8))
            }
            val scroll = ScrollView(this).apply {
                visibility = View.GONE
                isVerticalScrollBarEnabled = false
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(230))
            }
            scroll.addView(inner)
            container.addView(scroll, 1)
            clipScroll = scroll
            clipInner = inner
        } catch (e: Exception) {}
    }

    private fun clipHistory(): MutableList<String> {
        return try {
            val raw = getSharedPreferences("aimoji", MODE_PRIVATE).getString("clip_history", "") ?: ""
            if (raw.isEmpty()) mutableListOf() else raw.split("\u0001").filter { it.isNotBlank() }.toMutableList()
        } catch (e: Exception) { mutableListOf() }
    }

    private fun rememberClip(text: String) {
        try {
            val t = text.trim()
            if (t.isEmpty() || t.length > 2000) return
            val h = clipHistory()
            h.removeAll { it == t }
            h.add(0, t)
            getSharedPreferences("aimoji", MODE_PRIVATE).edit()
                .putString("clip_history", h.take(12).joinToString("\u0001")).apply()
        } catch (e: Exception) {}
    }

    private fun registerClipboardListener() {
        if (clipListenerRegistered) return
        try {
            val cm = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
            cm.addPrimaryClipChangedListener {
                try {
                    val clip = cm.primaryClip
                    if (clip != null && clip.itemCount > 0) {
                        val txt = clip.getItemAt(0).coerceToText(this)?.toString()
                        if (!txt.isNullOrBlank()) rememberClip(txt)
                    }
                } catch (e: Exception) {}
            }
            clipListenerRegistered = true
        } catch (e: Exception) {}
    }

    private fun currentClipText(): String {
        return try {
            val cm = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
            val clip = cm.primaryClip
            if (clip != null && clip.itemCount > 0) clip.getItemAt(0).coerceToText(this)?.toString().orEmpty() else ""
        } catch (e: Exception) { "" }
    }

    private fun pasteClipText(text: String) {
        try {
            buzz()
            currentInputConnection?.commitText(text, 1)
            rememberClip(text)
            toggleClipboard()
        } catch (e: Exception) {}
    }

    private fun refreshClipboardPanel() {
        try {
            val inner = clipInner ?: return
            inner.removeAllViews()
            inner.setBackgroundColor(ThemeConfig.bgHex.toColorInt())
            val current = currentClipText()
            val history = clipHistory()
            if (current.isBlank() && history.isEmpty()) {
                val empty = TextView(this).apply {
                    text = "Nothing copied yet. Copy text in any app, or use the copy key in the number row."
                    textSize = 15f
                    setTextColor(keyTextColor())
                    setPadding(dp(10), dp(10), dp(10), dp(10))
                }
                inner.addView(empty)
                return
            }
            fun addItem(label: String, isCurrent: Boolean) {
                val tv = TextView(this)
                tv.text = if (isCurrent) "Clipboard now - tap to paste\n" + label else label
                tv.textSize = 15f
                tv.maxLines = 3
                tv.setTextColor(keyTextColor())
                tv.setPadding(dp(12), dp(10), dp(12), dp(10))
                tv.background = keyDrawable()
                val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                lp.setMargins(dp(4), dp(4), dp(4), dp(4))
                tv.layoutParams = lp
                tv.setOnClickListener { pasteClipText(label) }
                inner.addView(tv)
            }
            if (current.isNotBlank()) addItem(current, true)
            for (item in history) {
                if (item == current) continue
                addItem(item, false)
            }
            val clearBtn = Button(this).apply {
                text = "Clear clipboard history"
                textSize = 13f
                isAllCaps = false
                setTextColor(keyTextColor())
                background = keyDrawable()
                setOnClickListener {
                    try {
                        getSharedPreferences("aimoji", MODE_PRIVATE).edit().remove("clip_history").apply()
                    } catch (e: Exception) {}
                    refreshClipboardPanel()
                }
            }
            val clp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(40))
            clp.setMargins(dp(4), dp(8), dp(4), dp(4))
            clearBtn.layoutParams = clp
            inner.addView(clearBtn)
        } catch (e: Exception) {}
    }

    private fun toggleClipboard() {
        try {
            clipMode = !clipMode
            val scroll = clipScroll ?: return
            if (clipMode) {
                emojiMode = false
                emojiRow.visibility = View.GONE
                keysContainer.visibility = View.GONE
                clearSuggestions()
                refreshClipboardPanel()
                scroll.visibility = View.VISIBLE
            } else {
                scroll.visibility = View.GONE
                if (!emojiMode) keysContainer.visibility = View.VISIBLE
            }
            buzz()
        } catch (e: Exception) {}
    }

    private fun pasteClipboard() {
        try {
            val cm = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
            val clip = cm.primaryClip
            if (clip == null || clip.itemCount == 0) {
                android.widget.Toast.makeText(this, "Clipboard is empty", android.widget.Toast.LENGTH_SHORT).show()
                return
            }
            val text = clip.getItemAt(0).coerceToText(this)?.toString().orEmpty()
            if (text.isEmpty()) {
                android.widget.Toast.makeText(this, "Nothing to paste", android.widget.Toast.LENGTH_SHORT).show()
                return
            }
            currentInputConnection?.commitText(text, 1)
            buzz()
            android.widget.Toast.makeText(this, "Pasted", android.widget.Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            android.widget.Toast.makeText(this, "Paste failed", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    private fun copySelection() {
        try {
            var text = currentInputConnection?.getSelectedText(0)?.toString()
            if (text.isNullOrEmpty()) {
                val before = currentInputConnection?.getTextBeforeCursor(400, 0)?.toString().orEmpty()
                text = before.trim().split(Regex("\\s+")).lastOrNull { it.isNotEmpty() }
            }
            if (text.isNullOrEmpty()) {
                android.widget.Toast.makeText(this, "Nothing to copy", android.widget.Toast.LENGTH_SHORT).show()
                return
            }
            val cm = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
            cm.setPrimaryClip(android.content.ClipData.newPlainText("Kuntry Keyzboard", text))
            rememberClip(text)
            buzz()
            val label = if (text.length > 24) text.take(24) + "…" else text
            android.widget.Toast.makeText(this, "Copied: $label", android.widget.Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            android.widget.Toast.makeText(this, "Copy failed", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    private fun setupSuggestionRow(root: View) {
        try {
            val container = root.findViewById<LinearLayout>(R.id.kbRoot)
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.visibility = View.GONE
            row.setBackgroundColor(ThemeConfig.bgHex.toColorInt())
            container.addView(row, 1)
            suggestRow = row
        } catch (e: Exception) {}
    }

    private fun clearSuggestions() {
        try {
            lastWordLen = 0
            suggestRow?.visibility = View.GONE
            suggestRow?.removeAllViews()
        } catch (e: Exception) {}
    }

    private fun showSuggestions(words: List<String>, seen: String) {
        try {
            val row = suggestRow ?: return
            row.removeAllViews()
            if (words.isEmpty()) { row.visibility = View.GONE; return }
            val scroll = HorizontalScrollView(this)
            scroll.isHorizontalScrollBarEnabled = false
            val inner = LinearLayout(this)
            inner.orientation = LinearLayout.HORIZONTAL
            for (w in words.take(6)) {
                val b = Button(this)
                b.text = w
                b.textSize = 14f
                b.isAllCaps = false
                b.maxLines = 1
                b.setTextColor(keyTextColor())
                b.background = keyDrawable()
                b.setPadding(dp(14), 0, dp(14), 0)
                val lp = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    dp(42)
                )
                lp.setMargins(2, 2, 2, 2)
                b.layoutParams = lp
                b.setOnClickListener { replaceWith(w) }
                inner.addView(b)
            }
            scroll.addView(inner)
            row.addView(scroll, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(46)
            ))
            row.visibility = View.VISIBLE
        } catch (e: Exception) {}
    }

    private val dictionarySet by lazy { dictionary.map { it.lowercase() }.toSet() }

    private fun editDistance(a: String, b: String): Int {
        val dp = Array(a.length + 1) { IntArray(b.length + 1) }
        for (i in 0..a.length) dp[i][0] = i
        for (j in 0..b.length) dp[0][j] = j
        for (i in 1..a.length) {
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                dp[i][j] = minOf(dp[i - 1][j] + 1, dp[i][j - 1] + 1, dp[i - 1][j - 1] + cost)
            }
        }
        return dp[a.length][b.length]
    }

    // Conservative correction for tapped words: only fires on an unknown lowercase word
    // with a very close dictionary match. Capitalized words (names) are never touched.
    private fun autocorrectPreviousWord() {
        try {
            val ic = currentInputConnection ?: return
            val before = ic.getTextBeforeCursor(60, 0)?.toString() ?: return
            val word = Regex("[A-Za-z']+$").find(before)?.value ?: return
            if (word.length < 3 || word.contains("'")) return
            if (word.first().isUpperCase()) return
            val lower = word.lowercase()
            if (dictionarySet.contains(lower) || learnedWords.contains(word)) return
            val maxDist = if (lower.length <= 5) 1 else 2
            var best: String? = null
            var bestDist = Int.MAX_VALUE
            for (w in dictionary) {
                val cand = w.lowercase()
                if (cand.firstOrNull() != lower[0]) continue
                if (kotlin.math.abs(cand.length - lower.length) > maxDist) continue
                val d = editDistance(lower, cand)
                if (d in 1..maxDist && d < bestDist) {
                    best = w
                    bestDist = d
                    if (d == 1) break
                }
            }
            if (best != null) {
                ic.deleteSurroundingText(word.length, 0)
                ic.commitText(applyWordShift(best), 1)
            }
        } catch (e: Exception) {}
    }

    private fun suggestionChip(text: String, fontSize: Float = 14f): Button {
        val b = Button(this)
        b.text = text
        b.textSize = fontSize
        b.isAllCaps = false
        b.maxLines = 1
        b.setTextColor(keyTextColor())
        b.background = keyDrawable()
        b.setPadding(dp(14), 0, dp(14), 0)
        val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(42))
        lp.setMargins(2, 2, 2, 2)
        b.layoutParams = lp
        return b
    }

    // After a word is committed the strip shows, in order: swipe alternatives for that
    // word, predictions for the next word, and picture/emoji suggestions for keywords.
    private fun showMixedSuggestions(alternatives: List<String>, committedLower: String) {
        try {
            val row = suggestRow ?: return
            row.removeAllViews()
            val scroll = HorizontalScrollView(this)
            scroll.isHorizontalScrollBarEnabled = false
            val inner = LinearLayout(this)
            inner.orientation = LinearLayout.HORIZONTAL
            var added = false
            for (alt in alternatives) {
                if (alt.equals(committedLower, ignoreCase = true)) continue
                val chip = suggestionChip(alt)
                chip.setOnClickListener { replaceWith(alt) }
                inner.addView(chip)
                added = true
            }
            if (AiEngine.hasPictures(committedLower)) {
                for (pic in AiEngine.offlineGenerate(committedLower).take(4)) {
                    val chip = suggestionChip(pic, 18f)
                    chip.setOnClickListener { insertEmojiSuggestion(pic) }
                    inner.addView(chip)
                    added = true
                }
            }
            for (next in predictNext(committedLower).take(3)) {
                val chip = suggestionChip(next)
                chip.setOnClickListener { insertPredictedWord(next) }
                inner.addView(chip)
                added = true
            }
            if (!added) { row.visibility = View.GONE; return }
            scroll.addView(inner)
            row.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(46)))
            row.visibility = View.VISIBLE
        } catch (e: Exception) {}
    }

    private fun insertPredictedWord(word: String) {
        try {
            val out = applyWordShift(word)
            currentInputConnection?.commitText(out + " ", 1)
            if (uppercase && !shiftLocked) {
                uppercase = false
                buildQwerty()
                updateShift()
            }
            lastWordLen = out.length + 1
            buzz()
            showMixedSuggestions(emptyList(), word.lowercase())
        } catch (e: Exception) {}
    }

    private fun insertEmojiSuggestion(emoji: String) {
        try {
            buzz()
            currentInputConnection?.commitText(ThemeConfig.applySkinTone(emoji) + " ", 1)
            lastWordLen = emoji.length + 1
            rememberEmoji(emoji)
            clearSuggestions()
        } catch (e: Exception) {}
    }

    private fun showPicSuggestions(wordLower: String) {
        try {
            if (!AiEngine.hasPictures(wordLower)) return
            val row = suggestRow ?: return
            row.removeAllViews()
            val scroll = HorizontalScrollView(this)
            scroll.isHorizontalScrollBarEnabled = false
            val inner = LinearLayout(this)
            inner.orientation = LinearLayout.HORIZONTAL
            for (pic in AiEngine.offlineGenerate(wordLower).take(4)) {
                val chip = suggestionChip(pic, 18f)
                chip.setOnClickListener { insertEmojiSuggestion(pic) }
                inner.addView(chip)
            }
            scroll.addView(inner)
            row.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(46)))
            row.visibility = View.VISIBLE
        } catch (e: Exception) {}
    }

    private fun replaceWith(word: String) {
        try {
            if (lastWordLen > 0) currentInputConnection?.deleteSurroundingText(lastWordLen, 0)
            val out = applyWordShift(word)
            currentInputConnection?.commitText(out + " ", 1)
            if (uppercase && !shiftLocked) {
                uppercase = false
                buildQwerty()
                updateShift()
            }
            lastWordLen = out.length + 1
            learnedWords.add(word)
            try {
                getSharedPreferences("aimoji", MODE_PRIVATE).edit()
                    .putStringSet("swipe_learned", learnedWords).apply()
            } catch (e: Exception) {}
            clearSuggestions()
        } catch (e: Exception) {}
    }

    private fun setupDelete(root: View) {
        try {
            root.findViewById<Button>(R.id.btnDelete).setOnTouchListener { _, ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        stopDelete()
                        deleteHeld = false
                        deleteDelay = 95L
                        val r = object : Runnable {
                            override fun run() {
                                deleteHeld = true
                                deleteOne()
                                if (deleteDelay > 30L) deleteDelay -= 6L
                                handler.postDelayed(this, deleteDelay)
                            }
                        }
                        deleteRunnable = r
                        handler.postDelayed(r, 400L)
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        stopDelete()
                        if (!deleteHeld) deleteOne()
                        true
                    }
                    else -> true
                }
            }
        } catch (e: Exception) {}
    }

    private fun stopDelete() {
        deleteRunnable?.let { handler.removeCallbacks(it) }
        deleteRunnable = null
        deleteHeld = false
    }

    private fun deleteOne() {
        try {
            clearSuggestions()
            currentInputConnection?.deleteSurroundingText(1, 0)
        } catch (e: Exception) {}
    }

    private fun blend(c: Int, other: Int, f: Float): Int {
        return Color.rgb(
            (Color.red(c) + (Color.red(other) - Color.red(c)) * f).toInt(),
            (Color.green(c) + (Color.green(other) - Color.green(c)) * f).toInt(),
            (Color.blue(c) + (Color.blue(other) - Color.blue(c)) * f).toInt()
        )
    }

    private fun keyTextColor(): Int {
        val c = ThemeConfig.accentHex.toColorInt()
        val lum = 0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)
        return if (lum > 150) Color.BLACK else Color.WHITE
    }

    private fun keyDrawable(): android.graphics.drawable.Drawable {
        val accent = ThemeConfig.accentHex.toColorInt()
        val r = dp(ThemeConfig.keyRadiusDp).toFloat()
        val top = blend(accent, Color.WHITE, 0.42f)
        val bottom = blend(accent, Color.BLACK, 0.20f)
        val normal = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(top, accent, bottom)).apply {
            cornerRadius = r
            setStroke(dp(1), blend(accent, Color.WHITE, 0.55f))
        }
        val pressed = GradientDrawable().apply {
            cornerRadius = r
            setColor(blend(accent, Color.BLACK, 0.22f))
            setStroke(dp(1), blend(accent, Color.WHITE, 0.35f))
        }
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), pressed)
            addState(intArrayOf(), normal)
        }
    }



    private fun enterDrawable(): android.graphics.drawable.Drawable {
        return if (ThemeConfig.accentHex.equals("#C41E3A", ignoreCase = true)) {
            blackKeyDrawable()
        } else {
            redKeyDrawable()
        }
    }

    private fun blackKeyDrawable(): android.graphics.drawable.Drawable {
        val r = dp(ThemeConfig.keyRadiusDp).toFloat()
        val normal = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(
            Color.parseColor("#3A3A3A"), Color.parseColor("#151515"), Color.parseColor("#050505")
        )).apply {
            cornerRadius = r
            setStroke(dp(1), Color.parseColor("#6A6A6A"))
        }
        val pressed = GradientDrawable().apply {
            cornerRadius = r
            setColor(Color.parseColor("#000000"))
            setStroke(dp(1), Color.parseColor("#888888"))
        }
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), pressed)
            addState(intArrayOf(), normal)
        }
    }

    private fun redKeyDrawable(): android.graphics.drawable.Drawable {
        val r = dp(ThemeConfig.keyRadiusDp).toFloat()
        val top = Color.parseColor("#E63950")
        val bottom = Color.parseColor("#B0162E")
        val normal = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(top, Color.parseColor("#C41E3A"), bottom)).apply {
            cornerRadius = r
            setStroke(dp(1), Color.parseColor("#FF8A9A"))
        }
        val pressed = GradientDrawable().apply {
            cornerRadius = r
            setColor(Color.parseColor("#8E1024"))
        }
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), pressed)
            addState(intArrayOf(), normal)
        }
    }

    private fun styleBottom(v: View) {
        val ids = listOf(R.id.btnEmoji, R.id.btnShift, R.id.btnSpace, R.id.btnSearch, R.id.btnClip, R.id.btnGear, R.id.btnDelete, R.id.btnReturn)
        for (id in ids) {
            try {
                val b = v.findViewById<Button>(id)
                // A wrapped second line made the Enter key taller than the rest of the row.
                b.isAllCaps = false
                b.maxLines = 1
                b.isSingleLine = true
                b.setPadding(dp(2), 0, dp(2), 0)
                val lp = b.layoutParams as LinearLayout.LayoutParams
                lp.height = dp(50)
                if (id == R.id.btnReturn) {
                    b.background = InsetDrawable(enterDrawable(), dp(1), 0, dp(1), 0)
                    b.setTextColor(Color.WHITE)
                    b.text = enterLabel()
                    b.textSize = 12f
                    lp.weight = 1.6f
                } else {
                    b.background = InsetDrawable(keyDrawable(), dp(1), 0, dp(1), 0)
                    b.setTextColor(keyTextColor())
                    b.textSize = 15f
                }
                b.layoutParams = lp
            } catch (e: Exception) {}
        }
    }

    override fun onStartInputView(info: android.view.inputmethod.EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        try {
            stopDelete()
            dismissPreview()
            captureEditorInfo(info)
            ThemeConfig.load(this)
            rootView?.findViewById<View>(R.id.kbRoot)?.setBackgroundColor(ThemeConfig.bgHex.toColorInt())
            buildQwerty()
            buildEmojis()
            rootView?.let { styleBottom(it) }
            autoCapNext()
        } catch (e: Exception) {}
    }

    override fun onUpdateSelection(
        oldSelStart: Int, oldSelEnd: Int, newSelStart: Int, newSelEnd: Int,
        candidatesStart: Int, candidatesEnd: Int
    ) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        try {
            if (shiftLocked || uppercase) return
            val before = currentInputConnection?.getTextBeforeCursor(2, 0)?.toString() ?: return
            val sentenceStart = before.isEmpty() || before.endsWith("\n") ||
                (before.length >= 2 && before[0] in ".!?" && before[1].isWhitespace())
            if (sentenceStart) autoCapNext()
        } catch (e: Exception) {}
    }

    override fun onFinishInput() {
        stopDelete()
        super.onFinishInput()
    }

    private fun recentEmojis(): List<String> {
        return try {
            val raw = getSharedPreferences("aimoji", MODE_PRIVATE).getString("recent_emojis", "") ?: ""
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
            getSharedPreferences("aimoji", MODE_PRIVATE)
                .edit().putString("recent_emojis", cur.take(10).joinToString("|")).apply()
        } catch (ex: Exception) {}
    }

    private fun sendEmoji(e: String) {
        try {
            buzz()
            currentInputConnection?.commitText(ThemeConfig.applySkinTone(e), 1)
            rememberEmoji(e)
        } catch (ex: Exception) {}
    }

    private fun buildEmojis() {
        try {
            val list = ThemeConfig.pinnedTop10.map { ThemeConfig.applySkinTone(it) }
            emojiRow.adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, list)
            emojiRow.setOnItemClickListener { _, _, pos, _ -> sendEmoji(list[pos]) }
        } catch (e: Exception) {}
    }

    private fun toggleMode() {
        try {
            emojiMode = !emojiMode
            if (emojiMode) {
                clipMode = false
                clipScroll?.visibility = View.GONE
                keysContainer.visibility = View.GONE
                emojiRow.visibility = View.VISIBLE
            } else {
                keysContainer.visibility = View.VISIBLE
                emojiRow.visibility = View.GONE
            }
        } catch (e: Exception) {}
    }

    private fun tick() {
        try {
            if (ThemeConfig.vibrateMs <= 0) return
            val vib = getSystemService(VIBRATOR_SERVICE) as Vibrator
            if (Build.VERSION.SDK_INT >= 26) {
                vib.vibrate(VibrationEffect.createOneShot(14L, 95))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(14L)
            }
        } catch (e: Exception) {}
    }

    private inner class KeyFeedbackDrawable(ctx: Context, private val host: View) : Drawable() {
        private val pts = ArrayList<FloatArray>()
        private var ch: Char? = null
        private var fx = 0f
        private var fy = 0f
        private var kw = 0f
        private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dp(5).toFloat()
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        private val bubble = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = dp(28).toFloat()
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        private val rect = RectF()
        private val path = Path()

        fun show(points: List<FloatArray>, c: Char?, x: Float, y: Float, keyWidth: Int) {
            pts.clear()
            pts.addAll(points)
            ch = c
            fx = x
            fy = y
            kw = keyWidth.toFloat()
            // ViewOverlay drawables have empty bounds unless set, which broke both the
            // horizontal clamp and invalidation, leaving a stale letter floating on screen.
            if (host.width > 0 && host.height > 0) setBounds(0, 0, host.width, host.height)
            invalidateSelf()
        }

        fun clear() {
            pts.clear()
            ch = null
            if (host.width > 0 && host.height > 0) setBounds(0, 0, host.width, host.height)
            invalidateSelf()
            host.invalidate()
        }

        override fun draw(canvas: Canvas) {
            if (pts.size < 2 && ch == null) return
            val loc = IntArray(2)
            host.getLocationOnScreen(loc)
            val accent = ThemeConfig.accentHex.toColorInt()
            stroke.color = Color.argb(190, Color.red(accent), Color.green(accent), Color.blue(accent))
            path.reset()
            var first = true
            for (p in pts) {
                val x = p[0] - loc[0]
                val y = p[1] - loc[1]
                if (first) { path.moveTo(x, y); first = false } else path.lineTo(x, y)
            }
            canvas.drawPath(path, stroke)
            val c = ch ?: return
            val w = kw.coerceAtLeast(dp(36).toFloat())
            val h = dp(54).toFloat()
            val left = (fx - loc[0] - w / 2f).coerceIn(0f, (host.width - w).coerceAtLeast(0f))
            val top = (fy - loc[1] - h - dp(10)).coerceAtLeast(0f)
            rect.set(left, top, left + w, top + h)
            bubble.color = accent
            canvas.drawRoundRect(rect, dp(12).toFloat(), dp(12).toFloat(), bubble)
            val lum = 0.299 * Color.red(accent) + 0.587 * Color.green(accent) + 0.114 * Color.blue(accent)
            text.color = if (lum > 150) Color.BLACK else Color.WHITE
            val label = if (uppercase || shiftLocked) c.uppercase() else c.toString()
            val baseline = rect.centerY() - (text.descent() + text.ascent()) / 2f
            canvas.drawText(label, rect.centerX(), baseline, text)
        }

        override fun setAlpha(alpha: Int) {}
        override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) {}
        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = android.graphics.PixelFormat.TRANSLUCENT
    }
}
package com.aimoji.keyboardpackage com.aimoji.keyboardpackage com.aimoji.keyboard

import android.content.Intent
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.StateListDrawable
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.GridView
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import androidx.core.graphics.toColorInt

class AimojiIME : InputMethodService() {

    private var uppercase = false
    private var shiftLocked = false
    private var symbolsMode = false
    private var lastSpaceTime = 0L
    private var lastWasSpace = false
    private var editorAction: Int = 0
    private var multiLineField: Boolean = false
    private var noEnterAction: Boolean = false
    private val learnedWords = mutableSetOf<String>()
    private lateinit var keysContainer: LinearLayout
    private lateinit var emojiRow: GridView
    private var emojiMode = false
    private var clipScroll: ScrollView? = null
    private var clipInner: LinearLayout? = null
    private var clipMode = false
    private var clipListenerRegistered = false
    private var rootView: View? = null
    private var feedbackView: KeyFeedbackDrawable? = null
    private var feedbackClearRun: Runnable? = null
    private var suggestRow: LinearLayout? = null
    private var lastWordLen = 0
    private var preview: PopupWindow? = null
    private var previewChar: Char? = null

    private val letterKeys = mutableListOf<Triple<Button, Char, IntArray>>()
    private var glidePath = ""
    private var glideStart = 0L
    private val glidePoints = mutableListOf<FloatArray>()
    private var glideEndChar: Char? = null
    private var glideLastX = 0f
    private var glideLastY = 0f

    private val handler = Handler(Looper.getMainLooper())
    private var deleteRunnable: Runnable? = null
    private var deleteHeld = false
    private var deleteDelay = 95L

    private val dictionary by lazy { (Words.list + wordBank).distinct() }

    private val wordBank = listOf(
        "blessed", "kuntry", "country", "family", "love", "howdy", "truck", "music",
        "party", "fixin", "yall", "amen", "jesus", "friday", "night", "hello", "thanks",
        "please", "good", "morning", "tonight", "friend", "forever", "carolina", "texas",
        "hi", "me", "go", "my", "we", "he", "be", "do", "so", "to", "up", "us", "it", "is",
        "in", "on", "at", "as", "an", "or", "of", "if", "no", "by", "oh", "ok",
        "let's", "don't", "can't", "won't", "isn't", "i'm", "you're", "we're",
        "they're", "i'll", "we'll", "that's", "it's", "you'll", "he's", "she's"
    )

    override fun onCreateInputView(): View {
        val v = layoutInflater.inflate(R.layout.keyboard_view, null)
        rootView = v
        applyEdgeToEdgeInsets(v)
        keysContainer = v.findViewById(R.id.keysContainer)
        emojiRow = v.findViewById(R.id.emojiGrid)
        ThemeConfig.load(this)
        try {
            learnedWords.addAll(getSharedPreferences("aimoji", MODE_PRIVATE).getStringSet("swipe_learned", emptySet()) ?: emptySet())
        } catch (e: Exception) {}

        try {
            v.findViewById<View>(R.id.kbRoot).setBackgroundColor(ThemeConfig.bgHex.toColorInt())
        } catch (e: Exception) {}

        setupSuggestionRow(v)
        buildQwerty()
        buildEmojis()
        wire(v, R.id.btnEmoji) { toggleMode() }
        wire(v, R.id.btnSpace) { onSpace() }
        wire(v, R.id.btnReturn) { handleEnter() }
        wire(v, R.id.btnSearch) { onSearchKey() }
        wire(v, R.id.btnClip) { toggleClipboard() }
        setupClipboardPanel(v)
        registerClipboardListener()
        wire(v, R.id.btnShift) { onShift() }
        wire(v, R.id.btnGear) { openSettings() }
        setupDelete(v)
        styleBottom(v)
        updateShift()
        val fb = KeyFeedbackDrawable(this, v)
        try { v.overlay.add(fb) } catch (e: Exception) {}
        feedbackView = fb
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
            clearSuggestions()
            buzz()
            // Punctuation hugs the previous word: "word ," becomes "word,".
            val isPunct = s.length == 1 && !s[0].isLetterOrDigit() && s != " "
            if (isPunct) {
                val ic = currentInputConnection
                val lastChar = ic?.getTextBeforeCursor(1, 0)?.toString()?.lastOrNull()
                    ?: ic?.getTextBeforeCursor(8, 0)?.toString()?.lastOrNull()
                if (lastChar == ' ') ic?.deleteSurroundingText(1, 0)
            }
            val text = if (uppercase || shiftLocked) s.uppercase() else s
            currentInputConnection?.commitText(text, 1)
            if (s.length == 1 && s[0].isLetter()) {
                val typedWord = Regex("[A-Za-z]+$")
                    .find(currentInputConnection?.getTextBeforeCursor(30, 0)?.toString().orEmpty())
                    ?.value?.lowercase()
                if (typedWord != null) showPicSuggestions(typedWord)
            }
            lastWasSpace = false
            if (uppercase && !shiftLocked) {
                uppercase = false
                buildQwerty()
                updateShift()
            }
        } catch (e: Exception) {}
    }

    private fun onShift() {
        try {
            if (shiftLocked) {
                shiftLocked = false
                uppercase = false
            } else if (uppercase) {
                shiftLocked = true
                uppercase = true
            } else {
                uppercase = true
            }
            buildQwerty()
            updateShift()
            buzz()
        } catch (e: Exception) {}
    }


    private val nextWordMap = mapOf(
        "i" to listOf("am", "have", "love", "need", "want"),
        "you" to listOf("are", "can", "have", "know", "too"),
        "we" to listOf("are", "can", "will", "have", "need"),
        "they" to listOf("are", "have", "will", "can"),
        "how" to listOf("are", "is", "do", "about"),
        "what" to listOf("is", "are", "do", "about"),
        "thank" to listOf("you"),
        "let's" to listOf("go", "see", "do", "pray"),
        "good" to listOf("morning", "night", "job", "day"),
        "god" to listOf("bless", "is", "loves"),
        "love" to listOf("you", "it", "this"),
        "see" to listOf("you", "it"),
        "the" to listOf("best", "same", "lord", "world"),
        "my" to listOf("wife", "family", "heart", "friend"),
        "your" to listOf("own", "heart", "family"),
        "have" to listOf("a", "to", "been"),
        "going" to listOf("to", "home", "back"),
        "cant" to listOf("wait", "believe", "stop"),
        "can't" to listOf("wait", "believe", "stop")
    )
    private val commonNext = listOf("the", "and", "you", "to", "it", "is", "a", "that")

    private fun predictNext(prev: String): List<String> {
        val p = prev.lowercase().trim()
        val mapped = nextWordMap[p]
        return if (mapped != null) (mapped + commonNext).distinct().take(6)
        else commonNext
    }

    private fun showNextWordSuggestions() {
        try {
            val before = currentInputConnection?.getTextBeforeCursor(40, 0)?.toString() ?: return
            val prev = before.trim().split(Regex("\\s+")).lastOrNull()?.trim() ?: return
            if (prev.isEmpty()) return
            lastWordLen = 0
            showMixedSuggestions(emptyList(), prev.lowercase())
        } catch (e: Exception) {}
    }

    private fun onSpace() {
        try {
            clearSuggestions()
            buzz()
            val now = System.currentTimeMillis()
            if (lastWasSpace && now - lastSpaceTime < 650L) {
                currentInputConnection?.deleteSurroundingText(1, 0)
                currentInputConnection?.commitText(". ", 1)
                lastWasSpace = false
                autoCapNext()
            } else {
                autocorrectPreviousWord()
                currentInputConnection?.commitText(" ", 1)
                lastWasSpace = true
                lastSpaceTime = now
                showNextWordSuggestions()
            }
        } catch (e: Exception) {}
    }

    private fun shouldAutoCapitalize(): Boolean {
        return try {
            val before = currentInputConnection?.getTextBeforeCursor(4, 0)?.toString() ?: return false
            if (before.isEmpty()) return true
            val trimmed = before.trimEnd()
            if (trimmed.isEmpty()) return true
            val last = trimmed.last()
            last == '\n' || last == '.' || last == '!' || last == '?'
        } catch (e: Exception) { false }
    }

    private fun autoCapNext() {
        try {
            if (shiftLocked || uppercase) return
            if (shouldAutoCapitalize()) {
                uppercase = true
                buildQwerty()
                updateShift()
            }
        } catch (e: Exception) {}
    }

    private fun updateShift() {
        try {
            val b = rootView?.findViewById<Button>(R.id.btnShift) ?: return
            b.text = if (shiftLocked) "\u21EA" else "\u21E7"
            b.setTextColor(if (shiftLocked) Color.parseColor("#0A0A0A") else keyTextColor())
            b.background = InsetDrawable(
                if (shiftLocked) shiftLockedDrawable() else keyDrawable(), dp(1), 0, dp(1), 0
            )
        } catch (e: Exception) {}
    }

    private fun shiftLockedDrawable(): android.graphics.drawable.Drawable {
        val r = dp(ThemeConfig.keyRadiusDp).toFloat()
        val normal = GradientDrawable().apply {
            cornerRadius = r
            setColor(Color.parseColor(ThemeConfig.accent2Hex))
            setStroke(dp(1), Color.WHITE)
        }
        return normal
    }

    private fun newline() {
        try {
            clearSuggestions()
            currentInputConnection?.commitText("\n", 1)
            lastWasSpace = false
            autoCapNext()
        } catch (e: Exception) {}
    }

    private fun captureEditorInfo(info: android.view.inputmethod.EditorInfo?) {
        try {
            if (info == null) return
            val action = info.imeOptions and android.view.inputmethod.EditorInfo.IME_MASK_ACTION
            multiLineField = (info.inputType and android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0
            noEnterAction =
                (info.imeOptions and android.view.inputmethod.EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
            editorAction = if (action == android.view.inputmethod.EditorInfo.IME_ACTION_NONE) 0 else action
        } catch (e: Exception) {}
    }

    private fun enterLabel(): String = when {
        multiLineField -> "Enter"
        editorAction == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH -> "Search"
        editorAction == android.view.inputmethod.EditorInfo.IME_ACTION_SEND -> "Send"
        editorAction == android.view.inputmethod.EditorInfo.IME_ACTION_GO -> "Go"
        editorAction == android.view.inputmethod.EditorInfo.IME_ACTION_NEXT -> "Next"
        editorAction == android.view.inputmethod.EditorInfo.IME_ACTION_DONE -> "Done"
        else -> "Enter"
    }

    // Read the field's action live at press time. A cached copy can be stale and made the
    // Enter key silently do nothing in some apps.
    private fun liveEditorInfo(): android.view.inputmethod.EditorInfo? = currentInputEditorInfo

    private fun liveAction(): Int {
        return try {
            val info = liveEditorInfo() ?: return 0
            val action = info.imeOptions and android.view.inputmethod.EditorInfo.IME_MASK_ACTION
            if (action == android.view.inputmethod.EditorInfo.IME_ACTION_NONE) 0 else action
        } catch (e: Exception) {
            0
        }
    }

    private fun liveMultiLine(): Boolean {
        return try {
            val info = liveEditorInfo() ?: return false
            (info.inputType and android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0
        } catch (e: Exception) {
            false
        }
    }

    // Enter should submit when the field asks for an action. A raw newline is turned into a
    // space by single-line search and chat fields, which is why it appeared to do nothing.
    private fun handleEnter() {
        try {
            clearSuggestions()
            buzz()
            val ic = currentInputConnection ?: return
            val action = liveAction()
            val info = liveEditorInfo()
            val noAction = info != null &&
                (info.imeOptions and android.view.inputmethod.EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
            when {
                action != 0 -> ic.performEditorAction(action)
                liveMultiLine() && !noAction -> ic.commitText("\n", 1)
                else -> {
                    if (!sendEnterKeyEvent(ic)) ic.performEditorAction(android.view.inputmethod.EditorInfo.IME_ACTION_DONE)
                }
            }
            lastWasSpace = false
            autoCapNext()
        } catch (e: Exception) {}
    }

    private fun sendEnterKeyEvent(ic: android.view.inputmethod.InputConnection): Boolean {
        return try {
            val now = android.os.SystemClock.uptimeMillis()
            ic.sendKeyEvent(android.view.KeyEvent(now, now, android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_ENTER, 0))
            ic.sendKeyEvent(android.view.KeyEvent(now, now, android.view.KeyEvent.ACTION_UP, android.view.KeyEvent.KEYCODE_ENTER, 0))
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun textToSearch(): String {
        return try {
            val selected = currentInputConnection?.getSelectedText(0)?.toString()
            if (!selected.isNullOrBlank()) return selected.trim()
            val before = currentInputConnection?.getTextBeforeCursor(120, 0)?.toString().orEmpty()
            val words = before.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            // A short phrase reads better as a query than its final word alone.
            if (words.size in 1..6) words.joinToString(" ") else words.lastOrNull().orEmpty()
        } catch (e: Exception) {
            ""
        }
    }

    private fun openWebSearch(query: String) {
        try {
            val url = if (query.isBlank()) "https://www.google.com"
            else "https://www.google.com/search?q=" + android.net.Uri.encode(query)
            val i = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url))
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(i)
        } catch (e: Exception) {}
    }

    // The search key must always do something visible. If the app declares a search/send/go
    // action we fire it; otherwise we search the current word on the web.
    private fun onSearchKey() {
        try {
            clearSuggestions()
            buzz()
            val ic = currentInputConnection
            val action = liveAction()
            // Only a real search action belongs here. Send/Next/Done must never fire from the
            // search key, or it just sends the message the user was still writing.
            if (action == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH && ic != null) {
                ic.performEditorAction(action)
            } else {
                openWebSearch(textToSearch())
            }
            lastWasSpace = false
        } catch (e: Exception) {}
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun navBarHeightPx(): Int {
        return try {
            val id = resources.getIdentifier("navigation_bar_height", "dimen", "android")
            if (id > 0) resources.getDimensionPixelSize(id) else dp(48)
        } catch (e: Exception) {
            dp(48)
        }
    }

    // Android 16 draws apps edge to edge, so the keyboard would slide under the navigation
    // bar and clip the bottom row. Pad the root by the real system bar insets instead.
    private fun applyEdgeToEdgeInsets(v: View) {
        try {
            val root = v.findViewById<View>(R.id.kbRoot) ?: return
            androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
                try {
                    val bars = insets.getInsets(
                        androidx.core.view.WindowInsetsCompat.Type.systemBars() or
                            androidx.core.view.WindowInsetsCompat.Type.displayCutout()
                    )
                    val bottom = if (bars.bottom > 0) bars.bottom else navBarHeightPx()
                    view.setPadding(dp(6), dp(6), dp(6), dp(6) + bottom)
                } catch (e: Exception) {}
                insets
            }
            androidx.core.view.ViewCompat.requestApplyInsets(root)
        } catch (e: Exception) {}
    }

    private fun keyButton(label: String): Button {
        val b = Button(this)
        b.text = label
        b.textSize = 18f
        b.setTextColor(keyTextColor())
        try { b.background = InsetDrawable(keyDrawable(), dp(1), 0, dp(1), 0) } catch (e: Exception) {}
        val lp = LinearLayout.LayoutParams(dp(46), dp(ThemeConfig.keyHeightDp))
        lp.setMargins(0, 2, 0, 2)
        b.layoutParams = lp
        return b
    }

    private fun buildQwerty() {
        try {
            keysContainer.removeAllViews()
            letterKeys.clear()
            keysContainer.addView(punctuationRow())
            if (ThemeConfig.showNumberRow) keysContainer.addView(numberStrip())
            if (symbolsMode) {
                addSymbolRow(listOf("(", ")", "[", "]", "{", "}", "<", ">", "|"))
                addSymbolRow(listOf("\$", "¢", "€", "£", "¥", "%", "‰", "°", "^"))
                addSymbolRow(listOf("+", "=", "@", "#", "&", "*", "/", "\\", "~"))
                addSymbolRow(listOf("`", "_", "©", "®", "™", "✓", "•", "√", "π"))
            } else {
                addLetterRow("qwertyuiop", 0f)
                addLetterRow("asdfghjkl", 0.5f)
                addLetterRow("zxcvbnm", 1.5f)
            }
        } catch (e: Exception) {}
    }

    private fun punctuationRow(): View {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        for (symbol in listOf(",", ".", "?", "!", "'", "\"", "-", ":", ";")) {
            val b = keyButton(symbol)
            b.textSize = 16f
            b.layoutParams = LinearLayout.LayoutParams(0, dp(40), 1f).apply {
                setMargins(dp(1), dp(2), dp(1), dp(2))
            }
            b.setOnClickListener { type(symbol) }
            row.addView(b)
        }
        val toggle = keyButton(if (symbolsMode) "ABC" else "?123")
        toggle.textSize = 11f
        toggle.layoutParams = LinearLayout.LayoutParams(0, dp(40), 1f).apply {
            setMargins(dp(1), dp(2), dp(1), dp(2))
        }
        toggle.setOnClickListener {
            symbolsMode = !symbolsMode
            buildQwerty()
        }
        row.addView(toggle)
        return row
    }

    private fun addSymbolRow(symbols: List<String>) {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        for (symbol in symbols) {
            val b = keyButton(symbol)
            b.textSize = 18f
            b.layoutParams = LinearLayout.LayoutParams(0, dp(40), 1f).apply {
                setMargins(dp(1), dp(2), dp(1), dp(2))
            }
            b.setOnClickListener { type(symbol) }
            row.addView(b)
        }
        keysContainer.addView(row)
    }

    private fun stripKey(label: String, textSize: Float = 16f): Button {
        val b = keyButton(label)
        b.textSize = textSize
        b.layoutParams = LinearLayout.LayoutParams(dp(42), dp(40)).apply {
            setMargins(dp(1), dp(2), dp(1), dp(2))
        }
        return b
    }

    private fun numberStrip(): View {
        val scroll = HorizontalScrollView(this)
        scroll.isHorizontalScrollBarEnabled = false
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        for (ch in "1234567890") {
            val b = stripKey(ch.toString())
            b.setOnClickListener { type(ch.toString()) }
            row.addView(b)
        }
        val paste = stripKey("\uD83D\uDCCB", 20f)
        paste.setOnClickListener { pasteClipboard() }
        row.addView(paste)
        val copy = stripKey("\uD83D\uDCC4", 20f)
        copy.setOnClickListener { copySelection() }
        row.addView(copy)
        for (e in recentEmojis()) {
            val b = stripKey(e, 22f)
            b.setOnClickListener { sendEmoji(e) }
            row.addView(b)
        }
        scroll.addView(row)
        return scroll
    }

    private fun addLetterRow(letters: String, offset: Float) {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        if (offset > 0f) {
            val spacer = View(this)
            spacer.layoutParams = LinearLayout.LayoutParams(0, dp(ThemeConfig.keyHeightDp), offset)
            row.addView(spacer)
        }
        for (c in letters) {
            val label = if (uppercase || shiftLocked) c.uppercase() else c.toString()
            val b = keyButton(label)
            val lp = LinearLayout.LayoutParams(0, dp(ThemeConfig.keyHeightDp), 1f)
            lp.setMargins(0, 2, 0, 2)
            b.layoutParams = lp
            val loc = intArrayOf(0, 0)
            letterKeys.add(Triple(b, c, loc))
            b.setOnTouchListener { view, ev -> handleGlide(view, c, ev) }
            row.addView(b)
        }
        if (offset > 0f) {
            val spacer = View(this)
            spacer.layoutParams = LinearLayout.LayoutParams(0, dp(ThemeConfig.keyHeightDp), offset)
            row.addView(spacer)
        }
        keysContainer.addView(row)
    }

    private fun pathTravelDistance(): Float {
        var total = 0f
        for (i in 1 until glidePoints.size) {
            val dx = glidePoints[i][0] - glidePoints[i - 1][0]
            val dy = glidePoints[i][1] - glidePoints[i - 1][1]
            total += kotlin.math.sqrt(dx * dx + dy * dy)
        }
        return total
    }

    private fun handleGlide(view: View, c: Char, ev: MotionEvent): Boolean {
        return try {
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    glidePath = c.toString()
                    glideEndChar = null
                    glideLastX = ev.rawX
                    glideLastY = ev.rawY
                    glidePoints.clear()
                    glidePoints.add(floatArrayOf(ev.rawX, ev.rawY))
                    glideStart = System.currentTimeMillis()
                    feedbackView?.show(glidePoints, c, ev.rawX, ev.rawY, dp(42))
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    captureSegment(glideLastX, glideLastY, ev.rawX, ev.rawY)
                    glideLastX = ev.rawX
                    glideLastY = ev.rawY
                    feedbackView?.show(glidePoints, glidePath.lastOrNull(), ev.rawX, ev.rawY, dp(42))
                    true
                }
                MotionEvent.ACTION_UP -> {
                    captureSegment(glideLastX, glideLastY, ev.rawX, ev.rawY)
                    glideLastX = ev.rawX
                    glideLastY = ev.rawY
                    glideEndChar = nearestKeyAny(ev.rawX, ev.rawY)
                    val travelled = pathTravelDistance()
                    val durationMs = System.currentTimeMillis() - glideStart
                    val crossedKeys = glidePath.length > 1 ||
                        (glideEndChar != null && glideEndChar != c)
                    if (travelled > dp(24) && crossedKeys) {
                        commitGlide(glidePath, travelled, durationMs)
                    } else {
                        if (travelled > dp(10)) saveTrace(glidePath, emptyList(), travelled, durationMs, false)
                        type(c.toString())
                    }
                    feedbackClearRun?.let { handler.removeCallbacks(it) }
                    val clearRun = Runnable { feedbackView?.clear() }
                    feedbackClearRun = clearRun
                    handler.postDelayed(clearRun, 120L)
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    feedbackClearRun?.let { handler.removeCallbacks(it) }
                    feedbackView?.clear()
                    true
                }
                else -> false
            }
        } catch (e: Exception) {
            false
        }
    }



    private fun showPreview(ch: Char) {
        try {
            if (previewChar == ch) return
            previewChar = ch
            var anchor: Button? = null
            for (item in letterKeys) if (item.second == ch) { anchor = item.first; break }
            if (anchor == null) return
            val loc = IntArray(2)
            anchor.getLocationOnScreen(loc)
            val tv = TextView(this)
            tv.text = ch.uppercase()
            tv.textSize = 26f
            tv.gravity = Gravity.CENTER
            tv.setTextColor(keyTextColor())
            tv.background = keyDrawable()
            val w = anchor.width
            val h = dp(56)
            if (preview == null) {
                preview = PopupWindow(tv, w, h, false).apply {
                    isOutsideTouchable = false
                    isFocusable = false
                }
            } else {
                preview!!.width = w
                preview!!.height = h
                preview!!.contentView = tv
            }
            preview!!.showAtLocation(anchor, Gravity.NO_GRAVITY, loc[0], loc[1] - h - dp(4))
        } catch (e: Exception) {}
    }

    private fun dismissPreview() {
        try {
            preview?.dismiss()
            preview = null
            previewChar = null
        } catch (e: Exception) {}
    }

    private fun captureSegment(x1: Float, y1: Float, x2: Float, y2: Float) {
        try {
            val dx = x2 - x1
            val dy = y2 - y1
            val dist = kotlin.math.sqrt(dx * dx + dy * dy)
            val steps = kotlin.math.max(1, (dist / dp(5)).toInt())
            for (i in 1..steps) {
                val f = i.toFloat() / steps
                val x = x1 + dx * f
                val y = y1 + dy * f
                glidePoints.add(floatArrayOf(x, y))
                val ch = nearestLetter(x, y)
                if (ch != null && glidePath.lastOrNull() != ch) {
                    glidePath += ch
                    tick()
                }
            }
        } catch (e: Exception) {}
    }

    private fun nearestKeyAny(x: Float, y: Float): Char? {
        var best: Char? = null
        var bestDist = Float.MAX_VALUE
        for (item in letterKeys) {
            try {
                val b = item.first
                val loc = item.third
                b.getLocationOnScreen(loc)
                val dx = x - (loc[0] + b.width / 2f)
                val dy = y - (loc[1] + b.height / 2f)
                val dist = dx * dx + dy * dy
                if (dist < bestDist) { bestDist = dist; best = item.second }
            } catch (e: Exception) {}
        }
        return best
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
        return if (bestDist <= dp(30) * dp(30)) best else null
    }


    private var lastCenters: Map<Char, FloatArray> = emptyMap()
    private var lastKbWidth: Float = 0f

    private fun saveTrace(path: String, ranked: List<String>, travelPx: Float, durationMs: Long, wasSwipe: Boolean) {
        try {
            val sb = StringBuilder()
            sb.append("gesture=").append(if (wasSwipe) "swipe" else "tap-classified").append("\n")
            sb.append("travel_px=").append(travelPx.toInt()).append("\n")
            sb.append("duration_ms=").append(durationMs).append("\n")
            sb.append("letters=").append(path).append("\n")
            sb.append("end=").append(glideEndChar ?: '?').append("\n")
            sb.append("points=")
            var i = 0
            while (i < glidePoints.size) {
                val p = glidePoints[i]
                sb.append(p[0].toInt()).append(",").append(p[1].toInt()).append(";")
                i += 3
            }
            sb.append("\nranked=").append(ranked.take(8).joinToString("|"))
            // Record the geometry the decoder actually used, so a trace can be replayed exactly.
            sb.append("\nkbw=").append(lastKbWidth.toInt())
            sb.append("\nkeymap=")
            try {
                for (ch in ('a'..'z')) {
                    val c = lastCenters[ch] ?: continue
                    sb.append(ch).append(",").append(c[0].toInt()).append(",").append(c[1].toInt()).append(";")
                }
            } catch (e: Exception) {}
            getSharedPreferences("aimoji", MODE_PRIVATE).edit()
                .putString("last_swipe_trace", sb.toString()).apply()
        } catch (e: Exception) {}
    }

    private fun applyWordShift(word: String): String = when {
        shiftLocked -> word.uppercase()
        uppercase && word.isNotEmpty() -> word.replaceFirstChar { it.uppercase() }
        else -> word
    }

    private fun commitGlide(path: String, travelPx: Float, durationMs: Long) {
        try {
            val ranked = rankWords(path)
            val picked = ranked.firstOrNull() ?: guessWord(path)
            val word = applyWordShift(picked)
            buzz()
            currentInputConnection?.commitText(word + " ", 1)
            if (uppercase && !shiftLocked) {
                uppercase = false
                buildQwerty()
                updateShift()
            }
            lastWordLen = word.length + 1
            saveTrace(path, ranked, travelPx, durationMs, true)
            showMixedSuggestions(ranked.drop(1).take(2), picked.lowercase())
        } catch (e: Exception) {}
    }

    private fun lcs(a: String, b: String): Int {
        val dp = IntArray(b.length + 1)
        for (i in 1..a.length) {
            var prev = 0
            for (j in 1..b.length) {
                val tmp = dp[j]
                dp[j] = if (a[i - 1] == b[j - 1]) prev + 1 else maxOf(dp[j], dp[j - 1])
                prev = tmp
            }
        }
        return dp[b.length]
    }

    private fun samplePath(points: List<FloatArray>, n: Int): List<FloatArray> {
        if (points.isEmpty()) return emptyList()
        if (points.size == 1) return List(n) { points[0] }
        val out = ArrayList<FloatArray>(n)
        for (i in 0 until n) {
            val t = i.toFloat() / (n - 1) * (points.size - 1)
            val lo = t.toInt().coerceIn(0, points.size - 1)
            val hi = (lo + 1).coerceAtMost(points.size - 1)
            val f = t - lo
            out.add(floatArrayOf(
                points[lo][0] + (points[hi][0] - points[lo][0]) * f,
                points[lo][1] + (points[hi][1] - points[lo][1]) * f
            ))
        }
        return out
    }

    private fun keyCenters(): Map<Char, FloatArray> {
        val map = HashMap<Char, FloatArray>()
        for (item in letterKeys) {
            try {
                val b = item.first
                val loc = item.third
                b.getLocationOnScreen(loc)
                map.putIfAbsent(item.second, floatArrayOf(loc[0] + b.width / 2f, loc[1] + b.height / 2f))
            } catch (e: Exception) {}
        }
        return map
    }

    private fun dtw(a: List<FloatArray>, b: List<FloatArray>): Double {
        if (a.isEmpty() || b.isEmpty()) return Double.MAX_VALUE
        var prev = DoubleArray(b.size + 1) { Double.MAX_VALUE }
        prev[0] = 0.0
        for (i in 1..a.size) {
            val cur = DoubleArray(b.size + 1) { Double.MAX_VALUE }
            for (j in 1..b.size) {
                val dx = (a[i - 1][0] - b[j - 1][0]).toDouble()
                val dy = (a[i - 1][1] - b[j - 1][1]).toDouble()
                val cost = kotlin.math.sqrt(dx * dx + dy * dy)
                cur[j] = cost + minOf(prev[j], cur[j - 1], prev[j - 1])
            }
            prev = cur
        }
        return prev[b.size]
    }

    private fun rankWords(path: String): List<String> {
        val letters = buildString {
            for (ch in path.lowercase()) if (lastOrNull() != ch) append(ch)
        }
        if (letters.isEmpty()) return emptyList()
        val first = letters.first()
        val last = glideEndChar ?: letters.last()
        val centers = keyCenters()
        lastCenters = centers
        val actual = samplePath(glidePoints, 16)
        val kbWidth = (rootView?.width ?: 1).toFloat().coerceAtLeast(1f)
        lastKbWidth = kbWidth
        var actualLen = 0.0
        for (i in 1 until actual.size) {
            val dx = (actual[i][0] - actual[i - 1][0]).toDouble()
            val dy = (actual[i][1] - actual[i - 1][1]).toDouble()
            actualLen += kotlin.math.sqrt(dx * dx + dy * dy)
        }
        val directX = (actual.first()[0] - actual.last()[0]).toDouble()
        val directY = (actual.first()[1] - actual.last()[1]).toDouble()
        val directDist = kotlin.math.sqrt(directX * directX + directY * directY).coerceAtLeast(1.0)
        val straightness = actualLen / directDist
        val startCenter = centers[first]
        val endCenter = centers[last]
        val endpointSpan = if (startCenter != null && endCenter != null) kotlin.math.sqrt(
            (startCenter[0] - endCenter[0]) * (startCenter[0] - endCenter[0]) +
            (startCenter[1] - endCenter[1]) * (startCenter[1] - endCenter[1])
        ) else kbWidth
        val shortSwipe = endpointSpan < kbWidth * 0.45 && letters.length <= 9
        // Don't let a short-word prior beat a longer word that the captured path strongly supports.
        // Requiring 90% coverage preserves genuine short words when a longer candidate is missing a key.
        val hasStrongLongerMatch = dictionary.any { candidate ->
            val candidateLetters = candidate.filter { it.isLetter() }
            val matchLetters = buildString {
                for (ch in candidateLetters) if (lastOrNull() != ch) append(ch)
            }
            matchLetters.length > 3 && matchLetters.length <= 15 &&
                matchLetters.firstOrNull() == first && matchLetters.lastOrNull() == last &&
                lcs(letters, matchLetters).toDouble() / matchLetters.length >= 0.90
        }
        val scored = ArrayList<Pair<Double, String>>()
        // Preserve apostrophes in the displayed candidate, but match its letter sequence to the glide.
        // Avoid pruning longer words solely because the swipe starts and ends near each other.
        for ((idx, w) in dictionary.withIndex()) {
            val candidateLetters = w.filter { it.isLetter() }
            // A swipe cannot revisit a key, so doubled letters collapse on the path as well.
            // Without this, words like "will", "all" and "good" are unfairly penalized.
            val matchLetters = buildString {
                for (ch in candidateLetters) if (lastOrNull() != ch) append(ch)
            }
            if (matchLetters.length < 2 || matchLetters.length > 15) continue
            if (matchLetters[0] != first) continue
            val wPoints = ArrayList<FloatArray>(matchLetters.length)
            var missing = false
            for (ch in matchLetters) {
                val c = centers[ch]
                if (c == null) { missing = true; break }
                wPoints.add(c)
            }
            if (missing) continue
            var idealLen = 0.0
            for (i in 1 until wPoints.size) {
                val ix = (wPoints[i][0] - wPoints[i - 1][0]).toDouble()
                val iy = (wPoints[i][1] - wPoints[i - 1][1]).toDouble()
                idealLen += kotlin.math.sqrt(ix * ix + iy * iy)
            }
            val dtwDist = dtw(actual, wPoints) / kotlin.math.max(actual.size, wPoints.size)
            val shape = dtwDist / kbWidth
            // How far apart this word's own first and last keys are. The short-word bonus
            // should only apply to genuinely compact words, not to a long straight slide.
            val candidateSpan = if (wPoints.size >= 2) kotlin.math.sqrt(
                (wPoints.first()[0] - wPoints.last()[0]) * (wPoints.first()[0] - wPoints.last()[0]) +
                    (wPoints.first()[1] - wPoints.last()[1]) * (wPoints.first()[1] - wPoints.last()[1])
            ) else kbWidth
            val lenPenalty = if (idealLen < 1.0) 0.0 else kotlin.math.abs(actualLen / idealLen - 1.0)
            val endPenalty = if (w.last() == last) 0.0 else {
                val a = centers[last]
                val b = centers[w.last()]
                val adjacent = a != null && b != null && kotlin.math.sqrt(
                    (a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1])
                ) < kbWidth / 10f * 1.7f
                if (adjacent) 0.10 else 0.40
            }
            val l = lcs(letters, matchLetters)
            val charSupport = l.toDouble() / letters.length
            val wordCoverage = l.toDouble() / matchLetters.length
            var score = if (shortSwipe) {
                val lengthScore = kotlin.math.abs(matchLetters.length - letters.length) * 0.12
                shape * 1.4 + lenPenalty * 0.6 + lengthScore + endPenalty + (1.0 - charSupport) * 0.05 + idx * 0.0000002
            } else {
                val expectedLen = (actualLen / (kbWidth / 10f)).coerceIn(2.0, 14.0)
                val lengthScore = kotlin.math.abs(matchLetters.length - expectedLen) * 0.01
                shape * 2.2 + lenPenalty * 0.9 + lengthScore + endPenalty + (1.0 - charSupport) * 0.20 + idx * 0.0000002
            }
            // Swipe paths can include incidental keys; use candidate-letter coverage rather than requiring an exact path string.
            // Contractions are worth preferring only when the swipe actually supports them as a whole.
            // Requiring half the captured path to be explained stops "we'll" winning a long noisy glide.
            if (w.contains("'") && wordCoverage >= 0.75 && charSupport >= 0.5) score -= 1.1
            // A word you picked from the suggestion row should get a nudge, not a veto.
            // A flat boost let one mistaken pick keep winning swipes it barely fits forever.
            if (learnedWords.contains(w) && charSupport >= 0.30) score -= 0.5
            if (!hasStrongLongerMatch && w.length <= 3 && w.last() == last &&
                candidateSpan < kbWidth * 0.45 &&
                (endpointSpan < kbWidth * 0.45 || straightness < 1.22)) {
                score -= 2.2
            }
            scored.add(Pair(score, w))
        }
        scored.sortBy { it.first }
        val out = ArrayList<String>()
        for (p in scored) {
            if (!out.contains(p.second)) out.add(p.second)
            if (out.size >= 8) break
        }
        if (straightness < 1.18 && endpointSpan < kbWidth * 0.60) {
            val exact = dictionary.firstOrNull {
                it.length == 2 && it[0] == first && it[1] == last
            }
            if (exact != null) {
                out.remove(exact)
                out.add(0, exact)
            }
        }
        return out
    }

    private fun guessWord(path: String): String {
        val ranked = rankWords(path)
        return if (ranked.isNotEmpty()) ranked[0] else (glideEndChar?.let { path.first().toString() + it } ?: path)
    }

    private fun setupClipboardPanel(root: View) {
        try {
            if (clipScroll != null) return
            val container = root.findViewById<LinearLayout>(R.id.kbRoot) ?: return
            val inner = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(8), dp(8), dp(8), dp(8))
            }
            val scroll = ScrollView(this).apply {
                visibility = View.GONE
                isVerticalScrollBarEnabled = false
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(230))
            }
            scroll.addView(inner)
            container.addView(scroll, 1)
            clipScroll = scroll
            clipInner = inner
        } catch (e: Exception) {}
    }

    private fun clipHistory(): MutableList<String> {
        return try {
            val raw = getSharedPreferences("aimoji", MODE_PRIVATE).getString("clip_history", "") ?: ""
            if (raw.isEmpty()) mutableListOf() else raw.split("\u0001").filter { it.isNotBlank() }.toMutableList()
        } catch (e: Exception) { mutableListOf() }
    }

    private fun rememberClip(text: String) {
        try {
            val t = text.trim()
            if (t.isEmpty() || t.length > 2000) return
            val h = clipHistory()
            h.removeAll { it == t }
            h.add(0, t)
            getSharedPreferences("aimoji", MODE_PRIVATE).edit()
                .putString("clip_history", h.take(12).joinToString("\u0001")).apply()
        } catch (e: Exception) {}
    }

    private fun registerClipboardListener() {
        if (clipListenerRegistered) return
        try {
            val cm = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
            cm.addPrimaryClipChangedListener {
                try {
                    val clip = cm.primaryClip
                    if (clip != null && clip.itemCount > 0) {
                        val txt = clip.getItemAt(0).coerceToText(this)?.toString()
                        if (!txt.isNullOrBlank()) rememberClip(txt)
                    }
                } catch (e: Exception) {}
            }
            clipListenerRegistered = true
        } catch (e: Exception) {}
    }

    private fun currentClipText(): String {
        return try {
            val cm = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
            val clip = cm.primaryClip
            if (clip != null && clip.itemCount > 0) clip.getItemAt(0).coerceToText(this)?.toString().orEmpty() else ""
        } catch (e: Exception) { "" }
    }

    private fun pasteClipText(text: String) {
        try {
            buzz()
            currentInputConnection?.commitText(text, 1)
            rememberClip(text)
            toggleClipboard()
        } catch (e: Exception) {}
    }

    private fun refreshClipboardPanel() {
        try {
            val inner = clipInner ?: return
            inner.removeAllViews()
            inner.setBackgroundColor(ThemeConfig.bgHex.toColorInt())
            val current = currentClipText()
            val history = clipHistory()
            if (current.isBlank() && history.isEmpty()) {
                val empty = TextView(this).apply {
                    text = "Nothing copied yet. Copy text in any app, or use the copy key in the number row."
                    textSize = 15f
                    setTextColor(keyTextColor())
                    setPadding(dp(10), dp(10), dp(10), dp(10))
                }
                inner.addView(empty)
                return
            }
            fun addItem(label: String, isCurrent: Boolean) {
                val tv = TextView(this)
                tv.text = if (isCurrent) "Clipboard now - tap to paste\n" + label else label
                tv.textSize = 15f
                tv.maxLines = 3
                tv.setTextColor(keyTextColor())
                tv.setPadding(dp(12), dp(10), dp(12), dp(10))
                tv.background = keyDrawable()
                val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                lp.setMargins(dp(4), dp(4), dp(4), dp(4))
                tv.layoutParams = lp
                tv.setOnClickListener { pasteClipText(label) }
                inner.addView(tv)
            }
            if (current.isNotBlank()) addItem(current, true)
            for (item in history) {
                if (item == current) continue
                addItem(item, false)
            }
            val clearBtn = Button(this).apply {
                text = "Clear clipboard history"
                textSize = 13f
                isAllCaps = false
                setTextColor(keyTextColor())
                background = keyDrawable()
                setOnClickListener {
                    try {
                        getSharedPreferences("aimoji", MODE_PRIVATE).edit().remove("clip_history").apply()
                    } catch (e: Exception) {}
                    refreshClipboardPanel()
                }
            }
            val clp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(40))
            clp.setMargins(dp(4), dp(8), dp(4), dp(4))
            clearBtn.layoutParams = clp
            inner.addView(clearBtn)
        } catch (e: Exception) {}
    }

    private fun toggleClipboard() {
        try {
            clipMode = !clipMode
            val scroll = clipScroll ?: return
            if (clipMode) {
                emojiMode = false
                emojiRow.visibility = View.GONE
                keysContainer.visibility = View.GONE
                clearSuggestions()
                refreshClipboardPanel()
                scroll.visibility = View.VISIBLE
            } else {
                scroll.visibility = View.GONE
                if (!emojiMode) keysContainer.visibility = View.VISIBLE
            }
            buzz()
        } catch (e: Exception) {}
    }

    private fun pasteClipboard() {
        try {
            val cm = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
            val clip = cm.primaryClip
            if (clip == null || clip.itemCount == 0) {
                android.widget.Toast.makeText(this, "Clipboard is empty", android.widget.Toast.LENGTH_SHORT).show()
                return
            }
            val text = clip.getItemAt(0).coerceToText(this)?.toString().orEmpty()
            if (text.isEmpty()) {
                android.widget.Toast.makeText(this, "Nothing to paste", android.widget.Toast.LENGTH_SHORT).show()
                return
            }
            currentInputConnection?.commitText(text, 1)
            buzz()
            android.widget.Toast.makeText(this, "Pasted", android.widget.Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            android.widget.Toast.makeText(this, "Paste failed", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    private fun copySelection() {
        try {
            var text = currentInputConnection?.getSelectedText(0)?.toString()
            if (text.isNullOrEmpty()) {
                val before = currentInputConnection?.getTextBeforeCursor(400, 0)?.toString().orEmpty()
                text = before.trim().split(Regex("\\s+")).lastOrNull { it.isNotEmpty() }
            }
            if (text.isNullOrEmpty()) {
                android.widget.Toast.makeText(this, "Nothing to copy", android.widget.Toast.LENGTH_SHORT).show()
                return
            }
            val cm = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
            cm.setPrimaryClip(android.content.ClipData.newPlainText("Kuntry Keyzboard", text))
            rememberClip(text)
            buzz()
            val label = if (text.length > 24) text.take(24) + "…" else text
            android.widget.Toast.makeText(this, "Copied: $label", android.widget.Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            android.widget.Toast.makeText(this, "Copy failed", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    private fun setupSuggestionRow(root: View) {
        try {
            val container = root.findViewById<LinearLayout>(R.id.kbRoot)
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.visibility = View.GONE
            row.setBackgroundColor(ThemeConfig.bgHex.toColorInt())
            container.addView(row, 1)
            suggestRow = row
        } catch (e: Exception) {}
    }

    private fun clearSuggestions() {
        try {
            lastWordLen = 0
            suggestRow?.visibility = View.GONE
            suggestRow?.removeAllViews()
        } catch (e: Exception) {}
    }

    private fun showSuggestions(words: List<String>, seen: String) {
        try {
            val row = suggestRow ?: return
            row.removeAllViews()
            if (words.isEmpty()) { row.visibility = View.GONE; return }
            val scroll = HorizontalScrollView(this)
            scroll.isHorizontalScrollBarEnabled = false
            val inner = LinearLayout(this)
            inner.orientation = LinearLayout.HORIZONTAL
            for (w in words.take(6)) {
                val b = Button(this)
                b.text = w
                b.textSize = 14f
                b.isAllCaps = false
                b.maxLines = 1
                b.setTextColor(keyTextColor())
                b.background = keyDrawable()
                b.setPadding(dp(14), 0, dp(14), 0)
                val lp = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    dp(42)
                )
                lp.setMargins(2, 2, 2, 2)
                b.layoutParams = lp
                b.setOnClickListener { replaceWith(w) }
                inner.addView(b)
            }
            scroll.addView(inner)
            row.addView(scroll, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(46)
            ))
            row.visibility = View.VISIBLE
        } catch (e: Exception) {}
    }

    private val dictionarySet by lazy { dictionary.map { it.lowercase() }.toSet() }

    private fun editDistance(a: String, b: String): Int {
        val dp = Array(a.length + 1) { IntArray(b.length + 1) }
        for (i in 0..a.length) dp[i][0] = i
        for (j in 0..b.length) dp[0][j] = j
        for (i in 1..a.length) {
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                dp[i][j] = minOf(dp[i - 1][j] + 1, dp[i][j - 1] + 1, dp[i - 1][j - 1] + cost)
            }
        }
        return dp[a.length][b.length]
    }

    // Conservative correction for tapped words: only fires on an unknown lowercase word
    // with a very close dictionary match. Capitalized words (names) are never touched.
    private fun autocorrectPreviousWord() {
        try {
            val ic = currentInputConnection ?: return
            val before = ic.getTextBeforeCursor(60, 0)?.toString() ?: return
            val word = Regex("[A-Za-z']+$").find(before)?.value ?: return
            if (word.length < 3 || word.contains("'")) return
            if (word.first().isUpperCase()) return
            val lower = word.lowercase()
            if (dictionarySet.contains(lower) || learnedWords.contains(word)) return
            val maxDist = if (lower.length <= 5) 1 else 2
            var best: String? = null
            var bestDist = Int.MAX_VALUE
            for (w in dictionary) {
                val cand = w.lowercase()
                if (cand.firstOrNull() != lower[0]) continue
                if (kotlin.math.abs(cand.length - lower.length) > maxDist) continue
                val d = editDistance(lower, cand)
                if (d in 1..maxDist && d < bestDist) {
                    best = w
                    bestDist = d
                    if (d == 1) break
                }
            }
            if (best != null) {
                ic.deleteSurroundingText(word.length, 0)
                ic.commitText(applyWordShift(best), 1)
            }
        } catch (e: Exception) {}
    }

    private fun suggestionChip(text: String, fontSize: Float = 14f): Button {
        val b = Button(this)
        b.text = text
        b.textSize = fontSize
        b.isAllCaps = false
        b.maxLines = 1
        b.setTextColor(keyTextColor())
        b.background = keyDrawable()
        b.setPadding(dp(14), 0, dp(14), 0)
        val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(42))
        lp.setMargins(2, 2, 2, 2)
        b.layoutParams = lp
        return b
    }

    // After a word is committed the strip shows, in order: swipe alternatives for that
    // word, predictions for the next word, and picture/emoji suggestions for keywords.
    private fun showMixedSuggestions(alternatives: List<String>, committedLower: String) {
        try {
            val row = suggestRow ?: return
            row.removeAllViews()
            val scroll = HorizontalScrollView(this)
            scroll.isHorizontalScrollBarEnabled = false
            val inner = LinearLayout(this)
            inner.orientation = LinearLayout.HORIZONTAL
            var added = false
            for (alt in alternatives) {
                if (alt.equals(committedLower, ignoreCase = true)) continue
                val chip = suggestionChip(alt)
                chip.setOnClickListener { replaceWith(alt) }
                inner.addView(chip)
                added = true
            }
            if (AiEngine.hasPictures(committedLower)) {
                for (pic in AiEngine.offlineGenerate(committedLower).take(4)) {
                    val chip = suggestionChip(pic, 18f)
                    chip.setOnClickListener { insertEmojiSuggestion(pic) }
                    inner.addView(chip)
                    added = true
                }
            }
            for (next in predictNext(committedLower).take(3)) {
                val chip = suggestionChip(next)
                chip.setOnClickListener { insertPredictedWord(next) }
                inner.addView(chip)
                added = true
            }
            if (!added) { row.visibility = View.GONE; return }
            scroll.addView(inner)
            row.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(46)))
            row.visibility = View.VISIBLE
        } catch (e: Exception) {}
    }

    private fun insertPredictedWord(word: String) {
        try {
            val out = applyWordShift(word)
            currentInputConnection?.commitText(out + " ", 1)
            if (uppercase && !shiftLocked) {
                uppercase = false
                buildQwerty()
                updateShift()
            }
            lastWordLen = out.length + 1
            buzz()
            showMixedSuggestions(emptyList(), word.lowercase())
        } catch (e: Exception) {}
    }

    private fun insertEmojiSuggestion(emoji: String) {
        try {
            buzz()
            currentInputConnection?.commitText(ThemeConfig.applySkinTone(emoji) + " ", 1)
            lastWordLen = emoji.length + 1
            rememberEmoji(emoji)
            clearSuggestions()
        } catch (e: Exception) {}
    }

    private fun showPicSuggestions(wordLower: String) {
        try {
            if (!AiEngine.hasPictures(wordLower)) return
            val row = suggestRow ?: return
            row.removeAllViews()
            val scroll = HorizontalScrollView(this)
            scroll.isHorizontalScrollBarEnabled = false
            val inner = LinearLayout(this)
            inner.orientation = LinearLayout.HORIZONTAL
            for (pic in AiEngine.offlineGenerate(wordLower).take(4)) {
                val chip = suggestionChip(pic, 18f)
                chip.setOnClickListener { insertEmojiSuggestion(pic) }
                inner.addView(chip)
            }
            scroll.addView(inner)
            row.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(46)))
            row.visibility = View.VISIBLE
        } catch (e: Exception) {}
    }

    private fun replaceWith(word: String) {
        try {
            if (lastWordLen > 0) currentInputConnection?.deleteSurroundingText(lastWordLen, 0)
            val out = applyWordShift(word)
            currentInputConnection?.commitText(out + " ", 1)
            if (uppercase && !shiftLocked) {
                uppercase = false
                buildQwerty()
                updateShift()
            }
            lastWordLen = out.length + 1
            learnedWords.add(word)
            try {
                getSharedPreferences("aimoji", MODE_PRIVATE).edit()
                    .putStringSet("swipe_learned", learnedWords).apply()
            } catch (e: Exception) {}
            clearSuggestions()
        } catch (e: Exception) {}
    }

    private fun setupDelete(root: View) {
        try {
            root.findViewById<Button>(R.id.btnDelete).setOnTouchListener { _, ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        stopDelete()
                        deleteHeld = false
                        deleteDelay = 95L
                        val r = object : Runnable {
                            override fun run() {
                                deleteHeld = true
                                deleteOne()
                                if (deleteDelay > 30L) deleteDelay -= 6L
                                handler.postDelayed(this, deleteDelay)
                            }
                        }
                        deleteRunnable = r
                        handler.postDelayed(r, 400L)
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        stopDelete()
                        if (!deleteHeld) deleteOne()
                        true
                    }
                    else -> true
                }
            }
        } catch (e: Exception) {}
    }

    private fun stopDelete() {
        deleteRunnable?.let { handler.removeCallbacks(it) }
        deleteRunnable = null
        deleteHeld = false
    }

    private fun deleteOne() {
        try {
            clearSuggestions()
            currentInputConnection?.deleteSurroundingText(1, 0)
        } catch (e: Exception) {}
    }

    private fun blend(c: Int, other: Int, f: Float): Int {
        return Color.rgb(
            (Color.red(c) + (Color.red(other) - Color.red(c)) * f).toInt(),
            (Color.green(c) + (Color.green(other) - Color.green(c)) * f).toInt(),
            (Color.blue(c) + (Color.blue(other) - Color.blue(c)) * f).toInt()
        )
    }

    private fun keyTextColor(): Int {
        val c = ThemeConfig.accentHex.toColorInt()
        val lum = 0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)
        return if (lum > 150) Color.BLACK else Color.WHITE
    }

    private fun keyDrawable(): android.graphics.drawable.Drawable {
        val accent = ThemeConfig.accentHex.toColorInt()
        val r = dp(ThemeConfig.keyRadiusDp).toFloat()
        val top = blend(accent, Color.WHITE, 0.42f)
        val bottom = blend(accent, Color.BLACK, 0.20f)
        val normal = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(top, accent, bottom)).apply {
            cornerRadius = r
            setStroke(dp(1), blend(accent, Color.WHITE, 0.55f))
        }
        val pressed = GradientDrawable().apply {
            cornerRadius = r
            setColor(blend(accent, Color.BLACK, 0.22f))
            setStroke(dp(1), blend(accent, Color.WHITE, 0.35f))
        }
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), pressed)
            addState(intArrayOf(), normal)
        }
    }



    private fun enterDrawable(): android.graphics.drawable.Drawable {
        return if (ThemeConfig.accentHex.equals("#C41E3A", ignoreCase = true)) {
            blackKeyDrawable()
        } else {
            redKeyDrawable()
        }
    }

    private fun blackKeyDrawable(): android.graphics.drawable.Drawable {
        val r = dp(ThemeConfig.keyRadiusDp).toFloat()
        val normal = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(
            Color.parseColor("#3A3A3A"), Color.parseColor("#151515"), Color.parseColor("#050505")
        )).apply {
            cornerRadius = r
            setStroke(dp(1), Color.parseColor("#6A6A6A"))
        }
        val pressed = GradientDrawable().apply {
            cornerRadius = r
            setColor(Color.parseColor("#000000"))
            setStroke(dp(1), Color.parseColor("#888888"))
        }
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), pressed)
            addState(intArrayOf(), normal)
        }
    }

    private fun redKeyDrawable(): android.graphics.drawable.Drawable {
        val r = dp(ThemeConfig.keyRadiusDp).toFloat()
        val top = Color.parseColor("#E63950")
        val bottom = Color.parseColor("#B0162E")
        val normal = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(top, Color.parseColor("#C41E3A"), bottom)).apply {
            cornerRadius = r
            setStroke(dp(1), Color.parseColor("#FF8A9A"))
        }
        val pressed = GradientDrawable().apply {
            cornerRadius = r
            setColor(Color.parseColor("#8E1024"))
        }
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), pressed)
            addState(intArrayOf(), normal)
        }
    }

    private fun styleBottom(v: View) {
        val ids = listOf(R.id.btnEmoji, R.id.btnShift, R.id.btnSpace, R.id.btnSearch, R.id.btnClip, R.id.btnGear, R.id.btnDelete, R.id.btnReturn)
        for (id in ids) {
            try {
                val b = v.findViewById<Button>(id)
                // A wrapped second line made the Enter key taller than the rest of the row.
                b.isAllCaps = false
                b.maxLines = 1
                b.isSingleLine = true
                b.setPadding(dp(2), 0, dp(2), 0)
                val lp = b.layoutParams as LinearLayout.LayoutParams
                lp.height = dp(50)
                if (id == R.id.btnReturn) {
                    b.background = InsetDrawable(enterDrawable(), dp(1), 0, dp(1), 0)
                    b.setTextColor(Color.WHITE)
                    b.text = enterLabel()
                    b.textSize = 12f
                    lp.weight = 1.6f
                } else {
                    b.background = InsetDrawable(keyDrawable(), dp(1), 0, dp(1), 0)
                    b.setTextColor(keyTextColor())
                    b.textSize = 15f
                }
                b.layoutParams = lp
            } catch (e: Exception) {}
        }
    }

    override fun onStartInputView(info: android.view.inputmethod.EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        try {
            stopDelete()
            dismissPreview()
            captureEditorInfo(info)
            ThemeConfig.load(this)
            rootView?.findViewById<View>(R.id.kbRoot)?.setBackgroundColor(ThemeConfig.bgHex.toColorInt())
            buildQwerty()
            buildEmojis()
            rootView?.let { styleBottom(it) }
            autoCapNext()
        } catch (e: Exception) {}
    }

    override fun onUpdateSelection(
        oldSelStart: Int, oldSelEnd: Int, newSelStart: Int, newSelEnd: Int,
        candidatesStart: Int, candidatesEnd: Int
    ) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        try {
            if (shiftLocked || uppercase) return
            val before = currentInputConnection?.getTextBeforeCursor(2, 0)?.toString() ?: return
            val sentenceStart = before.isEmpty() || before.endsWith("\n") ||
                (before.length >= 2 && before[0] in ".!?" && before[1].isWhitespace())
            if (sentenceStart) autoCapNext()
        } catch (e: Exception) {}
    }

    override fun onFinishInput() {
        stopDelete()
        super.onFinishInput()
    }

    private fun recentEmojis(): List<String> {
        return try {
            val raw = getSharedPreferences("aimoji", MODE_PRIVATE).getString("recent_emojis", "") ?: ""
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
            getSharedPreferences("aimoji", MODE_PRIVATE)
                .edit().putString("recent_emojis", cur.take(10).joinToString("|")).apply()
        } catch (ex: Exception) {}
    }

    private fun sendEmoji(e: String) {
        try {
            buzz()
            currentInputConnection?.commitText(ThemeConfig.applySkinTone(e), 1)
            rememberEmoji(e)
        } catch (ex: Exception) {}
    }

    private fun buildEmojis() {
        try {
            val list = ThemeConfig.pinnedTop10.map { ThemeConfig.applySkinTone(it) }
            emojiRow.adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, list)
            emojiRow.setOnItemClickListener { _, _, pos, _ -> sendEmoji(list[pos]) }
        } catch (e: Exception) {}
    }

    private fun toggleMode() {
        try {
            emojiMode = !emojiMode
            if (emojiMode) {
                clipMode = false
                clipScroll?.visibility = View.GONE
                keysContainer.visibility = View.GONE
                emojiRow.visibility = View.VISIBLE
            } else {
                keysContainer.visibility = View.VISIBLE
                emojiRow.visibility = View.GONE
            }
        } catch (e: Exception) {}
    }

    private fun tick() {
        try {
            if (ThemeConfig.vibrateMs <= 0) return
            val vib = getSystemService(VIBRATOR_SERVICE) as Vibrator
            if (Build.VERSION.SDK_INT >= 26) {
                vib.vibrate(VibrationEffect.createOneShot(14L, 95))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(14L)
            }
        } catch (e: Exception) {}
    }

    private inner class KeyFeedbackDrawable(ctx: Context, private val host: View) : Drawable() {
        private val pts = ArrayList<FloatArray>()
        private var ch: Char? = null
        private var fx = 0f
        private var fy = 0f
        private var kw = 0f
        private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dp(5).toFloat()
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        private val bubble = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = dp(28).toFloat()
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        private val rect = RectF()
        private val path = Path()

        fun show(points: List<FloatArray>, c: Char?, x: Float, y: Float, keyWidth: Int) {
            pts.clear()
            pts.addAll(points)
            ch = c
            fx = x
            fy = y
            kw = keyWidth.toFloat()
            // ViewOverlay drawables have empty bounds unless set, which broke both the
            // horizontal clamp and invalidation, leaving a stale letter floating on screen.
            if (host.width > 0 && host.height > 0) setBounds(0, 0, host.width, host.height)
            invalidateSelf()
        }

        fun clear() {
            pts.clear()
            ch = null
            if (host.width > 0 && host.height > 0) setBounds(0, 0, host.width, host.height)
            invalidateSelf()
            host.invalidate()
        }

        override fun draw(canvas: Canvas) {
            if (pts.size < 2 && ch == null) return
            val loc = IntArray(2)
            host.getLocationOnScreen(loc)
            val accent = ThemeConfig.accentHex.toColorInt()
            stroke.color = Color.argb(190, Color.red(accent), Color.green(accent), Color.blue(accent))
            path.reset()
            var first = true
            for (p in pts) {
                val x = p[0] - loc[0]
                val y = p[1] - loc[1]
                if (first) { path.moveTo(x, y); first = false } else path.lineTo(x, y)
            }
            canvas.drawPath(path, stroke)
            val c = ch ?: return
            val w = kw.coerceAtLeast(dp(36).toFloat())
            val h = dp(54).toFloat()
            val left = (fx - loc[0] - w / 2f).coerceIn(0f, (host.width - w).coerceAtLeast(0f))
            val top = (fy - loc[1] - h - dp(10)).coerceAtLeast(0f)
            rect.set(left, top, left + w, top + h)
            bubble.color = accent
            canvas.drawRoundRect(rect, dp(12).toFloat(), dp(12).toFloat(), bubble)
            val lum = 0.299 * Color.red(accent) + 0.587 * Color.green(accent) + 0.114 * Color.blue(accent)
            text.color = if (lum > 150) Color.BLACK else Color.WHITE
            val label = if (uppercase || shiftLocked) c.uppercase() else c.toString()
            val baseline = rect.centerY() - (text.descent() + text.ascent()) / 2f
            canvas.drawText(label, rect.centerX(), baseline, text)
        }

        override fun setAlpha(alpha: Int) {}
        override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) {}
        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = android.graphics.PixelFormat.TRANSLUCENT
    }
}
package com.aimoji.keyboard

import android.content.Intent
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.StateListDrawable
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.GridView
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import androidx.core.graphics.toColorInt

class AimojiIME : InputMethodService() {

    private var uppercase = false
    private var shiftLocked = false
    private var symbolsMode = false
    private var lastSpaceTime = 0L
    private var lastWasSpace = false
    private var editorAction: Int = 0
    private var multiLineField: Boolean = false
    private var noEnterAction: Boolean = false
    private val learnedWords = mutableSetOf<String>()
    private lateinit var keysContainer: LinearLayout
    private lateinit var emojiRow: GridView
    private var emojiMode = false
    private var rootView: View? = null
    private var feedbackView: KeyFeedbackDrawable? = null
    private var feedbackClearRun: Runnable? = null
    private var suggestRow: LinearLayout? = null
    private var lastWordLen = 0
    private var preview: PopupWindow? = null
    private var previewChar: Char? = null

    private val letterKeys = mutableListOf<Triple<Button, Char, IntArray>>()
    private var glidePath = ""
    private var glideStart = 0L
    private val glidePoints = mutableListOf<FloatArray>()
    private var glideEndChar: Char? = null
    private var glideLastX = 0f
    private var glideLastY = 0f

    private val handler = Handler(Looper.getMainLooper())
    private var deleteRunnable: Runnable? = null
    private var deleteHeld = false
    private var deleteDelay = 95L

    private val dictionary by lazy { (Words.list + wordBank).distinct() }

    private val wordBank = listOf(
        "blessed", "kuntry", "country", "family", "love", "howdy", "truck", "music",
        "party", "fixin", "yall", "amen", "jesus", "friday", "night", "hello", "thanks",
        "please", "good", "morning", "tonight", "friend", "forever", "carolina", "texas",
        "hi", "me", "go", "my", "we", "he", "be", "do", "so", "to", "up", "us", "it", "is",
        "in", "on", "at", "as", "an", "or", "of", "if", "no", "by", "oh", "ok",
        "let's", "don't", "can't", "won't", "isn't", "i'm", "you're", "we're",
        "they're", "i'll", "we'll", "that's", "it's", "you'll", "he's", "she's"
    )

    override fun onCreateInputView(): View {
        val v = layoutInflater.inflate(R.layout.keyboard_view, null)
        rootView = v
        applyEdgeToEdgeInsets(v)
        keysContainer = v.findViewById(R.id.keysContainer)
        emojiRow = v.findViewById(R.id.emojiGrid)
        ThemeConfig.load(this)
        try {
            learnedWords.addAll(getSharedPreferences("aimoji", MODE_PRIVATE).getStringSet("swipe_learned", emptySet()) ?: emptySet())
        } catch (e: Exception) {}

        try {
            v.findViewById<View>(R.id.kbRoot).setBackgroundColor(ThemeConfig.bgHex.toColorInt())
        } catch (e: Exception) {}

        setupSuggestionRow(v)
        buildQwerty()
        buildEmojis()
        wire(v, R.id.btnEmoji) { toggleMode() }
        wire(v, R.id.btnSpace) { onSpace() }
        wire(v, R.id.btnReturn) { handleEnter() }
        wire(v, R.id.btnSearch) { onSearchKey() }
        wire(v, R.id.btnShift) { onShift() }
        wire(v, R.id.btnGear) { openSettings() }
        setupDelete(v)
        styleBottom(v)
        updateShift()
        val fb = KeyFeedbackDrawable(this, v)
        try { v.overlay.add(fb) } catch (e: Exception) {}
        feedbackView = fb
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
            clearSuggestions()
            buzz()
            // Punctuation hugs the previous word: "word ," becomes "word,".
            val isPunct = s.length == 1 && !s[0].isLetterOrDigit() && s != " "
            if (isPunct) {
                val ic = currentInputConnection
                val lastChar = ic?.getTextBeforeCursor(1, 0)?.toString()?.lastOrNull()
                    ?: ic?.getTextBeforeCursor(8, 0)?.toString()?.lastOrNull()
                if (lastChar == ' ') ic?.deleteSurroundingText(1, 0)
            }
            val text = if (uppercase || shiftLocked) s.uppercase() else s
            currentInputConnection?.commitText(text, 1)
            if (s.length == 1 && s[0].isLetter()) {
                val typedWord = Regex("[A-Za-z]+$")
                    .find(currentInputConnection?.getTextBeforeCursor(30, 0)?.toString().orEmpty())
                    ?.value?.lowercase()
                if (typedWord != null) showPicSuggestions(typedWord)
            }
            lastWasSpace = false
            if (uppercase && !shiftLocked) {
                uppercase = false
                buildQwerty()
                updateShift()
            }
        } catch (e: Exception) {}
    }

    private fun onShift() {
        try {
            if (shiftLocked) {
                shiftLocked = false
                uppercase = false
            } else if (uppercase) {
                shiftLocked = true
                uppercase = true
            } else {
                uppercase = true
            }
            buildQwerty()
            updateShift()
            buzz()
        } catch (e: Exception) {}
    }


    private val nextWordMap = mapOf(
        "i" to listOf("am", "have", "love", "need", "want"),
        "you" to listOf("are", "can", "have", "know", "too"),
        "we" to listOf("are", "can", "will", "have", "need"),
        "they" to listOf("are", "have", "will", "can"),
        "how" to listOf("are", "is", "do", "about"),
        "what" to listOf("is", "are", "do", "about"),
        "thank" to listOf("you"),
        "let's" to listOf("go", "see", "do", "pray"),
        "good" to listOf("morning", "night", "job", "day"),
        "god" to listOf("bless", "is", "loves"),
        "love" to listOf("you", "it", "this"),
        "see" to listOf("you", "it"),
        "the" to listOf("best", "same", "lord", "world"),
        "my" to listOf("wife", "family", "heart", "friend"),
        "your" to listOf("own", "heart", "family"),
        "have" to listOf("a", "to", "been"),
        "going" to listOf("to", "home", "back"),
        "cant" to listOf("wait", "believe", "stop"),
        "can't" to listOf("wait", "believe", "stop")
    )
    private val commonNext = listOf("the", "and", "you", "to", "it", "is", "a", "that")

    private fun predictNext(prev: String): List<String> {
        val p = prev.lowercase().trim()
        val mapped = nextWordMap[p]
        return if (mapped != null) (mapped + commonNext).distinct().take(6)
        else commonNext
    }

    private fun showNextWordSuggestions() {
        try {
            val before = currentInputConnection?.getTextBeforeCursor(40, 0)?.toString() ?: return
            val prev = before.trim().split(Regex("\\s+")).lastOrNull()?.trim() ?: return
            if (prev.isEmpty()) return
            lastWordLen = 0
            showMixedSuggestions(emptyList(), prev.lowercase())
        } catch (e: Exception) {}
    }

    private fun onSpace() {
        try {
            clearSuggestions()
            buzz()
            val now = System.currentTimeMillis()
            if (lastWasSpace && now - lastSpaceTime < 650L) {
                currentInputConnection?.deleteSurroundingText(1, 0)
                currentInputConnection?.commitText(". ", 1)
                lastWasSpace = false
                autoCapNext()
            } else {
                autocorrectPreviousWord()
                currentInputConnection?.commitText(" ", 1)
                lastWasSpace = true
                lastSpaceTime = now
                showNextWordSuggestions()
            }
        } catch (e: Exception) {}
    }

    private fun autoCapNext() {
        try {
            if (shiftLocked) return
            if (!uppercase) {
                uppercase = true
                buildQwerty()
                updateShift()
            }
        } catch (e: Exception) {}
    }

    private fun updateShift() {
        try {
            val b = rootView?.findViewById<Button>(R.id.btnShift) ?: return
            b.text = if (shiftLocked) "\u21EA" else "\u21E7"
            b.setTextColor(if (shiftLocked) Color.parseColor("#0A0A0A") else keyTextColor())
            b.background = InsetDrawable(
                if (shiftLocked) shiftLockedDrawable() else keyDrawable(), dp(1), 0, dp(1), 0
            )
        } catch (e: Exception) {}
    }

    private fun shiftLockedDrawable(): android.graphics.drawable.Drawable {
        val r = dp(ThemeConfig.keyRadiusDp).toFloat()
        val normal = GradientDrawable().apply {
            cornerRadius = r
            setColor(Color.parseColor(ThemeConfig.accent2Hex))
            setStroke(dp(1), Color.WHITE)
        }
        return normal
    }

    private fun newline() {
        try {
            clearSuggestions()
            currentInputConnection?.commitText("\n", 1)
            lastWasSpace = false
            autoCapNext()
        } catch (e: Exception) {}
    }

    private fun captureEditorInfo(info: android.view.inputmethod.EditorInfo?) {
        try {
            if (info == null) return
            val action = info.imeOptions and android.view.inputmethod.EditorInfo.IME_MASK_ACTION
            multiLineField = (info.inputType and android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0
            noEnterAction =
                (info.imeOptions and android.view.inputmethod.EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
            editorAction = if (action == android.view.inputmethod.EditorInfo.IME_ACTION_NONE) 0 else action
        } catch (e: Exception) {}
    }

    private fun enterLabel(): String = when {
        multiLineField -> "Enter"
        editorAction == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH -> "Search"
        editorAction == android.view.inputmethod.EditorInfo.IME_ACTION_SEND -> "Send"
        editorAction == android.view.inputmethod.EditorInfo.IME_ACTION_GO -> "Go"
        editorAction == android.view.inputmethod.EditorInfo.IME_ACTION_NEXT -> "Next"
        editorAction == android.view.inputmethod.EditorInfo.IME_ACTION_DONE -> "Done"
        else -> "Enter"
    }

    // Read the field's action live at press time. A cached copy can be stale and made the
    // Enter key silently do nothing in some apps.
    private fun liveEditorInfo(): android.view.inputmethod.EditorInfo? = currentInputEditorInfo

    private fun liveAction(): Int {
        return try {
            val info = liveEditorInfo() ?: return 0
            val action = info.imeOptions and android.view.inputmethod.EditorInfo.IME_MASK_ACTION
            if (action == android.view.inputmethod.EditorInfo.IME_ACTION_NONE) 0 else action
        } catch (e: Exception) {
            0
        }
    }

    private fun liveMultiLine(): Boolean {
        return try {
            val info = liveEditorInfo() ?: return false
            (info.inputType and android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0
        } catch (e: Exception) {
            false
        }
    }

    // Enter should submit when the field asks for an action. A raw newline is turned into a
    // space by single-line search and chat fields, which is why it appeared to do nothing.
    private fun handleEnter() {
        try {
            clearSuggestions()
            buzz()
            val ic = currentInputConnection ?: return
            val action = liveAction()
            val info = liveEditorInfo()
            val noAction = info != null &&
                (info.imeOptions and android.view.inputmethod.EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
            when {
                action != 0 -> ic.performEditorAction(action)
                liveMultiLine() && !noAction -> ic.commitText("\n", 1)
                else -> {
                    if (!sendEnterKeyEvent(ic)) ic.performEditorAction(android.view.inputmethod.EditorInfo.IME_ACTION_DONE)
                }
            }
            lastWasSpace = false
            autoCapNext()
        } catch (e: Exception) {}
    }

    private fun sendEnterKeyEvent(ic: android.view.inputmethod.InputConnection): Boolean {
        return try {
            val now = android.os.SystemClock.uptimeMillis()
            ic.sendKeyEvent(android.view.KeyEvent(now, now, android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_ENTER, 0))
            ic.sendKeyEvent(android.view.KeyEvent(now, now, android.view.KeyEvent.ACTION_UP, android.view.KeyEvent.KEYCODE_ENTER, 0))
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun textToSearch(): String {
        return try {
            val selected = currentInputConnection?.getSelectedText(0)?.toString()
            if (!selected.isNullOrBlank()) return selected.trim()
            val before = currentInputConnection?.getTextBeforeCursor(120, 0)?.toString().orEmpty()
            val words = before.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            // A short phrase reads better as a query than its final word alone.
            if (words.size in 1..6) words.joinToString(" ") else words.lastOrNull().orEmpty()
        } catch (e: Exception) {
            ""
        }
    }

    private fun openWebSearch(query: String) {
        try {
            val url = if (query.isBlank()) "https://www.google.com"
            else "https://www.google.com/search?q=" + android.net.Uri.encode(query)
            val i = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url))
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(i)
        } catch (e: Exception) {}
    }

    // The search key must always do something visible. If the app declares a search/send/go
    // action we fire it; otherwise we search the current word on the web.
    private fun onSearchKey() {
        try {
            clearSuggestions()
            buzz()
            val ic = currentInputConnection
            val action = liveAction()
            // Only a real search action belongs here. Send/Next/Done must never fire from the
            // search key, or it just sends the message the user was still writing.
            if (action == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH && ic != null) {
                ic.performEditorAction(action)
            } else {
                openWebSearch(textToSearch())
            }
            lastWasSpace = false
        } catch (e: Exception) {}
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun navBarHeightPx(): Int {
        return try {
            val id = resources.getIdentifier("navigation_bar_height", "dimen", "android")
            if (id > 0) resources.getDimensionPixelSize(id) else dp(48)
        } catch (e: Exception) {
            dp(48)
        }
    }

    // Android 16 draws apps edge to edge, so the keyboard would slide under the navigation
    // bar and clip the bottom row. Pad the root by the real system bar insets instead.
    private fun applyEdgeToEdgeInsets(v: View) {
        try {
            val root = v.findViewById<View>(R.id.kbRoot) ?: return
            androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
                try {
                    val bars = insets.getInsets(
                        androidx.core.view.WindowInsetsCompat.Type.systemBars() or
                            androidx.core.view.WindowInsetsCompat.Type.displayCutout()
                    )
                    val bottom = if (bars.bottom > 0) bars.bottom else navBarHeightPx()
                    view.setPadding(dp(6), dp(6), dp(6), dp(6) + bottom)
                } catch (e: Exception) {}
                insets
            }
            androidx.core.view.ViewCompat.requestApplyInsets(root)
        } catch (e: Exception) {}
    }

    private fun keyButton(label: String): Button {
        val b = Button(this)
        b.text = label
        b.textSize = 18f
        b.setTextColor(keyTextColor())
        try { b.background = InsetDrawable(keyDrawable(), dp(1), 0, dp(1), 0) } catch (e: Exception) {}
        val lp = LinearLayout.LayoutParams(dp(46), dp(ThemeConfig.keyHeightDp))
        lp.setMargins(0, 2, 0, 2)
        b.layoutParams = lp
        return b
    }

    private fun buildQwerty() {
        try {
            keysContainer.removeAllViews()
            letterKeys.clear()
            keysContainer.addView(punctuationRow())
            if (ThemeConfig.showNumberRow) keysContainer.addView(numberStrip())
            if (symbolsMode) {
                addSymbolRow(listOf("(", ")", "[", "]", "{", "}", "<", ">", "|"))
                addSymbolRow(listOf("\$", "¢", "€", "£", "¥", "%", "‰", "°", "^"))
                addSymbolRow(listOf("+", "=", "@", "#", "&", "*", "/", "\\", "~"))
                addSymbolRow(listOf("`", "_", "©", "®", "™", "✓", "•", "√", "π"))
            } else {
                addLetterRow("qwertyuiop", 0f)
                addLetterRow("asdfghjkl", 0.5f)
                addLetterRow("zxcvbnm", 1.5f)
            }
        } catch (e: Exception) {}
    }

    private fun punctuationRow(): View {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        for (symbol in listOf(",", ".", "?", "!", "'", "\"", "-", ":", ";")) {
            val b = keyButton(symbol)
            b.textSize = 16f
            b.layoutParams = LinearLayout.LayoutParams(0, dp(40), 1f).apply {
                setMargins(dp(1), dp(2), dp(1), dp(2))
            }
            b.setOnClickListener { type(symbol) }
            row.addView(b)
        }
        val toggle = keyButton(if (symbolsMode) "ABC" else "?123")
        toggle.textSize = 11f
        toggle.layoutParams = LinearLayout.LayoutParams(0, dp(40), 1f).apply {
            setMargins(dp(1), dp(2), dp(1), dp(2))
        }
        toggle.setOnClickListener {
            symbolsMode = !symbolsMode
            buildQwerty()
        }
        row.addView(toggle)
        return row
    }

    private fun addSymbolRow(symbols: List<String>) {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        for (symbol in symbols) {
            val b = keyButton(symbol)
            b.textSize = 18f
            b.layoutParams = LinearLayout.LayoutParams(0, dp(40), 1f).apply {
                setMargins(dp(1), dp(2), dp(1), dp(2))
            }
            b.setOnClickListener { type(symbol) }
            row.addView(b)
        }
        keysContainer.addView(row)
    }

    private fun stripKey(label: String, textSize: Float = 16f): Button {
        val b = keyButton(label)
        b.textSize = textSize
        b.layoutParams = LinearLayout.LayoutParams(dp(42), dp(40)).apply {
            setMargins(dp(1), dp(2), dp(1), dp(2))
        }
        return b
    }

    private fun numberStrip(): View {
        val scroll = HorizontalScrollView(this)
        scroll.isHorizontalScrollBarEnabled = false
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        for (ch in "1234567890") {
            val b = stripKey(ch.toString())
            b.setOnClickListener { type(ch.toString()) }
            row.addView(b)
        }
        val paste = stripKey("\uD83D\uDCCB", 20f)
        paste.setOnClickListener { pasteClipboard() }
        row.addView(paste)
        val copy = stripKey("\uD83D\uDCC4", 20f)
        copy.setOnClickListener { copySelection() }
        row.addView(copy)
        for (e in recentEmojis()) {
            val b = stripKey(e, 22f)
            b.setOnClickListener { sendEmoji(e) }
            row.addView(b)
        }
        scroll.addView(row)
        return scroll
    }

    private fun addLetterRow(letters: String, offset: Float) {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        if (offset > 0f) {
            val spacer = View(this)
            spacer.layoutParams = LinearLayout.LayoutParams(0, dp(ThemeConfig.keyHeightDp), offset)
            row.addView(spacer)
        }
        for (c in letters) {
            val label = if (uppercase || shiftLocked) c.uppercase() else c.toString()
            val b = keyButton(label)
            val lp = LinearLayout.LayoutParams(0, dp(ThemeConfig.keyHeightDp), 1f)
            lp.setMargins(0, 2, 0, 2)
            b.layoutParams = lp
            val loc = intArrayOf(0, 0)
            letterKeys.add(Triple(b, c, loc))
            b.setOnTouchListener { view, ev -> handleGlide(view, c, ev) }
            row.addView(b)
        }
        if (offset > 0f) {
            val spacer = View(this)
            spacer.layoutParams = LinearLayout.LayoutParams(0, dp(ThemeConfig.keyHeightDp), offset)
            row.addView(spacer)
        }
        keysContainer.addView(row)
    }

    private fun pathTravelDistance(): Float {
        var total = 0f
        for (i in 1 until glidePoints.size) {
            val dx = glidePoints[i][0] - glidePoints[i - 1][0]
            val dy = glidePoints[i][1] - glidePoints[i - 1][1]
            total += kotlin.math.sqrt(dx * dx + dy * dy)
        }
        return total
    }

    private fun handleGlide(view: View, c: Char, ev: MotionEvent): Boolean {
        return try {
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    glidePath = c.toString()
                    glideEndChar = null
                    glideLastX = ev.rawX
                    glideLastY = ev.rawY
                    glidePoints.clear()
                    glidePoints.add(floatArrayOf(ev.rawX, ev.rawY))
                    glideStart = System.currentTimeMillis()
                    feedbackView?.show(glidePoints, c, ev.rawX, ev.rawY, dp(42))
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    captureSegment(glideLastX, glideLastY, ev.rawX, ev.rawY)
                    glideLastX = ev.rawX
                    glideLastY = ev.rawY
                    feedbackView?.show(glidePoints, glidePath.lastOrNull(), ev.rawX, ev.rawY, dp(42))
                    true
                }
                MotionEvent.ACTION_UP -> {
                    captureSegment(glideLastX, glideLastY, ev.rawX, ev.rawY)
                    glideLastX = ev.rawX
                    glideLastY = ev.rawY
                    glideEndChar = nearestKeyAny(ev.rawX, ev.rawY)
                    val travelled = pathTravelDistance()
                    val durationMs = System.currentTimeMillis() - glideStart
                    val crossedKeys = glidePath.length > 1 ||
                        (glideEndChar != null && glideEndChar != c)
                    if (travelled > dp(24) && crossedKeys) {
                        commitGlide(glidePath, travelled, durationMs)
                    } else {
                        if (travelled > dp(10)) saveTrace(glidePath, emptyList(), travelled, durationMs, false)
                        type(c.toString())
                    }
                    feedbackClearRun?.let { handler.removeCallbacks(it) }
                    val clearRun = Runnable { feedbackView?.clear() }
                    feedbackClearRun = clearRun
                    handler.postDelayed(clearRun, 120L)
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    feedbackClearRun?.let { handler.removeCallbacks(it) }
                    feedbackView?.clear()
                    true
                }
                else -> false
            }
        } catch (e: Exception) {
            false
        }
    }



    private fun showPreview(ch: Char) {
        try {
            if (previewChar == ch) return
            previewChar = ch
            var anchor: Button? = null
            for (item in letterKeys) if (item.second == ch) { anchor = item.first; break }
            if (anchor == null) return
            val loc = IntArray(2)
            anchor.getLocationOnScreen(loc)
            val tv = TextView(this)
            tv.text = ch.uppercase()
            tv.textSize = 26f
            tv.gravity = Gravity.CENTER
            tv.setTextColor(keyTextColor())
            tv.background = keyDrawable()
            val w = anchor.width
            val h = dp(56)
            if (preview == null) {
                preview = PopupWindow(tv, w, h, false).apply {
                    isOutsideTouchable = false
                    isFocusable = false
                }
            } else {
                preview!!.width = w
                preview!!.height = h
                preview!!.contentView = tv
            }
            preview!!.showAtLocation(anchor, Gravity.NO_GRAVITY, loc[0], loc[1] - h - dp(4))
        } catch (e: Exception) {}
    }

    private fun dismissPreview() {
        try {
            preview?.dismiss()
            preview = null
            previewChar = null
        } catch (e: Exception) {}
    }

    private fun captureSegment(x1: Float, y1: Float, x2: Float, y2: Float) {
        try {
            val dx = x2 - x1
            val dy = y2 - y1
            val dist = kotlin.math.sqrt(dx * dx + dy * dy)
            val steps = kotlin.math.max(1, (dist / dp(5)).toInt())
            for (i in 1..steps) {
                val f = i.toFloat() / steps
                val x = x1 + dx * f
                val y = y1 + dy * f
                glidePoints.add(floatArrayOf(x, y))
                val ch = nearestLetter(x, y)
                if (ch != null && glidePath.lastOrNull() != ch) {
                    glidePath += ch
                    tick()
                }
            }
        } catch (e: Exception) {}
    }

    private fun nearestKeyAny(x: Float, y: Float): Char? {
        var best: Char? = null
        var bestDist = Float.MAX_VALUE
        for (item in letterKeys) {
            try {
                val b = item.first
                val loc = item.third
                b.getLocationOnScreen(loc)
                val dx = x - (loc[0] + b.width / 2f)
                val dy = y - (loc[1] + b.height / 2f)
                val dist = dx * dx + dy * dy
                if (dist < bestDist) { bestDist = dist; best = item.second }
            } catch (e: Exception) {}
        }
        return best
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
        return if (bestDist <= dp(30) * dp(30)) best else null
    }


    private var lastCenters: Map<Char, FloatArray> = emptyMap()
    private var lastKbWidth: Float = 0f

    private fun saveTrace(path: String, ranked: List<String>, travelPx: Float, durationMs: Long, wasSwipe: Boolean) {
        try {
            val sb = StringBuilder()
            sb.append("gesture=").append(if (wasSwipe) "swipe" else "tap-classified").append("\n")
            sb.append("travel_px=").append(travelPx.toInt()).append("\n")
            sb.append("duration_ms=").append(durationMs).append("\n")
            sb.append("letters=").append(path).append("\n")
            sb.append("end=").append(glideEndChar ?: '?').append("\n")
            sb.append("points=")
            var i = 0
            while (i < glidePoints.size) {
                val p = glidePoints[i]
                sb.append(p[0].toInt()).append(",").append(p[1].toInt()).append(";")
                i += 3
            }
            sb.append("\nranked=").append(ranked.take(8).joinToString("|"))
            // Record the geometry the decoder actually used, so a trace can be replayed exactly.
            sb.append("\nkbw=").append(lastKbWidth.toInt())
            sb.append("\nkeymap=")
            try {
                for (ch in ('a'..'z')) {
                    val c = lastCenters[ch] ?: continue
                    sb.append(ch).append(",").append(c[0].toInt()).append(",").append(c[1].toInt()).append(";")
                }
            } catch (e: Exception) {}
            getSharedPreferences("aimoji", MODE_PRIVATE).edit()
                .putString("last_swipe_trace", sb.toString()).apply()
        } catch (e: Exception) {}
    }

    private fun applyWordShift(word: String): String = when {
        shiftLocked -> word.uppercase()
        uppercase && word.isNotEmpty() -> word.replaceFirstChar { it.uppercase() }
        else -> word
    }

    private fun commitGlide(path: String, travelPx: Float, durationMs: Long) {
        try {
            val ranked = rankWords(path)
            val picked = ranked.firstOrNull() ?: guessWord(path)
            val word = applyWordShift(picked)
            buzz()
            currentInputConnection?.commitText(word + " ", 1)
            if (uppercase && !shiftLocked) {
                uppercase = false
                buildQwerty()
                updateShift()
            }
            lastWordLen = word.length + 1
            saveTrace(path, ranked, travelPx, durationMs, true)
            showMixedSuggestions(ranked.drop(1).take(2), picked.lowercase())
        } catch (e: Exception) {}
    }

    private fun lcs(a: String, b: String): Int {
        val dp = IntArray(b.length + 1)
        for (i in 1..a.length) {
            var prev = 0
            for (j in 1..b.length) {
                val tmp = dp[j]
                dp[j] = if (a[i - 1] == b[j - 1]) prev + 1 else maxOf(dp[j], dp[j - 1])
                prev = tmp
            }
        }
        return dp[b.length]
    }

    private fun samplePath(points: List<FloatArray>, n: Int): List<FloatArray> {
        if (points.isEmpty()) return emptyList()
        if (points.size == 1) return List(n) { points[0] }
        val out = ArrayList<FloatArray>(n)
        for (i in 0 until n) {
            val t = i.toFloat() / (n - 1) * (points.size - 1)
            val lo = t.toInt().coerceIn(0, points.size - 1)
            val hi = (lo + 1).coerceAtMost(points.size - 1)
            val f = t - lo
            out.add(floatArrayOf(
                points[lo][0] + (points[hi][0] - points[lo][0]) * f,
                points[lo][1] + (points[hi][1] - points[lo][1]) * f
            ))
        }
        return out
    }

    private fun keyCenters(): Map<Char, FloatArray> {
        val map = HashMap<Char, FloatArray>()
        for (item in letterKeys) {
            try {
                val b = item.first
                val loc = item.third
                b.getLocationOnScreen(loc)
                map.putIfAbsent(item.second, floatArrayOf(loc[0] + b.width / 2f, loc[1] + b.height / 2f))
            } catch (e: Exception) {}
        }
        return map
    }

    private fun dtw(a: List<FloatArray>, b: List<FloatArray>): Double {
        if (a.isEmpty() || b.isEmpty()) return Double.MAX_VALUE
        var prev = DoubleArray(b.size + 1) { Double.MAX_VALUE }
        prev[0] = 0.0
        for (i in 1..a.size) {
            val cur = DoubleArray(b.size + 1) { Double.MAX_VALUE }
            for (j in 1..b.size) {
                val dx = (a[i - 1][0] - b[j - 1][0]).toDouble()
                val dy = (a[i - 1][1] - b[j - 1][1]).toDouble()
                val cost = kotlin.math.sqrt(dx * dx + dy * dy)
                cur[j] = cost + minOf(prev[j], cur[j - 1], prev[j - 1])
            }
            prev = cur
        }
        return prev[b.size]
    }

    private fun rankWords(path: String): List<String> {
        val letters = buildString {
            for (ch in path.lowercase()) if (lastOrNull() != ch) append(ch)
        }
        if (letters.isEmpty()) return emptyList()
        val first = letters.first()
        val last = glideEndChar ?: letters.last()
        val centers = keyCenters()
        lastCenters = centers
        val actual = samplePath(glidePoints, 16)
        val kbWidth = (rootView?.width ?: 1).toFloat().coerceAtLeast(1f)
        lastKbWidth = kbWidth
        var actualLen = 0.0
        for (i in 1 until actual.size) {
            val dx = (actual[i][0] - actual[i - 1][0]).toDouble()
            val dy = (actual[i][1] - actual[i - 1][1]).toDouble()
            actualLen += kotlin.math.sqrt(dx * dx + dy * dy)
        }
        val directX = (actual.first()[0] - actual.last()[0]).toDouble()
        val directY = (actual.first()[1] - actual.last()[1]).toDouble()
        val directDist = kotlin.math.sqrt(directX * directX + directY * directY).coerceAtLeast(1.0)
        val straightness = actualLen / directDist
        val startCenter = centers[first]
        val endCenter = centers[last]
        val endpointSpan = if (startCenter != null && endCenter != null) kotlin.math.sqrt(
            (startCenter[0] - endCenter[0]) * (startCenter[0] - endCenter[0]) +
            (startCenter[1] - endCenter[1]) * (startCenter[1] - endCenter[1])
        ) else kbWidth
        val shortSwipe = endpointSpan < kbWidth * 0.45 && letters.length <= 9
        // Don't let a short-word prior beat a longer word that the captured path strongly supports.
        // Requiring 90% coverage preserves genuine short words when a longer candidate is missing a key.
        val hasStrongLongerMatch = dictionary.any { candidate ->
            val candidateLetters = candidate.filter { it.isLetter() }
            val matchLetters = buildString {
                for (ch in candidateLetters) if (lastOrNull() != ch) append(ch)
            }
            matchLetters.length > 3 && matchLetters.length <= 15 &&
                matchLetters.firstOrNull() == first && matchLetters.lastOrNull() == last &&
                lcs(letters, matchLetters).toDouble() / matchLetters.length >= 0.90
        }
        val scored = ArrayList<Pair<Double, String>>()
        // Preserve apostrophes in the displayed candidate, but match its letter sequence to the glide.
        // Avoid pruning longer words solely because the swipe starts and ends near each other.
        for ((idx, w) in dictionary.withIndex()) {
            val candidateLetters = w.filter { it.isLetter() }
            // A swipe cannot revisit a key, so doubled letters collapse on the path as well.
            // Without this, words like "will", "all" and "good" are unfairly penalized.
            val matchLetters = buildString {
                for (ch in candidateLetters) if (lastOrNull() != ch) append(ch)
            }
            if (matchLetters.length < 2 || matchLetters.length > 15) continue
            if (matchLetters[0] != first) continue
            val wPoints = ArrayList<FloatArray>(matchLetters.length)
            var missing = false
            for (ch in matchLetters) {
                val c = centers[ch]
                if (c == null) { missing = true; break }
                wPoints.add(c)
            }
            if (missing) continue
            var idealLen = 0.0
            for (i in 1 until wPoints.size) {
                val ix = (wPoints[i][0] - wPoints[i - 1][0]).toDouble()
                val iy = (wPoints[i][1] - wPoints[i - 1][1]).toDouble()
                idealLen += kotlin.math.sqrt(ix * ix + iy * iy)
            }
            val dtwDist = dtw(actual, wPoints) / kotlin.math.max(actual.size, wPoints.size)
            val shape = dtwDist / kbWidth
            // How far apart this word's own first and last keys are. The short-word bonus
            // should only apply to genuinely compact words, not to a long straight slide.
            val candidateSpan = if (wPoints.size >= 2) kotlin.math.sqrt(
                (wPoints.first()[0] - wPoints.last()[0]) * (wPoints.first()[0] - wPoints.last()[0]) +
                    (wPoints.first()[1] - wPoints.last()[1]) * (wPoints.first()[1] - wPoints.last()[1])
            ) else kbWidth
            val lenPenalty = if (idealLen < 1.0) 0.0 else kotlin.math.abs(actualLen / idealLen - 1.0)
            val endPenalty = if (w.last() == last) 0.0 else {
                val a = centers[last]
                val b = centers[w.last()]
                val adjacent = a != null && b != null && kotlin.math.sqrt(
                    (a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1])
                ) < kbWidth / 10f * 1.7f
                if (adjacent) 0.10 else 0.40
            }
            val l = lcs(letters, matchLetters)
            val charSupport = l.toDouble() / letters.length
            val wordCoverage = l.toDouble() / matchLetters.length
            var score = if (shortSwipe) {
                val lengthScore = kotlin.math.abs(matchLetters.length - letters.length) * 0.12
                shape * 1.4 + lenPenalty * 0.6 + lengthScore + endPenalty + (1.0 - charSupport) * 0.05 + idx * 0.0000002
            } else {
                val expectedLen = (actualLen / (kbWidth / 10f)).coerceIn(2.0, 14.0)
                val lengthScore = kotlin.math.abs(matchLetters.length - expectedLen) * 0.01
                shape * 2.2 + lenPenalty * 0.9 + lengthScore + endPenalty + (1.0 - charSupport) * 0.20 + idx * 0.0000002
            }
            // Swipe paths can include incidental keys; use candidate-letter coverage rather than requiring an exact path string.
            // Contractions are worth preferring only when the swipe actually supports them as a whole.
            // Requiring half the captured path to be explained stops "we'll" winning a long noisy glide.
            if (w.contains("'") && wordCoverage >= 0.75 && charSupport >= 0.5) score -= 1.1
            // A word you picked from the suggestion row should get a nudge, not a veto.
            // A flat boost let one mistaken pick keep winning swipes it barely fits forever.
            if (learnedWords.contains(w) && charSupport >= 0.30) score -= 0.5
            if (!hasStrongLongerMatch && w.length <= 3 && w.last() == last &&
                candidateSpan < kbWidth * 0.45 &&
                (endpointSpan < kbWidth * 0.45 || straightness < 1.22)) {
                score -= 2.2
            }
            scored.add(Pair(score, w))
        }
        scored.sortBy { it.first }
        val out = ArrayList<String>()
        for (p in scored) {
            if (!out.contains(p.second)) out.add(p.second)
            if (out.size >= 8) break
        }
        if (straightness < 1.18 && endpointSpan < kbWidth * 0.60) {
            val exact = dictionary.firstOrNull {
                it.length == 2 && it[0] == first && it[1] == last
            }
            if (exact != null) {
                out.remove(exact)
                out.add(0, exact)
            }
        }
        return out
    }

    private fun guessWord(path: String): String {
        val ranked = rankWords(path)
        return if (ranked.isNotEmpty()) ranked[0] else (glideEndChar?.let { path.first().toString() + it } ?: path)
    }

    private fun pasteClipboard() {
        try {
            val cm = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
            val clip = cm.primaryClip
            if (clip == null || clip.itemCount == 0) {
                android.widget.Toast.makeText(this, "Clipboard is empty", android.widget.Toast.LENGTH_SHORT).show()
                return
            }
            val text = clip.getItemAt(0).coerceToText(this)?.toString().orEmpty()
            if (text.isEmpty()) {
                android.widget.Toast.makeText(this, "Nothing to paste", android.widget.Toast.LENGTH_SHORT).show()
                return
            }
            currentInputConnection?.commitText(text, 1)
            buzz()
            android.widget.Toast.makeText(this, "Pasted", android.widget.Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            android.widget.Toast.makeText(this, "Paste failed", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    private fun copySelection() {
        try {
            var text = currentInputConnection?.getSelectedText(0)?.toString()
            if (text.isNullOrEmpty()) {
                val before = currentInputConnection?.getTextBeforeCursor(400, 0)?.toString().orEmpty()
                text = before.trim().split(Regex("\\s+")).lastOrNull { it.isNotEmpty() }
            }
            if (text.isNullOrEmpty()) {
                android.widget.Toast.makeText(this, "Nothing to copy", android.widget.Toast.LENGTH_SHORT).show()
                return
            }
            val cm = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
            cm.setPrimaryClip(android.content.ClipData.newPlainText("Kuntry Keyzboard", text))
            buzz()
            val label = if (text.length > 24) text.take(24) + "…" else text
            android.widget.Toast.makeText(this, "Copied: $label", android.widget.Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            android.widget.Toast.makeText(this, "Copy failed", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    private fun setupSuggestionRow(root: View) {
        try {
            val container = root.findViewById<LinearLayout>(R.id.kbRoot)
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.visibility = View.GONE
            row.setBackgroundColor(ThemeConfig.bgHex.toColorInt())
            container.addView(row, 1)
            suggestRow = row
        } catch (e: Exception) {}
    }

    private fun clearSuggestions() {
        try {
            lastWordLen = 0
            suggestRow?.visibility = View.GONE
            suggestRow?.removeAllViews()
        } catch (e: Exception) {}
    }

    private fun showSuggestions(words: List<String>, seen: String) {
        try {
            val row = suggestRow ?: return
            row.removeAllViews()
            if (words.isEmpty()) { row.visibility = View.GONE; return }
            val scroll = HorizontalScrollView(this)
            scroll.isHorizontalScrollBarEnabled = false
            val inner = LinearLayout(this)
            inner.orientation = LinearLayout.HORIZONTAL
            for (w in words.take(6)) {
                val b = Button(this)
                b.text = w
                b.textSize = 14f
                b.isAllCaps = false
                b.maxLines = 1
                b.setTextColor(keyTextColor())
                b.background = keyDrawable()
                b.setPadding(dp(14), 0, dp(14), 0)
                val lp = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    dp(42)
                )
                lp.setMargins(2, 2, 2, 2)
                b.layoutParams = lp
                b.setOnClickListener { replaceWith(w) }
                inner.addView(b)
            }
            scroll.addView(inner)
            row.addView(scroll, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(46)
            ))
            row.visibility = View.VISIBLE
        } catch (e: Exception) {}
    }

    private val dictionarySet by lazy { dictionary.map { it.lowercase() }.toSet() }

    private fun editDistance(a: String, b: String): Int {
        val dp = Array(a.length + 1) { IntArray(b.length + 1) }
        for (i in 0..a.length) dp[i][0] = i
        for (j in 0..b.length) dp[0][j] = j
        for (i in 1..a.length) {
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                dp[i][j] = minOf(dp[i - 1][j] + 1, dp[i][j - 1] + 1, dp[i - 1][j - 1] + cost)
            }
        }
        return dp[a.length][b.length]
    }

    // Conservative correction for tapped words: only fires on an unknown lowercase word
    // with a very close dictionary match. Capitalized words (names) are never touched.
    private fun autocorrectPreviousWord() {
        try {
            val ic = currentInputConnection ?: return
            val before = ic.getTextBeforeCursor(60, 0)?.toString() ?: return
            val word = Regex("[A-Za-z']+$").find(before)?.value ?: return
            if (word.length < 3 || word.contains("'")) return
            if (word.first().isUpperCase()) return
            val lower = word.lowercase()
            if (dictionarySet.contains(lower) || learnedWords.contains(word)) return
            val maxDist = if (lower.length <= 5) 1 else 2
            var best: String? = null
            var bestDist = Int.MAX_VALUE
            for (w in dictionary) {
                val cand = w.lowercase()
                if (cand.firstOrNull() != lower[0]) continue
                if (kotlin.math.abs(cand.length - lower.length) > maxDist) continue
                val d = editDistance(lower, cand)
                if (d in 1..maxDist && d < bestDist) {
                    best = w
                    bestDist = d
                    if (d == 1) break
                }
            }
            if (best != null) {
                ic.deleteSurroundingText(word.length, 0)
                ic.commitText(applyWordShift(best), 1)
            }
        } catch (e: Exception) {}
    }

    private fun suggestionChip(text: String, fontSize: Float = 14f): Button {
        val b = Button(this)
        b.text = text
        b.textSize = fontSize
        b.isAllCaps = false
        b.maxLines = 1
        b.setTextColor(keyTextColor())
        b.background = keyDrawable()
        b.setPadding(dp(14), 0, dp(14), 0)
        val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(42))
        lp.setMargins(2, 2, 2, 2)
        b.layoutParams = lp
        return b
    }

    // After a word is committed the strip shows, in order: swipe alternatives for that
    // word, predictions for the next word, and picture/emoji suggestions for keywords.
    private fun showMixedSuggestions(alternatives: List<String>, committedLower: String) {
        try {
            val row = suggestRow ?: return
            row.removeAllViews()
            val scroll = HorizontalScrollView(this)
            scroll.isHorizontalScrollBarEnabled = false
            val inner = LinearLayout(this)
            inner.orientation = LinearLayout.HORIZONTAL
            var added = false
            for (alt in alternatives) {
                if (alt.equals(committedLower, ignoreCase = true)) continue
                val chip = suggestionChip(alt)
                chip.setOnClickListener { replaceWith(alt) }
                inner.addView(chip)
                added = true
            }
            if (AiEngine.hasPictures(committedLower)) {
                for (pic in AiEngine.offlineGenerate(committedLower).take(4)) {
                    val chip = suggestionChip(pic, 18f)
                    chip.setOnClickListener { insertEmojiSuggestion(pic) }
                    inner.addView(chip)
                    added = true
                }
            }
            for (next in predictNext(committedLower).take(3)) {
                val chip = suggestionChip(next)
                chip.setOnClickListener { insertPredictedWord(next) }
                inner.addView(chip)
                added = true
            }
            if (!added) { row.visibility = View.GONE; return }
            scroll.addView(inner)
            row.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(46)))
            row.visibility = View.VISIBLE
        } catch (e: Exception) {}
    }

    private fun insertPredictedWord(word: String) {
        try {
            val out = applyWordShift(word)
            currentInputConnection?.commitText(out + " ", 1)
            if (uppercase && !shiftLocked) {
                uppercase = false
                buildQwerty()
                updateShift()
            }
            lastWordLen = out.length + 1
            buzz()
            showMixedSuggestions(emptyList(), word.lowercase())
        } catch (e: Exception) {}
    }

    private fun insertEmojiSuggestion(emoji: String) {
        try {
            buzz()
            currentInputConnection?.commitText(emoji + " ", 1)
            lastWordLen = emoji.length + 1
            rememberEmoji(emoji)
            clearSuggestions()
        } catch (e: Exception) {}
    }

    private fun showPicSuggestions(wordLower: String) {
        try {
            if (!AiEngine.hasPictures(wordLower)) return
            val row = suggestRow ?: return
            row.removeAllViews()
            val scroll = HorizontalScrollView(this)
            scroll.isHorizontalScrollBarEnabled = false
            val inner = LinearLayout(this)
            inner.orientation = LinearLayout.HORIZONTAL
            for (pic in AiEngine.offlineGenerate(wordLower).take(4)) {
                val chip = suggestionChip(pic, 18f)
                chip.setOnClickListener { insertEmojiSuggestion(pic) }
                inner.addView(chip)
            }
            scroll.addView(inner)
            row.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(46)))
            row.visibility = View.VISIBLE
        } catch (e: Exception) {}
    }

    private fun replaceWith(word: String) {
        try {
            if (lastWordLen > 0) currentInputConnection?.deleteSurroundingText(lastWordLen, 0)
            val out = applyWordShift(word)
            currentInputConnection?.commitText(out + " ", 1)
            if (uppercase && !shiftLocked) {
                uppercase = false
                buildQwerty()
                updateShift()
            }
            lastWordLen = out.length + 1
            learnedWords.add(word)
            try {
                getSharedPreferences("aimoji", MODE_PRIVATE).edit()
                    .putStringSet("swipe_learned", learnedWords).apply()
            } catch (e: Exception) {}
            clearSuggestions()
        } catch (e: Exception) {}
    }

    private fun setupDelete(root: View) {
        try {
            root.findViewById<Button>(R.id.btnDelete).setOnTouchListener { _, ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        stopDelete()
                        deleteHeld = false
                        deleteDelay = 95L
                        val r = object : Runnable {
                            override fun run() {
                                deleteHeld = true
                                deleteOne()
                                if (deleteDelay > 30L) deleteDelay -= 6L
                                handler.postDelayed(this, deleteDelay)
                            }
                        }
                        deleteRunnable = r
                        handler.postDelayed(r, 400L)
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        stopDelete()
                        if (!deleteHeld) deleteOne()
                        true
                    }
                    else -> true
                }
            }
        } catch (e: Exception) {}
    }

    private fun stopDelete() {
        deleteRunnable?.let { handler.removeCallbacks(it) }
        deleteRunnable = null
        deleteHeld = false
    }

    private fun deleteOne() {
        try {
            clearSuggestions()
            currentInputConnection?.deleteSurroundingText(1, 0)
        } catch (e: Exception) {}
    }

    private fun blend(c: Int, other: Int, f: Float): Int {
        return Color.rgb(
            (Color.red(c) + (Color.red(other) - Color.red(c)) * f).toInt(),
            (Color.green(c) + (Color.green(other) - Color.green(c)) * f).toInt(),
            (Color.blue(c) + (Color.blue(other) - Color.blue(c)) * f).toInt()
        )
    }

    private fun keyTextColor(): Int {
        val c = ThemeConfig.accentHex.toColorInt()
        val lum = 0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)
        return if (lum > 150) Color.BLACK else Color.WHITE
    }

    private fun keyDrawable(): android.graphics.drawable.Drawable {
        val accent = ThemeConfig.accentHex.toColorInt()
        val r = dp(ThemeConfig.keyRadiusDp).toFloat()
        val top = blend(accent, Color.WHITE, 0.42f)
        val bottom = blend(accent, Color.BLACK, 0.20f)
        val normal = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(top, accent, bottom)).apply {
            cornerRadius = r
            setStroke(dp(1), blend(accent, Color.WHITE, 0.55f))
        }
        val pressed = GradientDrawable().apply {
            cornerRadius = r
            setColor(blend(accent, Color.BLACK, 0.22f))
            setStroke(dp(1), blend(accent, Color.WHITE, 0.35f))
        }
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), pressed)
            addState(intArrayOf(), normal)
        }
    }



    private fun enterDrawable(): android.graphics.drawable.Drawable {
        return if (ThemeConfig.accentHex.equals("#C41E3A", ignoreCase = true)) {
            blackKeyDrawable()
        } else {
            redKeyDrawable()
        }
    }

    private fun blackKeyDrawable(): android.graphics.drawable.Drawable {
        val r = dp(ThemeConfig.keyRadiusDp).toFloat()
        val normal = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(
            Color.parseColor("#3A3A3A"), Color.parseColor("#151515"), Color.parseColor("#050505")
        )).apply {
            cornerRadius = r
            setStroke(dp(1), Color.parseColor("#6A6A6A"))
        }
        val pressed = GradientDrawable().apply {
            cornerRadius = r
            setColor(Color.parseColor("#000000"))
            setStroke(dp(1), Color.parseColor("#888888"))
        }
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), pressed)
            addState(intArrayOf(), normal)
        }
    }

    private fun redKeyDrawable(): android.graphics.drawable.Drawable {
        val r = dp(ThemeConfig.keyRadiusDp).toFloat()
        val top = Color.parseColor("#E63950")
        val bottom = Color.parseColor("#B0162E")
        val normal = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(top, Color.parseColor("#C41E3A"), bottom)).apply {
            cornerRadius = r
            setStroke(dp(1), Color.parseColor("#FF8A9A"))
        }
        val pressed = GradientDrawable().apply {
            cornerRadius = r
            setColor(Color.parseColor("#8E1024"))
        }
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), pressed)
            addState(intArrayOf(), normal)
        }
    }

    private fun styleBottom(v: View) {
        val ids = listOf(R.id.btnEmoji, R.id.btnShift, R.id.btnSpace, R.id.btnSearch, R.id.btnGear, R.id.btnDelete, R.id.btnReturn)
        for (id in ids) {
            try {
                val b = v.findViewById<Button>(id)
                // A wrapped second line made the Enter key taller than the rest of the row.
                b.isAllCaps = false
                b.maxLines = 1
                b.isSingleLine = true
                b.setPadding(dp(2), 0, dp(2), 0)
                val lp = b.layoutParams as LinearLayout.LayoutParams
                lp.height = dp(50)
                if (id == R.id.btnReturn) {
                    b.background = InsetDrawable(enterDrawable(), dp(1), 0, dp(1), 0)
                    b.setTextColor(Color.WHITE)
                    b.text = enterLabel()
                    b.textSize = 12f
                    lp.weight = 1.6f
                } else {
                    b.background = InsetDrawable(keyDrawable(), dp(1), 0, dp(1), 0)
                    b.setTextColor(keyTextColor())
                    b.textSize = 15f
                }
                b.layoutParams = lp
            } catch (e: Exception) {}
        }
    }

    override fun onStartInputView(info: android.view.inputmethod.EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        try {
            stopDelete()
            dismissPreview()
            captureEditorInfo(info)
            ThemeConfig.load(this)
            rootView?.findViewById<View>(R.id.kbRoot)?.setBackgroundColor(ThemeConfig.bgHex.toColorInt())
            buildQwerty()
            rootView?.let { styleBottom(it) }
            autoCapNext()
        } catch (e: Exception) {}
    }

    override fun onUpdateSelection(
        oldSelStart: Int, oldSelEnd: Int, newSelStart: Int, newSelEnd: Int,
        candidatesStart: Int, candidatesEnd: Int
    ) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        try {
            if (shiftLocked || uppercase) return
            val before = currentInputConnection?.getTextBeforeCursor(2, 0)?.toString() ?: return
            val sentenceStart = before.isEmpty() || before.endsWith("\n") ||
                (before.length >= 2 && before[0] in ".!?" && before[1].isWhitespace())
            if (sentenceStart) autoCapNext()
        } catch (e: Exception) {}
    }

    override fun onFinishInput() {
        stopDelete()
        super.onFinishInput()
    }

    private fun recentEmojis(): List<String> {
        return try {
            val raw = getSharedPreferences("aimoji", MODE_PRIVATE).getString("recent_emojis", "") ?: ""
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
            getSharedPreferences("aimoji", MODE_PRIVATE)
                .edit().putString("recent_emojis", cur.take(10).joinToString("|")).apply()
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
            emojiRow.setOnItemClickListener { _, _, pos, _ -> sendEmoji(list[pos]) }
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

    private fun tick() {
        try {
            if (ThemeConfig.vibrateMs <= 0) return
            val vib = getSystemService(VIBRATOR_SERVICE) as Vibrator
            if (Build.VERSION.SDK_INT >= 26) {
                vib.vibrate(VibrationEffect.createOneShot(14L, 95))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(14L)
            }
        } catch (e: Exception) {}
    }

    private inner class KeyFeedbackDrawable(ctx: Context, private val host: View) : Drawable() {
        private val pts = ArrayList<FloatArray>()
        private var ch: Char? = null
        private var fx = 0f
        private var fy = 0f
        private var kw = 0f
        private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dp(5).toFloat()
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        private val bubble = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = dp(28).toFloat()
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        private val rect = RectF()
        private val path = Path()

        fun show(points: List<FloatArray>, c: Char?, x: Float, y: Float, keyWidth: Int) {
            pts.clear()
            pts.addAll(points)
            ch = c
            fx = x
            fy = y
            kw = keyWidth.toFloat()
            // ViewOverlay drawables have empty bounds unless set, which broke both the
            // horizontal clamp and invalidation, leaving a stale letter floating on screen.
            if (host.width > 0 && host.height > 0) setBounds(0, 0, host.width, host.height)
            invalidateSelf()
        }

        fun clear() {
            pts.clear()
            ch = null
            if (host.width > 0 && host.height > 0) setBounds(0, 0, host.width, host.height)
            invalidateSelf()
            host.invalidate()
        }

        override fun draw(canvas: Canvas) {
            if (pts.size < 2 && ch == null) return
            val loc = IntArray(2)
            host.getLocationOnScreen(loc)
            val accent = ThemeConfig.accentHex.toColorInt()
            stroke.color = Color.argb(190, Color.red(accent), Color.green(accent), Color.blue(accent))
            path.reset()
            var first = true
            for (p in pts) {
                val x = p[0] - loc[0]
                val y = p[1] - loc[1]
                if (first) { path.moveTo(x, y); first = false } else path.lineTo(x, y)
            }
            canvas.drawPath(path, stroke)
            val c = ch ?: return
            val w = kw.coerceAtLeast(dp(36).toFloat())
            val h = dp(54).toFloat()
            val left = (fx - loc[0] - w / 2f).coerceIn(0f, (host.width - w).coerceAtLeast(0f))
            val top = (fy - loc[1] - h - dp(10)).coerceAtLeast(0f)
            rect.set(left, top, left + w, top + h)
            bubble.color = accent
            canvas.drawRoundRect(rect, dp(12).toFloat(), dp(12).toFloat(), bubble)
            val lum = 0.299 * Color.red(accent) + 0.587 * Color.green(accent) + 0.114 * Color.blue(accent)
            text.color = if (lum > 150) Color.BLACK else Color.WHITE
            val label = if (uppercase || shiftLocked) c.uppercase() else c.toString()
            val baseline = rect.centerY() - (text.descent() + text.ascent()) / 2f
            canvas.drawText(label, rect.centerX(), baseline, text)
        }

        override fun setAlpha(alpha: Int) {}
        override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) {}
        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = android.graphics.PixelFormat.TRANSLUCENT
    }
}
