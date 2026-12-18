package com.enoogo.tapstamp.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController

@Composable
internal fun rememberInputFocus(): InputFocus {
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    return remember(focus, keyboard) { InputFocus(focus, keyboard) }
}

internal class InputFocus(private val focus: FocusManager, private val keyboard: SoftwareKeyboardController?) {
    private var fieldPressed = false

    fun dismiss() {
        focus.clearFocus()
        keyboard?.hide()
    }

    // Observe the same press before and after children without consuming taps or scrolls.
    val container = Modifier.pointerInput(this) {
        awaitPointerEventScope {
            while (true) {
                if (awaitPointerEvent(PointerEventPass.Initial).type != PointerEventType.Press) continue
                fieldPressed = false
                awaitPointerEvent(PointerEventPass.Final)
                if (!fieldPressed) dismiss()
            }
        }
    }
    val field = Modifier.pointerInput(this) {
        awaitPointerEventScope {
            while (true) {
                if (awaitPointerEvent(PointerEventPass.Initial).type == PointerEventType.Press) fieldPressed = true
            }
        }
    }
}
