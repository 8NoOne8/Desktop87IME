package com.example.desktop87ime

import android.inputmethodservice.InputMethodService
import android.inputmethodservice.InputMethodService.Insets
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.os.SystemClock

class Desktop87ImeService : InputMethodService() {
    private var shifted = false
    private var capsLocked = false
    private var controlLatched = false
    private var superLatched = false
    private var altLatched = false
    private var altGrLatched = false
    private var editorInfo: EditorInfo? = null
    private lateinit var keyboardView: Desktop87KeyboardView

    override fun onEvaluateFullscreenMode() = false

    override fun onCreateInputView(): View {
        keyboardView = Desktop87KeyboardView(this, ::handleKey)
        keyboardView.reloadPreferences()
        updateModifierDisplay()
        return keyboardView
    }

    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        editorInfo = info
        resetOneShotState()
        if (::keyboardView.isInitialized) {
            keyboardView.reloadPreferences()
            keyboardView.setEnterLabel(enterLabel(info))
            updateModifierDisplay()
        }
    }

    override fun onFinishInput() {
        super.onFinishInput()
        editorInfo = null
        resetOneShotState()
        if (::keyboardView.isInitialized) keyboardView.cancelActivePress()
    }

    override fun onComputeInsets(outInsets: Insets) {
        super.onComputeInsets(outInsets)
        outInsets.touchableInsets = Insets.TOUCHABLE_INSETS_VISIBLE
    }

    private fun handleKey(spec: KeySpec) {
        when (spec.id) {
            "SHIFT", "SHIFT_RIGHT" -> {
                shifted = !shifted
                updateModifierDisplay()
                return
            }
            "CAPS" -> {
                capsLocked = !capsLocked
                updateModifierDisplay()
                return
            }
            "CTRL", "CTRL_RIGHT" -> {
                controlLatched = !controlLatched
                updateModifierDisplay()
                return
            }
            "SUPER_LEFT", "SUPER_RIGHT" -> {
                superLatched = !superLatched
                updateModifierDisplay()
                return
            }
            "ALT" -> {
                altLatched = !altLatched
                updateModifierDisplay()
                return
            }
            "ALTGR" -> {
                altGrLatched = !altGrLatched
                updateModifierDisplay()
                return
            }
            "HIDE" -> {
                requestHideSelf(0)
                clearOneShotModifiers()
                return
            }
            "ENTER" -> {
                handleEnter()
                clearOneShotModifiers()
                return
            }
        }

        val inputConnection = currentInputConnection ?: return
        val metaState = currentMetaState()
        val hasShortcutModifier = controlLatched || superLatched || altLatched || altGrLatched
        val codePoint = spec.codePoint

        if (spec.keyCode != null) {
            sendKeyEvent(spec.keyCode, metaState)
        } else if (codePoint != null && hasShortcutModifier) {
            val keyCode = keyCodeFor(codePoint)
            if (keyCode != null) {
                sendKeyEvent(keyCode, metaState)
            } else {
                inputConnection.commitText(codePoint.toChar().toString(), 1)
            }
        } else if (codePoint != null) {
            inputConnection.commitText(characterFor(spec).toString(), 1)
        }

        clearOneShotModifiers()
    }

    private fun handleEnter() {
        val info = editorInfo
        val inputConnection = currentInputConnection ?: return
        val action = (info?.imeOptions ?: EditorInfo.IME_ACTION_NONE) and EditorInfo.IME_MASK_ACTION
        val isMultiline =
            info?.inputType?.and(InputType.TYPE_TEXT_FLAG_MULTI_LINE)?.let { it != 0 } ?: false
        val enterAction = action != EditorInfo.IME_ACTION_NONE &&
            action != EditorInfo.IME_ACTION_UNSPECIFIED &&
            info?.imeOptions?.and(EditorInfo.IME_FLAG_NO_ENTER_ACTION) == 0

        if (!isMultiline && enterAction &&
            !controlLatched && !superLatched && !altLatched && !altGrLatched
        ) {
            if (!inputConnection.performEditorAction(action)) {
                sendKeyEvent(KeyEvent.KEYCODE_ENTER, currentMetaState())
            }
        } else {
            sendKeyEvent(KeyEvent.KEYCODE_ENTER, currentMetaState())
        }
    }

    private fun characterFor(spec: KeySpec): Char {
        val character = requireNotNull(spec.codePoint).toChar()
        val effectiveShift = shifted xor capsLocked
        return when {
            character.isLetter() && effectiveShift -> character.uppercaseChar()
            effectiveShift && spec.shiftLabel != null -> spec.shiftLabel.single()
            else -> character
        }
    }

    private fun keyCodeFor(codePoint: Int): Int? = when (val character = codePoint.toChar().lowercaseChar()) {
        in 'a'..'z' -> KeyEvent.KEYCODE_A + (character - 'a')
        in '0'..'9' -> KeyEvent.KEYCODE_0 + (character - '0')
        '`' -> KeyEvent.KEYCODE_GRAVE
        '-' -> KeyEvent.KEYCODE_MINUS
        '=' -> KeyEvent.KEYCODE_EQUALS
        '[' -> KeyEvent.KEYCODE_LEFT_BRACKET
        ']' -> KeyEvent.KEYCODE_RIGHT_BRACKET
        '\\' -> KeyEvent.KEYCODE_BACKSLASH
        ';' -> KeyEvent.KEYCODE_SEMICOLON
        '\'' -> KeyEvent.KEYCODE_APOSTROPHE
        ',' -> KeyEvent.KEYCODE_COMMA
        '.' -> KeyEvent.KEYCODE_PERIOD
        '/' -> KeyEvent.KEYCODE_SLASH
        ' ' -> KeyEvent.KEYCODE_SPACE
        else -> null
    }

    private fun currentMetaState(): Int {
        var metaState = 0
        if (shifted || capsLocked) metaState = metaState or KeyEvent.META_SHIFT_ON
        if (capsLocked) metaState = metaState or KeyEvent.META_CAPS_LOCK_ON
        if (controlLatched) metaState = metaState or KeyEvent.META_CTRL_ON
        if (superLatched) metaState = metaState or KeyEvent.META_META_ON
        if (altLatched) metaState = metaState or KeyEvent.META_ALT_ON
        if (altGrLatched) metaState = metaState or KeyEvent.META_ALT_GR_ON
        return metaState
    }

    private fun sendKeyEvent(keyCode: Int, metaState: Int) {
        val inputConnection = currentInputConnection ?: return
        val downTime = SystemClock.uptimeMillis()
        inputConnection.sendKeyEvent(
            KeyEvent(downTime, downTime, KeyEvent.ACTION_DOWN, keyCode, 0, metaState)
        )
        inputConnection.sendKeyEvent(
            KeyEvent(
                downTime,
                SystemClock.uptimeMillis(),
                KeyEvent.ACTION_UP,
                keyCode,
                0,
                metaState
            )
        )
    }

    private fun enterLabel(info: EditorInfo): String = when (
        info.imeOptions and EditorInfo.IME_MASK_ACTION
    ) {
        EditorInfo.IME_ACTION_GO -> "Go"
        EditorInfo.IME_ACTION_SEARCH -> "Search"
        EditorInfo.IME_ACTION_SEND -> "Send"
        EditorInfo.IME_ACTION_NEXT -> "Next"
        EditorInfo.IME_ACTION_DONE -> "Done"
        EditorInfo.IME_ACTION_PREVIOUS -> "Prev"
        else -> "Enter"
    }

    private fun updateModifierDisplay() {
        if (::keyboardView.isInitialized) {
            keyboardView.setModifierState(
                shifted,
                capsLocked,
                controlLatched,
                superLatched,
                altLatched,
                altGrLatched
            )
        }
    }

    private fun clearOneShotModifiers() {
        shifted = false
        controlLatched = false
        superLatched = false
        altLatched = false
        altGrLatched = false
        updateModifierDisplay()
    }

    private fun resetOneShotState() {
        shifted = false
        capsLocked = false
        controlLatched = false
        superLatched = false
        altLatched = false
        altGrLatched = false
    }
}
import android.inputmethodservice.InputMethodService
import android.view.KeyEvent
import android.view.View

class Desktop87ImeService : InputMethodService() {
    private var shifted = false
    private var capsLocked = false
    private lateinit var keyboardView: Desktop87KeyboardView

    override fun onCreateInputView(): View {
        keyboardView = Desktop87KeyboardView(this) { spec ->
            handleKey(spec)
        }
        return keyboardView
    }

    private fun handleKey(spec: KeySpec) {
        when (spec.id) {
            "LFSH", "RTSH" -> {
                shifted = !shifted
                keyboardView.setShiftState(shifted, capsLocked)
                return
            }
            "CAPS" -> {
                capsLocked = !capsLocked
                keyboardView.setShiftState(shifted, capsLocked)
                return
            }
        }

        val inputConnection = currentInputConnection ?: return

        if (spec.keyCode != null) {
            inputConnection.sendKeyEvent(
                KeyEvent(KeyEvent.ACTION_DOWN, spec.keyCode)
            )
            inputConnection.sendKeyEvent(
                KeyEvent(KeyEvent.ACTION_UP, spec.keyCode)
            )
            if (spec.id != "BKSP" && spec.id != "RTRN") {
                shifted = false
                keyboardView.setShiftState(shifted, capsLocked)
            }
            return
        }

        val codePoint = spec.codePoint ?: return
        val character = codePoint.toChar()
        val effectiveShift = shifted xor capsLocked
        val output = when {
            character.isLetter() && effectiveShift -> character.uppercaseChar().toString()
            character.isLetter() -> character.toString()
            effectiveShift && spec.shiftLabel != null -> spec.shiftLabel
            else -> character.toString()
        }

        inputConnection.commitText(output, 1)
        shifted = false
        keyboardView.setShiftState(shifted, capsLocked)
    }
}
