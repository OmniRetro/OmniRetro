package dev.neolao.omniretro.touch

import android.view.KeyEvent

/** What the gamepad rule needs to know about an input device. */
data class InputDeviceInfo(
    val sources: Int,
    val isVirtual: Boolean,
)

// InputDevice.SOURCE_GAMEPAD and InputDevice.SOURCE_JOYSTICK, kept as numbers so the rule runs without Android.
private const val SOURCE_GAMEPAD = 0x00000401
private const val SOURCE_JOYSTICK = 0x01000010

private val VOLUME_KEYS =
    setOf(KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_VOLUME_MUTE)

/** True when an input [sources] mask says a gamepad or a joystick. */
fun isGamepad(sources: Int): Boolean =
    sources and SOURCE_GAMEPAD == SOURCE_GAMEPAD || sources and SOURCE_JOYSTICK == SOURCE_JOYSTICK

/** True when [device] is a physical gamepad or joystick; virtual devices do not count. */
fun isPhysicalGamepad(device: InputDeviceInfo): Boolean = !device.isVirtual && isGamepad(device.sources)

/** True when a physical gamepad or joystick is among [devices]. */
fun hasGamepad(devices: List<InputDeviceInfo>): Boolean = devices.any(::isPhysicalGamepad)

/**
 * True when the key [keyCode] of [device] is one of a gamepad. Some built-in gamepads send theirs with the [source] of a
 * keyboard: the device then tells, but for the volume keys, which stay the system's.
 */
fun isGamepadKey(
    source: Int,
    device: InputDeviceInfo?,
    keyCode: Int,
): Boolean {
    if (isGamepad(source)) {
        return true
    }
    return device != null && isPhysicalGamepad(device) && keyCode !in VOLUME_KEYS
}

/** True when the touch controls are in use: no gamepad is present and the device is not a television, which has no touch. */
fun touchInUse(
    gamepadPresent: Boolean,
    television: Boolean,
): Boolean = !gamepadPresent && !television

/** True when this key is one of a gamepad. */
fun KeyEvent.isGamepadKey(): Boolean {
    val sender = device?.let { InputDeviceInfo(it.sources, it.isVirtual) }
    return isGamepadKey(source, sender, keyCode)
}
