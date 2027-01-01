package dev.neolao.omniretro.touch

import android.view.KeyEvent

/** What the gamepad rule needs to know about an input device. */
data class InputDeviceInfo(
    val sources: Int,
    val isVirtual: Boolean,
    val name: String?,
)

// Values of InputDevice, kept as numbers so the rules run without Android.
private const val SOURCE_GAMEPAD = 0x00000401
private const val SOURCE_JOYSTICK = 0x01000010
private const val SOURCE_CLASS_BUTTON = 0x00000001

// Devices that Android lists as gamepads without being one: joy2touch, on Anbernic handhelds, turns their buttons into touches.
private val STAND_INS = setOf("joy2touch")

// Android numbers at most 32 controllers: a device of one rank group plays before every device of the next.
private const val RANK_GROUP = 100

private val VOLUME_KEYS = setOf(KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_VOLUME_MUTE)

/** True when an input [sources] mask says a gamepad or a joystick. */
fun isGamepad(sources: Int): Boolean =
    sources and SOURCE_GAMEPAD == SOURCE_GAMEPAD || sources and SOURCE_JOYSTICK == SOURCE_JOYSTICK

/** True when an input [sources] mask says keys of any kind: a gamepad, a remote or a keyboard. */
fun hasButtons(sources: Int): Boolean = isGamepad(sources) || sources and SOURCE_CLASS_BUTTON != 0

/** True when [deviceName] is the device the player chose as the gamepad, [chosenPad], null for none. */
fun isChosenPad(
    deviceName: String?,
    chosenPad: String?,
): Boolean = chosenPad != null && deviceName?.trim() == chosenPad

/**
 * True when [device] is a gamepad: a physical gamepad or joystick, or the device the player chose ([chosenPad]),
 * whatever it says it is.
 */
fun isPad(
    device: InputDeviceInfo,
    chosenPad: String?,
): Boolean = isChosenPad(device.name, chosenPad) || (!device.isVirtual && isGamepad(device.sources))

/** True for a key that sets the sound of the device, never a button of a gamepad. */
fun isVolumeKey(keyCode: Int): Boolean = keyCode in VOLUME_KEYS

/** True when a key is one of a gamepad: of a gamepad source, or of the chosen device. The volume keys always set the sound. */
fun isPadKey(
    keyCode: Int,
    source: Int,
    deviceName: String?,
    chosenPad: String?,
): Boolean = !isVolumeKey(keyCode) && (isGamepad(source) || isChosenPad(deviceName, chosenPad))

/** True when the touch controls are in use: no gamepad is present and the device is not a television, which has no touch. */
fun touchInUse(
    gamepadPresent: Boolean,
    television: Boolean,
): Boolean = !gamepadPresent && !television

/**
 * The place of a device among the players, from the number Android gives it; 0 for a device that is no player's gamepad.
 * The chosen device plays first, even when Android gives it no number, and a stand-in plays after the real gamepads.
 */
fun playerRankOf(
    controllerNumber: Int,
    deviceName: String?,
    chosenPad: String?,
): Int {
    if (isChosenPad(deviceName, chosenPad)) {
        return controllerNumber + 1
    }
    if (controllerNumber <= 0) {
        return 0
    }
    if (isStandIn(deviceName)) {
        return controllerNumber + 2 * RANK_GROUP
    }
    return controllerNumber + RANK_GROUP
}

/** The names of the connected gamepads in the order they are proposed: the chosen one, the real ones, then the stand-ins. */
fun padsInOrder(
    names: List<String>,
    chosenPad: String?,
): List<String> = names.sortedWith(compareBy({ it != chosenPad }, ::isStandIn))

private fun isStandIn(deviceName: String?): Boolean = deviceName?.trim() in STAND_INS
