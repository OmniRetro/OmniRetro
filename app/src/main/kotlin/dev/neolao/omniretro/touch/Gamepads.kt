package dev.neolao.omniretro.touch

/** What the gamepad rule needs to know about an input device. */
data class InputDeviceInfo(
    val sources: Int,
    val isVirtual: Boolean,
)

// InputDevice.SOURCE_GAMEPAD and InputDevice.SOURCE_JOYSTICK, kept as numbers so the rule runs without Android.
private const val SOURCE_GAMEPAD = 0x00000401
private const val SOURCE_JOYSTICK = 0x01000010

// Devices that Android lists as gamepads without being one: joy2touch, on Anbernic handhelds, turns their buttons into touches.
private val STAND_INS = setOf("joy2touch")

// Android numbers at most 32 controllers.
private const val AFTER_REAL_PADS = 100

/** True when an input [sources] mask says a gamepad or a joystick. */
fun isGamepad(sources: Int): Boolean =
    sources and SOURCE_GAMEPAD == SOURCE_GAMEPAD || sources and SOURCE_JOYSTICK == SOURCE_JOYSTICK

/** True when a physical gamepad or joystick is among [devices]; virtual devices do not count. */
fun hasGamepad(devices: List<InputDeviceInfo>): Boolean = devices.any { !it.isVirtual && isGamepad(it.sources) }

/** True when the touch controls are in use: no gamepad is present and the device is not a television, which has no touch. */
fun touchInUse(
    gamepadPresent: Boolean,
    television: Boolean,
): Boolean = !gamepadPresent && !television

/** The place of a device among the players, from the number Android gives it: a real gamepad plays before a stand-in. */
fun playerRankOf(
    controllerNumber: Int,
    deviceName: String?,
): Int {
    if (controllerNumber <= 0 || !isStandIn(deviceName)) {
        return controllerNumber
    }
    return controllerNumber + AFTER_REAL_PADS
}

/** The names of the connected gamepads, the real ones first. */
fun realPadsFirst(names: List<String>): List<String> = names.sortedBy(::isStandIn)

private fun isStandIn(deviceName: String?): Boolean = deviceName?.trim() in STAND_INS
