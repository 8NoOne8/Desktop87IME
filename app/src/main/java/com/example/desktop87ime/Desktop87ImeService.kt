package com.example.desktop87ime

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
