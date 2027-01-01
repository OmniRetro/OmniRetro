package dev.neolao.omniretro.touch

import android.view.KeyEvent
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// Android values: SOURCE_GAMEPAD 0x401, SOURCE_JOYSTICK 0x01000010, SOURCE_KEYBOARD 0x101, SOURCE_TOUCHSCREEN 0x1002.
class GamepadsTest {
    @Test
    fun `gamepad and joystick sources are gamepads`() {
        assertTrue(isGamepad(0x401))
        assertTrue(isGamepad(0x01000010))
        assertTrue(isGamepad(0x01000411))
    }

    @Test
    fun `keyboard, touchscreen and no source are not gamepads`() {
        assertFalse(isGamepad(0x101))
        assertFalse(isGamepad(0x1002))
        assertFalse(isGamepad(0))
    }

    @Test
    fun `a key that says keyboard is one of the gamepad that sent it`() {
        val joystick = InputDeviceInfo(0x01000111, false)

        assertTrue(isGamepadKey(0x101, joystick, KeyEvent.KEYCODE_A))
        assertTrue(isGamepadKey(0x101, joystick, KeyEvent.KEYCODE_BUTTON_A))
    }

    @Test
    fun `the volume keys of a gamepad that says keyboard stay the system's`() {
        val joystick = InputDeviceInfo(0x01000111, false)

        assertFalse(isGamepadKey(0x101, joystick, KeyEvent.KEYCODE_VOLUME_UP))
        assertFalse(isGamepadKey(0x101, joystick, KeyEvent.KEYCODE_VOLUME_DOWN))
        assertFalse(isGamepadKey(0x101, joystick, KeyEvent.KEYCODE_VOLUME_MUTE))
    }

    @Test
    fun `a key that says gamepad is one whatever the device`() {
        assertTrue(isGamepadKey(0x401, null, KeyEvent.KEYCODE_BUTTON_A))
        assertTrue(isGamepadKey(0x401, InputDeviceInfo(0x401, true), KeyEvent.KEYCODE_BUTTON_A))
    }

    @Test
    fun `a key of a keyboard, of a virtual device or of no device is not one of a gamepad`() {
        assertFalse(isGamepadKey(0x101, InputDeviceInfo(0x101, false), KeyEvent.KEYCODE_A))
        assertFalse(isGamepadKey(0x101, InputDeviceInfo(0x01000111, true), KeyEvent.KEYCODE_A))
        assertFalse(isGamepadKey(0x101, null, KeyEvent.KEYCODE_A))
    }

    @Test
    fun `a physical gamepad among other devices means a gamepad is present`() {
        val devices = listOf(InputDeviceInfo(0x101, false), InputDeviceInfo(0x401, false))

        assertTrue(hasGamepad(devices))
    }

    @Test
    fun `a virtual gamepad is ignored`() {
        assertFalse(hasGamepad(listOf(InputDeviceInfo(0x401, true))))
    }

    @Test
    fun `keyboard only or no device means no gamepad`() {
        assertFalse(hasGamepad(listOf(InputDeviceInfo(0x101, false), InputDeviceInfo(0x1002, false))))
        assertFalse(hasGamepad(emptyList()))
    }

    @Test
    fun `touch controls are in use only with no gamepad on a device that is not a television`() {
        assertTrue(touchInUse(gamepadPresent = false, television = false))
        assertFalse(touchInUse(gamepadPresent = true, television = false))
        assertFalse(touchInUse(gamepadPresent = false, television = true))
        assertFalse(touchInUse(gamepadPresent = true, television = true))
    }
}
