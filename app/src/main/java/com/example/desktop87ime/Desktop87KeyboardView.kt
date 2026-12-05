package com.example.desktop87ime

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import kotlin.math.min
import kotlin.math.roundToInt

data class KeySpec(
    val id: String,
    val label: String,
    val shiftLabel: String? = null,
    val codePoint: Int? = null,
    val keyCode: Int? = null,
    val row: Int,
    val colStart: Float,
    val colSpan: Float,
    val isLetter: Boolean = false,
    val repeatable: Boolean = false,
    val isModifier: Boolean = false
)

class Desktop87KeyboardView(
    context: Context,
    private val onKeyPress: (KeySpec) -> Unit
) : View(context) {
    private var shifted = false
    private var capsLocked = false
    private var controlLatched = false
    private var superLatched = false
    private var altLatched = false
    private var altGrLatched = false
    private var keyboardHeightPercent = KeyboardPrefs.DEFAULT_HEIGHT_PERCENT
    private var letterHitBoxScale = KeyboardPrefs.DEFAULT_HIT_BOX_PERCENT / 100f
    private var keyBordersEnabled = true
    private var hapticsEnabled = true
    private var enterLabel = "Enter"
    private var activePointerId: Int? = null
    private var pressedKeyId: String? = null
    private var repeatingKeyId: String? = null
    private val repeatHandler = Handler(Looper.getMainLooper())
    private var repeatRunnable: Runnable? = null

    private val backgroundPaint = Paint().apply {
        color = Color.parseColor("#090A0D")
        style = Paint.Style.FILL
    }
    private val keyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#17191F")
        style = Paint.Style.FILL
    }
    private val pressedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#303846")
        style = Paint.Style.FILL
    }
    private val modifierActivePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#26384D")
        style = Paint.Style.FILL
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#2C313A")
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E6EAF0")
        textAlign = Paint.Align.CENTER
    }

    private data class BuiltKey(
        val spec: KeySpec,
        val visualRect: RectF,
        val hitRect: RectF
    )

    private val builtKeys = mutableListOf<BuiltKey>()
    private val specs = buildLayoutSpecs()

    fun reloadPreferences() {
        keyboardHeightPercent = KeyboardPrefs.heightPercent(context)
        letterHitBoxScale = KeyboardPrefs.hitBoxPercent(context) / 100f
        keyBordersEnabled = KeyboardPrefs.keyBordersEnabled(context)
        hapticsEnabled = KeyboardPrefs.hapticsEnabled(context)
        requestLayout()
        invalidate()
    }

    fun setModifierState(
        shiftedValue: Boolean,
        capsLockedValue: Boolean,
        controlValue: Boolean,
        superValue: Boolean,
        altValue: Boolean,
        altGrValue: Boolean
    ) {
        shifted = shiftedValue
        capsLocked = capsLockedValue
        controlLatched = controlValue
        superLatched = superValue
        altLatched = altValue
        altGrLatched = altGrValue
        invalidate()
    }

    fun setEnterLabel(label: String) {
        enterLabel = label
        invalidate()
    }

    fun cancelActivePress() {
        clearTouch()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val desiredHeight =
            (resources.displayMetrics.heightPixels * keyboardHeightPercent / 100f).roundToInt()
        val height = when (MeasureSpec.getMode(heightMeasureSpec)) {
            MeasureSpec.UNSPECIFIED -> desiredHeight
            else -> min(desiredHeight, MeasureSpec.getSize(heightMeasureSpec))
        }.coerceAtLeast(1)
        val width = getDefaultSize(suggestedMinimumWidth, widthMeasureSpec)
        setMeasuredDimension(width, height)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        rebuildGeometry(w.toFloat(), h.toFloat())
    }

    private fun rebuildGeometry(w: Float, h: Float) {
        builtKeys.clear()
        val columns = 23f
        val rows = 6f
        val padding = 6f
        val usableWidth = (w - padding * 2f).coerceAtLeast(1f)
        val usableHeight = (h - padding * 2f).coerceAtLeast(1f)
        val unitWidth = usableWidth / columns
        val rowHeight = usableHeight / rows
        textPaint.textSize = min(rowHeight * 0.36f, 34f)

        for (spec in specs) {
            val left = padding + spec.colStart * unitWidth + 2f
            val top = padding + spec.row * rowHeight + 2f
            val visualWidth = spec.colSpan * unitWidth - 4f
            val keyHeight = rowHeight - 4f
            val visualRect = RectF(left, top, left + visualWidth, top + keyHeight)
            val hitWidth = visualWidth * if (spec.isLetter) letterHitBoxScale else 1f
            val hitRect = RectF(
                (visualRect.centerX() - hitWidth / 2f).coerceAtLeast(padding),
                top,
                (visualRect.centerX() + hitWidth / 2f).coerceAtMost(w - padding),
                top + keyHeight
            )
            builtKeys.add(BuiltKey(spec, visualRect, hitRect))
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), backgroundPaint)
        val fontMetrics = textPaint.fontMetrics
        val textOffset = (fontMetrics.descent + fontMetrics.ascent) / 2f

        for (key in builtKeys) {
            val modifierActive = when (key.spec.id) {
                "SHIFT", "SHIFT_RIGHT" -> shifted
                "CAPS" -> capsLocked
                "CTRL", "CTRL_RIGHT" -> controlLatched
                "SUPER_LEFT", "SUPER_RIGHT" -> superLatched
                "ALT" -> altLatched
                "ALTGR" -> altGrLatched
                else -> false
            }
            val paint = when {
                pressedKeyId == key.spec.id -> pressedPaint
                modifierActive -> modifierActivePaint
                else -> keyPaint
            }
            canvas.drawRoundRect(key.visualRect, 10f, 10f, paint)
            if (keyBordersEnabled) {
                canvas.drawRoundRect(key.visualRect, 10f, 10f, borderPaint)
            }

            val label = when {
                key.spec.id == "ENTER" -> enterLabel
                (shifted xor capsLocked) && key.spec.shiftLabel != null -> key.spec.shiftLabel
                (shifted xor capsLocked) && key.spec.codePoint?.toChar()?.isLetter() == true ->
                    key.spec.codePoint.toChar().uppercaseChar().toString()
                else -> key.spec.label
            }
            canvas.drawText(
                label,
                key.visualRect.centerX(),
                key.visualRect.centerY() - textOffset,
                textPaint
            )
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                activePointerId = event.getPointerId(0)
                val hit = findKey(event.getX(0), event.getY(0))
                pressedKeyId = hit?.spec?.id
                if (hit?.spec?.repeatable == true) {
                    repeatingKeyId = hit.spec.id
                    fireKey(hit.spec)
                    startRepeating(hit.spec)
                }
                invalidate()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val pointerId = activePointerId
                if (pointerId != null) {
                    val pointerIndex = event.findPointerIndex(pointerId)
                    if (pointerIndex >= 0) {
                        val oldKeyId = pressedKeyId
                        updatePressedKey(event.getX(pointerIndex), event.getY(pointerIndex))
                        if (pressedKeyId != oldKeyId) {
                            stopRepeating()
                            repeatingKeyId = null
                        }
                    }
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                val pointerId = activePointerId
                if (pointerId != null) {
                    val pointerIndex = event.findPointerIndex(pointerId)
                    if (pointerIndex >= 0) {
                        val hit = findKey(event.getX(pointerIndex), event.getY(pointerIndex))
                        if (hit != null && repeatingKeyId != hit.spec.id) {
                            fireKey(hit.spec)
                        }
                    }
                }
                clearTouch()
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                clearTouch()
                return true
            }
            MotionEvent.ACTION_POINTER_UP -> {
                if (event.getPointerId(event.actionIndex) == activePointerId) {
                    clearTouch()
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onDetachedFromWindow() {
        stopRepeating()
        super.onDetachedFromWindow()
    }

    private fun startRepeating(spec: KeySpec) {
        stopRepeating()
        val task = object : Runnable {
            override fun run() {
                if (activePointerId == null || repeatingKeyId != spec.id) return
                fireKey(spec)
                repeatHandler.postDelayed(this, 55L)
            }
        }
        repeatRunnable = task
        repeatHandler.postDelayed(task, 450L)
    }

    private fun stopRepeating() {
        repeatRunnable?.let(repeatHandler::removeCallbacks)
        repeatRunnable = null
    }

    private fun fireKey(spec: KeySpec) {
        if (hapticsEnabled) {
            performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }
        onKeyPress(spec)
    }

    private fun updatePressedKey(x: Float, y: Float) {
        val nextKeyId = findKey(x, y)?.spec?.id
        if (nextKeyId != pressedKeyId) {
            pressedKeyId = nextKeyId
            invalidate()
        }
    }

    private fun findKey(x: Float, y: Float): BuiltKey? =
        builtKeys
            .filter { it.hitRect.contains(x, y) }
            .minByOrNull {
                val dx = x - it.visualRect.centerX()
                val dy = y - it.visualRect.centerY()
                dx * dx + dy * dy
            }

    private fun clearTouch() {
        stopRepeating()
        activePointerId = null
        pressedKeyId = null
        repeatingKeyId = null
        invalidate()
    }

    companion object {
        private fun letter(character: Char, row: Int, colStart: Float) = KeySpec(
            id = "LETTER_${character.uppercaseChar()}",
            label = character.toString(),
            shiftLabel = character.uppercaseChar().toString(),
            codePoint = character.code,
            row = row,
            colStart = colStart,
            colSpan = 0.96f,
            isLetter = true
        )

        private fun buildLayoutSpecs(): List<KeySpec> {
            val keys = mutableListOf<KeySpec>()
            fun add(
                id: String,
                label: String,
                row: Int,
                colStart: Float,
                colSpan: Float,
                keyCode: Int? = null,
                codePoint: Int? = null,
                shiftLabel: String? = null,
                repeatable: Boolean = false,
                isModifier: Boolean = false
            ) {
                keys += KeySpec(
                    id = id,
                    label = label,
                    shiftLabel = shiftLabel,
                    codePoint = codePoint,
                    keyCode = keyCode,
                    row = row,
                    colStart = colStart,
                    colSpan = colSpan,
                    repeatable = repeatable,
                    isModifier = isModifier
                )
            }

            add("ESC", "Esc", 0, 0f, 1.1f, KeyEvent.KEYCODE_ESCAPE)
            (1..12).forEach { number ->
                add(
                    "F$number",
                    "F$number",
                    0,
                    1.35f + (number - 1) * 0.9f,
                    0.84f,
                    KeyEvent.KEYCODE_F1 + number - 1
                )
            }
            add("PRTSC", "PrtSc", 0, 12.45f, 1.35f, KeyEvent.KEYCODE_SYSRQ)
            add("SCRLK", "ScrLk", 0, 13.9f, 1.35f, KeyEvent.KEYCODE_SCROLL_LOCK)
            add("HIDE", "Hide", 0, 15.35f, 1.4f)

            val numberKeys = listOf("`~", "1!", "2@", "3#", "4$", "5%", "6^", "7&", "8*", "9(", "0)", "-_", "=+")
            numberKeys.forEachIndexed { index, pair ->
                add(
                    "NUMBER_$index",
                    pair[0].toString(),
                    1,
                    index.toFloat(),
                    0.96f,
                    codePoint = pair[0].code,
                    shiftLabel = pair[1].toString()
                )
            }
            add("BKSP", "Bksp", 1, 13f, 2.7f, KeyEvent.KEYCODE_DEL, repeatable = true)
            add("INS", "Ins", 1, 16.7f, 1.35f, KeyEvent.KEYCODE_INSERT)
            add("HOME", "Home", 1, 18.3f, 1.35f, KeyEvent.KEYCODE_MOVE_HOME)
            add("PGUP", "PgUp", 1, 19.9f, 1.35f, KeyEvent.KEYCODE_PAGE_UP)

            add("TAB", "Tab", 2, 0f, 1.4f, KeyEvent.KEYCODE_TAB)
            "qwertyuiop".forEachIndexed { index, character ->
                keys += letter(character, 2, 1.5f + index)
            }
            add("LBRC", "[", 2, 11.5f, 0.95f, codePoint = '['.code, shiftLabel = "{")
            add("RBRC", "]", 2, 12.5f, 0.95f, codePoint = ']'.code, shiftLabel = "}")
            add("BKSL", "\\", 2, 13.5f, 1.45f, codePoint = '\\'.code, shiftLabel = "|")
            add("DEL", "Del", 2, 16.7f, 1.35f, KeyEvent.KEYCODE_FORWARD_DEL, repeatable = true)
            add("END", "End", 2, 18.3f, 1.35f, KeyEvent.KEYCODE_MOVE_END)
            add("PGDN", "PgDn", 2, 19.9f, 1.35f, KeyEvent.KEYCODE_PAGE_DOWN)

            add("CAPS", "Caps", 3, 0f, 1.7f, isModifier = true)
            "asdfghjkl".forEachIndexed { index, character ->
                keys += letter(character, 3, 1.8f + index)
            }
            add("SCLN", ";", 3, 10.8f, 0.95f, codePoint = ';'.code, shiftLabel = ":")
            add("QUOT", "'", 3, 11.8f, 0.95f, codePoint = '\''.code, shiftLabel = "\"")
            add("ENTER", "Enter", 3, 12.8f, 2.6f, KeyEvent.KEYCODE_ENTER)

            add("SHIFT", "Shift", 4, 0f, 2.1f, isModifier = true)
            "zxcvbnm".forEachIndexed { index, character ->
                keys += letter(character, 4, 2.1f + index)
            }
            add("COMM", ",", 4, 9.1f, 0.95f, codePoint = ','.code, shiftLabel = "<")
            add("DOT", ".", 4, 10.1f, 0.95f, codePoint = '.'.code, shiftLabel = ">")
            add("SLSH", "/", 4, 11.1f, 0.95f, codePoint = '/'.code, shiftLabel = "?")
            add("SHIFT_RIGHT", "Shift", 4, 12.1f, 2.6f, isModifier = true)
            add("UP", "↑", 4, 18.3f, 1.35f, KeyEvent.KEYCODE_DPAD_UP, repeatable = true)

            add("CTRL", "Ctrl", 5, 0f, 1.5f, isModifier = true)
            add("SUPER_LEFT", "Super", 5, 1.5f, 1.4f, isModifier = true)
            add("ALT", "Alt", 5, 2.9f, 1.4f, isModifier = true)
            add("SPACE", "Space", 5, 4.3f, 5.8f, codePoint = ' '.code)
            add("ALTGR", "AltGr", 5, 10.1f, 1.5f, isModifier = true)
            add("SUPER_RIGHT", "Super", 5, 11.6f, 1.5f, isModifier = true)
            add("MENU", "Menu", 5, 13.1f, 1.4f, KeyEvent.KEYCODE_MENU)
            add("CTRL_RIGHT", "Ctrl", 5, 14.5f, 1.5f, isModifier = true)
            add("LEFT", "←", 5, 18.3f, 1.2f, KeyEvent.KEYCODE_DPAD_LEFT, repeatable = true)
            add("DOWN", "↓", 5, 19.8f, 1.2f, KeyEvent.KEYCODE_DPAD_DOWN, repeatable = true)
            add("RIGHT", "→", 5, 21.3f, 1.2f, KeyEvent.KEYCODE_DPAD_RIGHT, repeatable = true)

            return keys
        }
    }
}
