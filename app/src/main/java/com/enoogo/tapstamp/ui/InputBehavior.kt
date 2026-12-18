package com.enoogo.tapstamp.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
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

@Composable
internal fun CollapsingInput(visible: Boolean, content: @Composable () -> Unit) {
    // Material 3 emphasized decelerate on entry, emphasized accelerate on exit.
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(
            expandFrom = Alignment.Top,
            animationSpec = tween(300, easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)),
        ) + fadeIn(tween(150)),
        exit = shrinkVertically(
            shrinkTowards = Alignment.Top,
            animationSpec = tween(200, easing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)),
        ) + fadeOut(tween(100)),
    ) { content() }
}
