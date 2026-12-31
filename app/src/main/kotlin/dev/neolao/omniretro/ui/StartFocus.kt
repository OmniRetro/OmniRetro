package dev.neolao.omniretro.ui

import androidx.compose.foundation.focusGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager

/**
 * Puts the focus on the first focusable inside this element once it is laid out, when it appears and each time [key]
 * changes (content that loads later); only while [enabled]. Clickable elements cannot take focus while
 * the window is in touch mode, so a touch user sees no focus ring; a remote or a gamepad key leaves touch mode.
 */
@Composable
fun Modifier.startFocus(
    key: Any? = Unit,
    enabled: Boolean = true,
): Modifier = focusRequester(rememberStartFocus(key, enabled)).focusGroup()

/** Keeps the focus of a gamepad in this element at the end of a row: only up and down leave it. */
@OptIn(ExperimentalComposeUiApi::class)
fun Modifier.focusLeavesUpOrDown(): Modifier =
    focusProperties {
        exit = { direction ->
            if (direction == FocusDirection.Left || direction == FocusDirection.Right) {
                FocusRequester.Cancel
            } else {
                FocusRequester.Default
            }
        }
    }

/**
 * Sends the focus that comes into this element to what [target] gives, rather than to its first focusable;
 * [FocusRequester.Default] leaves it there. The requester given must be on the screen.
 */
@OptIn(ExperimentalComposeUiApi::class)
fun Modifier.focusEntersAt(target: () -> FocusRequester): Modifier =
    focusProperties { enter = { target() } }.focusGroup()

/**
 * A requester that takes the focus once, when it appears and each time [key] changes, only while [enabled]. The element
 * of a lazy list needs it from outside the list: scrolled off and back, it would take the focus again.
 */
@Composable
fun rememberStartFocus(
    key: Any? = Unit,
    enabled: Boolean = true,
): FocusRequester {
    val requester = remember { FocusRequester() }
    LaunchedEffect(key, enabled) {
        if (!enabled) {
            return@LaunchedEffect
        }
        // Lazy lists compose their items while they are measured: wait for the first frame before asking.
        withFrameNanos {}
        requester.requestFocus()
    }
    return requester
}

/**
 * Focuses what [target] gives when it appears, and at the first key pressed after a touch: Android would focus the first
 * button of the screen. [FocusRequester.Default] leaves the focus where it is.
 */
@Composable
fun FocusForKeys(target: () -> FocusRequester) {
    val inputMode = LocalInputModeManager.current.inputMode
    LaunchedEffect(inputMode) {
        if (inputMode != InputMode.Keyboard) {
            return@LaunchedEffect
        }
        // Lazy lists compose their items while they are measured: wait for the first frame before asking.
        withFrameNanos {}
        val requester = target()
        if (requester != FocusRequester.Default) {
            requester.requestFocus()
        }
    }
}
