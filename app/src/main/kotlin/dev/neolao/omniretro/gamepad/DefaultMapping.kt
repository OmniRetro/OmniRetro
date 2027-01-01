package dev.neolao.omniretro.gamepad

import android.view.KeyEvent
import dev.neolao.omniretro.touch.PadButton
import dev.neolao.omniretro.touch.padIdsOf
import dev.neolao.omniretro.touch.padOf

/**
 * The console's game buttons in drawing order, without the directions: those are never remapped. A console with two
 * pads (the WonderSwan held either way) holds every button either pad uses, the core giving each its meaning.
 */
fun gameButtonsOf(system: String): List<PadButton> =
    padIdsOf(system)
        .flatMap { padOf(it).orEmpty() }
        .flatMap { it.buttons }
        .filter { keyCodeOf(it) != null }
        .distinct()

private val GENERAL_BUTTONS =
    listOf(
        PadButton.A,
        PadButton.B,
        PadButton.X,
        PadButton.Y,
        PadButton.L,
        PadButton.R,
        PadButton.L2,
        PadButton.R2,
        PadButton.Select,
        PadButton.Start,
    )

/**
 * The general table of a pad never edited: each button on the key at its place, Pause on Back, the pause combination on Select
 * with Start, and the shortcuts as the global settings give them (null for none).
 */
fun generalMapping(
    fastForward: Int?,
    rewind: Int?,
    dsScreen: Int?,
): PadMapping {
    val inputs = linkedMapOf<Role, Int?>()
    for (button in GENERAL_BUTTONS) {
        inputs[Role.Game(button)] = keyCodeOf(button)?.let(::keyAtSamePlace)
    }
    inputs[Role.Pause] = KeyEvent.KEYCODE_BACK
    inputs[Role.FastForward] = fastForward
    inputs[Role.Rewind] = rewind
    inputs[Role.DsScreen] = dsScreen
    return PadMapping(inputs, KeyEvent.KEYCODE_BUTTON_SELECT to KeyEvent.KEYCODE_BUTTON_START, isGeneral = true)
}

/**
 * What a pad does on a console it was never edited for: what its [general] table says, for the buttons and the
 * shortcuts the console has. A shortcut on a key the console uses as a game input, or on the key of Pause, is none;
 * rewind exists only for a console that [rewinds] and is none while it is off ([rewindEnabled]); when it is on it takes
 * the key it shares with fast forward, and fast forward takes the key the screen switch shares with it. The screen role
 * exists only when the console [hasTwoScreens].
 */
fun defaultMapping(
    system: String,
    general: PadMapping,
    rewindEnabled: Boolean,
    rewinds: Boolean,
    hasTwoScreens: Boolean,
): PadMapping {
    val inputs = linkedMapOf<Role, Int?>()
    for (button in gameButtonsOf(system)) {
        val role = Role.Game(button)
        inputs[role] = general.inputs[role]
    }
    inputs[Role.Pause] = general.inputs[Role.Pause]
    val usedKeys = inputs.values.filterNotNull().toSet()

    val rewindKey = shortcutKey(general, Role.Rewind, usedKeys).takeIf { rewinds && rewindEnabled }
    var fastForwardKey = shortcutKey(general, Role.FastForward, usedKeys)
    if (rewindKey != null && rewindKey == fastForwardKey) {
        fastForwardKey = null
    }
    inputs[Role.FastForward] = fastForwardKey
    if (rewinds) {
        inputs[Role.Rewind] = rewindKey
    }
    if (hasTwoScreens) {
        var screenKey = shortcutKey(general, Role.DsScreen, usedKeys)
        if (screenKey != null && screenKey == fastForwardKey) {
            screenKey = null
        }
        inputs[Role.DsScreen] = screenKey
    }
    return PadMapping(inputs, general.pauseChord)
}

private fun shortcutKey(
    general: PadMapping,
    shortcut: Role,
    usedKeys: Set<Int>,
): Int? {
    val key = general.inputs[shortcut]
    if (key in usedKeys) {
        return null
    }
    return key
}
