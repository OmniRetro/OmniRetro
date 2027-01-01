package dev.neolao.omniretro.home

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryNavigationTest {
    @Test
    fun `opensGameMenu accepts Y and MENU`() {
        assertTrue(opensGameMenu(KeyEvent.KEYCODE_BUTTON_Y))
        assertTrue(opensGameMenu(KeyEvent.KEYCODE_MENU))
    }

    @Test
    fun `opensGameMenu rejects A, B, X and unrelated keys`() {
        assertFalse(opensGameMenu(KeyEvent.KEYCODE_BUTTON_A))
        assertFalse(opensGameMenu(KeyEvent.KEYCODE_BUTTON_B))
        assertFalse(opensGameMenu(KeyEvent.KEYCODE_BUTTON_X))
        assertFalse(opensGameMenu(KeyEvent.KEYCODE_DPAD_CENTER))
    }

    @Test
    fun `moveOf goes back with left and on with right in a row`() {
        assertEquals(-1, moveOf(KeyEvent.KEYCODE_DPAD_LEFT, vertical = false))
        assertEquals(1, moveOf(KeyEvent.KEYCODE_DPAD_RIGHT, vertical = false))
        assertEquals(0, moveOf(KeyEvent.KEYCODE_DPAD_UP, vertical = false))
    }

    @Test
    fun `moveOf goes back with up and on with down in a column`() {
        assertEquals(-1, moveOf(KeyEvent.KEYCODE_DPAD_UP, vertical = true))
        assertEquals(1, moveOf(KeyEvent.KEYCODE_DPAD_DOWN, vertical = true))
        assertEquals(0, moveOf(KeyEvent.KEYCODE_DPAD_RIGHT, vertical = true))
    }

    @Test
    fun `switchesSettings accepts START only`() {
        assertTrue(switchesSettings(KeyEvent.KEYCODE_BUTTON_START))
        assertFalse(switchesSettings(KeyEvent.KEYCODE_BUTTON_SELECT))
        assertFalse(switchesSettings(KeyEvent.KEYCODE_MENU))
    }

    private val ok = KeyEvent.KEYCODE_DPAD_CENTER

    @Test
    fun `OkHold swallows the press and lets the release through for a short press`() {
        val hold = OkHold()
        assertEquals(OkKeyAction.Consume, hold.onKey(ok, isDown = true, repeatCount = 0))
        assertEquals(OkKeyAction.Pass, hold.onKey(ok, isDown = false, repeatCount = 0))
    }

    @Test
    fun `OkHold opens the menu at the first repeat and swallows later repeats`() {
        val hold = OkHold()
        hold.onKey(ok, isDown = true, repeatCount = 0)
        assertEquals(OkKeyAction.ConsumeAndOpenMenu, hold.onKey(ok, isDown = true, repeatCount = 1))
        assertEquals(OkKeyAction.Consume, hold.onKey(ok, isDown = true, repeatCount = 2))
    }

    @Test
    fun `OkHold swallows the release after a hold`() {
        val hold = OkHold()
        hold.onKey(ok, isDown = true, repeatCount = 0)
        hold.onKey(ok, isDown = true, repeatCount = 1)
        assertEquals(OkKeyAction.Consume, hold.onKey(ok, isDown = false, repeatCount = 0))
    }

    @Test
    fun `OkHold treats the press after a hold as a short press`() {
        val hold = OkHold()
        hold.onKey(ok, isDown = true, repeatCount = 0)
        hold.onKey(ok, isDown = true, repeatCount = 1)
        hold.onKey(ok, isDown = false, repeatCount = 0)
        assertEquals(OkKeyAction.Consume, hold.onKey(ok, isDown = true, repeatCount = 0))
        assertEquals(OkKeyAction.Pass, hold.onKey(ok, isDown = false, repeatCount = 0))
    }

    @Test
    fun `OkHold passes a release without a press`() {
        assertEquals(OkKeyAction.Pass, OkHold().onKey(ok, isDown = false, repeatCount = 0))
    }

    @Test
    fun `OkHold passes repeats of a press it did not see start`() {
        assertEquals(OkKeyAction.Pass, OkHold().onKey(ok, isDown = true, repeatCount = 3))
    }

    @Test
    fun `OkHold treats Enter and numpad Enter like the centre key`() {
        for (key in listOf(KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER)) {
            val hold = OkHold()
            hold.onKey(key, isDown = true, repeatCount = 0)
            assertEquals(OkKeyAction.ConsumeAndOpenMenu, hold.onKey(key, isDown = true, repeatCount = 1))
        }
    }

    @Test
    fun `OkHold ignores other keys and keeps a hold going`() {
        val hold = OkHold()
        hold.onKey(ok, isDown = true, repeatCount = 0)
        hold.onKey(ok, isDown = true, repeatCount = 1)
        assertEquals(OkKeyAction.Pass, hold.onKey(KeyEvent.KEYCODE_DPAD_DOWN, isDown = true, repeatCount = 1))
        assertEquals(OkKeyAction.Pass, hold.onKey(KeyEvent.KEYCODE_BUTTON_Y, isDown = false, repeatCount = 0))
        assertEquals(OkKeyAction.Consume, hold.onKey(ok, isDown = false, repeatCount = 0))
    }

    @Test
    fun `OkReleaseGuard swallows the repeats and the release of the hold that opened the menu`() {
        val guard = OkReleaseGuard()
        assertTrue(guard.swallows(ok, isDown = true, repeatCount = 4))
        assertTrue(guard.swallows(ok, isDown = false, repeatCount = 0))
    }

    @Test
    fun `OkReleaseGuard lets a fresh press through and stops swallowing`() {
        val guard = OkReleaseGuard()
        guard.swallows(ok, isDown = false, repeatCount = 0)
        assertFalse(guard.swallows(ok, isDown = true, repeatCount = 0))
        assertFalse(guard.swallows(ok, isDown = false, repeatCount = 0))
    }

    @Test
    fun `OkReleaseGuard never swallows other keys`() {
        val guard = OkReleaseGuard()
        assertFalse(guard.swallows(KeyEvent.KEYCODE_DPAD_DOWN, isDown = true, repeatCount = 0))
        assertTrue(guard.swallows(ok, isDown = false, repeatCount = 0))
    }
}
