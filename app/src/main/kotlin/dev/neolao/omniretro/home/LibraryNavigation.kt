package dev.neolao.omniretro.home

import android.view.KeyEvent

/** START, which opens the settings and closes them. */
fun switchesSettings(keyCode: Int): Boolean = keyCode == KeyEvent.KEYCODE_BUTTON_START

fun opensGameMenu(keyCode: Int): Boolean = keyCode == KeyEvent.KEYCODE_BUTTON_Y || keyCode == KeyEvent.KEYCODE_MENU

/** How many places a direction moves the choice in a row, or in a column when [vertical]: one back, one on, none for another key. */
fun moveOf(
    keyCode: Int,
    vertical: Boolean,
): Int {
    var back = KeyEvent.KEYCODE_DPAD_LEFT
    var on = KeyEvent.KEYCODE_DPAD_RIGHT
    if (vertical) {
        back = KeyEvent.KEYCODE_DPAD_UP
        on = KeyEvent.KEYCODE_DPAD_DOWN
    }
    return when (keyCode) {
        back -> -1
        on -> 1
        else -> 0
    }
}

/** What to do with an OK key event on a game: let it through, swallow it, or swallow it and open the game menu. */
enum class OkKeyAction { Pass, Consume, ConsumeAndOpenMenu }

fun isOkKey(keyCode: Int): Boolean =
    keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
        keyCode == KeyEvent.KEYCODE_ENTER ||
        keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER

/**
 * Tells a short press of OK from a hold on a game. Every key-down is swallowed, so the game never shows a pressed look
 * that a hold would leave stuck; the release of a short press passes through and launches the game. The menu opens at
 * the first repeated key-down, while the key is still held; the repeats and the release after it are swallowed.
 * One instance per focusable game.
 */
class OkHold {
    private var pressed = false
    private var held = false

    fun onKey(
        keyCode: Int,
        isDown: Boolean,
        repeatCount: Int,
    ): OkKeyAction {
        if (!isOkKey(keyCode)) {
            return OkKeyAction.Pass
        }
        if (isDown) {
            return onDown(repeatCount)
        }
        return onUp()
    }

    private fun onDown(repeatCount: Int): OkKeyAction {
        if (repeatCount == 0) {
            pressed = true
            held = false
            return OkKeyAction.Consume
        }
        if (!pressed) {
            return OkKeyAction.Pass
        }
        if (held) {
            return OkKeyAction.Consume
        }
        held = true
        return OkKeyAction.ConsumeAndOpenMenu
    }

    private fun onUp(): OkKeyAction {
        val wasHeld = held
        pressed = false
        held = false
        if (wasHeld) {
            return OkKeyAction.Consume
        }
        return OkKeyAction.Pass
    }
}

/**
 * For a menu opened by a hold on OK: swallows the OK repeats and the release that still arrive from that hold, until a
 * fresh press (repeat count 0) shows the user pressed OK again.
 */
class OkReleaseGuard {
    private var swallowing = true

    fun swallows(
        keyCode: Int,
        isDown: Boolean,
        repeatCount: Int,
    ): Boolean {
        if (!isOkKey(keyCode)) {
            return false
        }
        if (isDown && repeatCount == 0) {
            swallowing = false
        }
        return swallowing
    }
}
