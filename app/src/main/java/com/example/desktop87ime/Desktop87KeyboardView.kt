package com.example.desktop87ime

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import kotlin.math.min

data class KeySpec(
    val id: String,
    val label: String,
    val shiftLabel: String? = null,
    val codePoint: Int? = null,
    val keyCode: Int? = null,
    val row: Int,
    val colStart: Float,
    val colSpan: Float,
    val hitScaleX: Float = 1.0f,
    val isModifier: Boolean = false
)

class Desktop87KeyboardView(
    context: Context,
    private val onKeyPress: (KeySpec) -> Unit
) : View(context) {
    private var shifted = false
    private var capsLocked = false
    private var activePointerId: Int? = null
    private var pressedKeyId: String? = null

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

    fun setShiftState(shiftedValue: Boolean, capsLockedValue: Boolean) {
        shifted = shiftedValue
        capsLocked = capsLockedValue
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        rebuildGeometry(w.toFloat(), h.toFloat())
    }

    private fun rebuildGeometry(w: Float, h: Float) {
        builtKeys.clear()
        val columns = 15.5f
        val rows = 5f
        val padding = 6f
        val usableWidth = w - padding * 2f
        val usableHeight = h - padding * 2f
        val unitWidth = usableWidth / columns
        val rowHeight = usableHeight / rows
        textPaint.textSize = min(rowHeight * 0.36f, 34f)

        for (spec in specs) {
            val left = padding + spec.colStart * unitWidth + 3f
            val top = padding + spec.row * rowHeight + 3f
            val visualWidth = spec.colSpan * unitWidth - 6f
            val keyHeight = rowHeight - 6f
            val visualRect = RectF(left, top, left + visualWidth, top + keyHeight)
            val hitWidth = visualWidth * spec.hitScaleX
            val hitRight = min(w - padding, left + hitWidth)
            val hitRect = RectF(left, top, hitRight, top + keyHeight)
            builtKeys.add(BuiltKey(spec, visualRect, hitRect))
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), backgroundPaint)
        val fontMetrics = textPaint.fontMetrics
        val textOffset = (fontMetrics.descent + fontMetrics.ascent) / 2f

        for (key in builtKeys) {
            val modifierActive = key.spec.isModifier &&
                ((key.spec.id == "CAPS" && capsLocked) ||
                    ((key.spec.id == "LFSH" || key.spec.id == "RTSH") && shifted))
            val paint = when {
                pressedKeyId == key.spec.id -> pressedPaint
                modifierActive -> modifierActivePaint
                else -> keyPaint
            }
            canvas.drawRoundRect(key.visualRect, 12f, 12f, paint)
            canvas.drawRoundRect(key.visualRect, 12f, 12f, borderPaint)

            val effectiveShift = shifted xor capsLocked
            val label = if (effectiveShift && key.spec.shiftLabel != null) {
                key.spec.shiftLabel
            } else if (effectiveShift && key.spec.codePoint != null &&
                key.spec.codePoint.toChar().isLetter()
            ) {
                key.spec.codePoint.toChar().uppercaseChar().toString()
            } else {
                key.spec.label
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
                updatePressedKey(event.getX(0), event.getY(0))
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val pointerId = activePointerId
                if (pointerId != null) {
                    val pointerIndex = event.findPointerIndex(pointerId)
                    if (pointerIndex >= 0) {
                        updatePressedKey(event.getX(pointerIndex), event.getY(pointerIndex))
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
                        if (hit != null) {
                            onKeyPress(hit.spec)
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
                val pointerId = event.getPointerId(event.actionIndex)
                if (pointerId == activePointerId) {
                    clearTouch()
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun updatePressedKey(x: Float, y: Float) {
        val hit = findKey(x, y)
        val nextKeyId = hit?.spec?.id
        if (nextKeyId != pressedKeyId) {
            pressedKeyId = nextKeyId
            invalidate()
        }
    }

    private fun findKey(x: Float, y: Float): BuiltKey? =
        builtKeys.firstOrNull { it.hitRect.contains(x, y) }

    private fun clearTouch() {
        activePointerId = null
        pressedKeyId = null
        invalidate()
    }

    companion object {
        private fun letter(
            id: String,
            character: Char,
            row: Int,
            colStart: Float
        ) = KeySpec(
            id = id,
            label = character.toString(),
            shiftLabel = character.uppercaseChar().toString(),
            codePoint = character.code,
            row = row,
            colStart = colStart,
            colSpan = 1.0f,
            hitScaleX = 1.35f
        )

        private fun buildLayoutSpecs(): List<KeySpec> {
            val keys = mutableListOf<KeySpec>()

            keys += KeySpec("ESC", "Esc", row = 0, colStart = 0f, colSpan = 1.1f,
                keyCode = KeyEvent.KEYCODE_ESCAPE)
            listOf("F1", "F2", "F3", "F4", "F5", "F6", "F7", "F8", "F9", "F10", "F11", "F12")
                .forEachIndexed { index, label ->
                    keys += KeySpec("FK${index + 1}", label, row = 0,
                        colStart = 1.2f + index, colSpan = 0.95f)
                }
            keys += KeySpec("PRSC", "PrtSc", row = 0, colStart = 13.3f, colSpan = 1.1f)

            val numbers = listOf("`~", "1!", "2@", "3#", "4$", "5%", "6^",
                "7&", "8*", "9(", "0)", "-_", "=+")
            numbers.forEachIndexed { index, pair ->
                keys += KeySpec(
                    id = "AE$index",
                    label = pair[0].toString(),
                    shiftLabel = pair[1].toString(),
                    codePoint = pair[0].code,
                    row = 1,
                    colStart = index.toFloat(),
                    colSpan = 0.96f
                )
            }
            keys += KeySpec("BKSP", "Bksp", row = 1, colStart = 13.0f, colSpan = 1.5f,
                keyCode = KeyEvent.KEYCODE_DEL)

            keys += KeySpec("TAB", "Tab", row = 2, colStart = 0f, colSpan = 1.3f,
                codePoint = '\t'.code)
            listOf('q', 'w', 'e', 'r', 't', 'y', 'u', 'i', 'o', 'p')
                .forEachIndexed { index, character ->
                    keys += letter("AD${index + 1}", character, 2, 1.35f + index)
                }
            keys += KeySpec("LBRC", "[", "{", '['.code, row = 2, colStart = 11.35f, colSpan = 0.95f)
            keys += KeySpec("RBRC", "]", "}", ']'.code, row = 2, colStart = 12.35f, colSpan = 0.95f)
            keys += KeySpec("BKSL", "\\", "|", '\\'.code, row = 2, colStart = 13.35f, colSpan = 1.1f)

            keys += KeySpec("CAPS", "Caps", row = 3, colStart = 0f, colSpan = 1.5f,
                isModifier = true)
            listOf('a', 's', 'd', 'f', 'g', 'h', 'j', 'k', 'l')
                .forEachIndexed { index, character ->
                    keys += letter("AC${index + 1}", character, 3, 1.55f + index)
                }
            keys += KeySpec("SCLN", ";", ":", ';'.code, row = 3, colStart = 10.55f, colSpan = 0.95f)
            keys += KeySpec("QUOT", "'", "\"", '\''.code, row = 3, colStart = 11.55f, colSpan = 0.95f)
            keys += KeySpec("RTRN", "Enter", row = 3, colStart = 12.55f, colSpan = 1.9f,
                keyCode = KeyEvent.KEYCODE_ENTER)

            keys += KeySpec("LFSH", "Shift", row = 4, colStart = 0f, colSpan = 1.8f,
                isModifier = true)
            listOf('z', 'x', 'c', 'v', 'b', 'n', 'm')
                .forEachIndexed { index, character ->
                    keys += letter("AB${index + 1}", character, 4, 1.85f + index)
                }
            keys += KeySpec("COMM", ",", "<", ','.code, row = 4, colStart = 8.85f, colSpan = 0.95f)
            keys += KeySpec("DOT", ".", ">", '.'.code, row = 4, colStart = 9.85f, colSpan = 0.95f)
            keys += KeySpec("SLSH", "/", "?", '/'.code, row = 4, colStart = 10.85f, colSpan = 0.95f)
            keys += KeySpec("RTSH", "Shift", row = 4, colStart = 11.85f, colSpan = 1.4f,
                isModifier = true)
            keys += KeySpec("LEFT", "←", row = 4, colStart = 13.3f, colSpan = 0.7f,
                keyCode = KeyEvent.KEYCODE_DPAD_LEFT)
            keys += KeySpec("RGHT", "→", row = 4, colStart = 14.05f, colSpan = 0.7f,
                keyCode = KeyEvent.KEYCODE_DPAD_RIGHT)

            return keys
        }
    }
}
