package dev.neolao.omniretro.touch

import org.junit.Assert.assertEquals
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
    fun `joy2touch plays after every real gamepad`() {
        assertTrue(playerRankOf(1, "joy2touch") > playerRankOf(16, "retrogame_joypad"))
        assertTrue(playerRankOf(1, " joy2touch ") > playerRankOf(2, null))
    }

    @Test
    fun `joy2touch is no player's gamepad when Android gives it no number`() {
        assertEquals(0, playerRankOf(0, "joy2touch"))
    }

    @Test
    fun `a real gamepad keeps its number`() {
        assertEquals(2, playerRankOf(2, "retrogame_joypad"))
        assertEquals(1, playerRankOf(1, null))
    }

    @Test
    fun `the names of the gamepads end with joy2touch, the others in their order`() {
        assertEquals(listOf("B", "A", "joy2touch"), realPadsFirst(listOf("joy2touch", "B", "A")))
        assertEquals(listOf("joy2touch"), realPadsFirst(listOf("joy2touch")))
    }

    @Test
    fun `touch controls are in use only with no gamepad on a device that is not a television`() {
        assertTrue(touchInUse(gamepadPresent = false, television = false))
        assertFalse(touchInUse(gamepadPresent = true, television = false))
        assertFalse(touchInUse(gamepadPresent = false, television = true))
        assertFalse(touchInUse(gamepadPresent = true, television = true))
    }
}
