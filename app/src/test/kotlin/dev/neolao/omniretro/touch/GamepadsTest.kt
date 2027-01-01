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
    fun `a physical gamepad is a gamepad, a virtual one or a keyboard is not`() {
        assertTrue(isPad(InputDeviceInfo(0x401, false, "Pad"), chosenPad = null))
        assertFalse(isPad(InputDeviceInfo(0x401, true, "Pad"), chosenPad = null))
        assertFalse(isPad(InputDeviceInfo(0x101, false, "Keys"), chosenPad = null))
    }

    @Test
    fun `the chosen device is a gamepad whatever it says it is`() {
        assertTrue(isPad(InputDeviceInfo(0x101, false, " Keys "), chosenPad = "Keys"))
        assertTrue(isPad(InputDeviceInfo(0x101, true, "Virtual"), chosenPad = "Virtual"))
        assertFalse(isPad(InputDeviceInfo(0x101, false, null), chosenPad = "Keys"))
    }

    @Test
    fun `every key of the chosen device is a gamepad key, the volume excepted`() {
        assertTrue(isPadKey(96, 0x101, "Keys", chosenPad = "Keys"))
        assertTrue(isPadKey(29, 0x101, "Keys", chosenPad = "Keys"))
        for (volume in listOf(24, 25, 164)) {
            assertFalse(isPadKey(volume, 0x101, "Keys", chosenPad = "Keys"))
        }
    }

    @Test
    fun `without a choice only a gamepad source gives gamepad keys`() {
        assertTrue(isPadKey(96, 0x401, null, chosenPad = null))
        assertFalse(isPadKey(96, 0x101, "Keys", chosenPad = null))
        assertTrue(isPadKey(96, 0x401, "Other", chosenPad = "Keys"))
        assertFalse(isPadKey(96, 0x101, "Other", chosenPad = "Keys"))
    }

    @Test
    fun `a keyboard and a gamepad have buttons, a touchscreen has none`() {
        assertTrue(hasButtons(0x101))
        assertTrue(hasButtons(0x01000010))
        assertFalse(hasButtons(0x1002))
    }

    @Test
    fun `the chosen device plays first, then the real gamepads by number, then joy2touch`() {
        val chosen = playerRankOf(16, "Keys", chosenPad = "Keys")
        val first = playerRankOf(1, "retrogame_joypad", chosenPad = "Keys")
        val second = playerRankOf(16, null, chosenPad = "Keys")
        val standIn = playerRankOf(1, " joy2touch ", chosenPad = "Keys")
        assertEquals(listOf(chosen, first, second, standIn), listOf(standIn, second, first, chosen).sorted())
    }

    @Test
    fun `the chosen device plays even when Android gives it no number`() {
        assertTrue(playerRankOf(0, "Keys", chosenPad = "Keys") > 0)
        assertEquals(0, playerRankOf(0, "Keys", chosenPad = null))
        assertEquals(0, playerRankOf(0, "joy2touch", chosenPad = null))
    }

    @Test
    fun `joy2touch chosen by the player plays first`() {
        assertTrue(playerRankOf(1, "joy2touch", "joy2touch") < playerRankOf(1, "Pad", "joy2touch"))
    }

    @Test
    fun `the gamepads are proposed from the chosen one to joy2touch`() {
        assertEquals(listOf("A", "B", "joy2touch"), padsInOrder(listOf("joy2touch", "B", "A"), chosenPad = "A"))
        assertEquals(listOf("B", "A", "joy2touch"), padsInOrder(listOf("joy2touch", "B", "A"), chosenPad = null))
    }

    @Test
    fun `touch controls are in use only with no gamepad on a device that is not a television`() {
        assertTrue(touchInUse(gamepadPresent = false, television = false))
        assertFalse(touchInUse(gamepadPresent = true, television = false))
        assertFalse(touchInUse(gamepadPresent = false, television = true))
        assertFalse(touchInUse(gamepadPresent = true, television = true))
    }
}
