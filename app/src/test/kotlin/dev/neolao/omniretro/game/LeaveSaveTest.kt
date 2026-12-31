package dev.neolao.omniretro.game

import dev.neolao.omniretro.settings.SaveWrite
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LeaveSaveTest {
    private val leave = LeaveSave()

    @Test
    fun `the first claim of a leave saves and the second does not`() {
        assertTrue(leave.claim(SaveWrite.LEAVING, finishing = false))
        assertFalse(leave.claim(SaveWrite.LEAVING, finishing = false))
    }

    @Test
    fun `a claim saves again once the game is shown again`() {
        leave.claim(SaveWrite.LEAVING, finishing = false)

        leave.shown()

        assertTrue(leave.claim(SaveWrite.LEAVING, finishing = false))
        assertFalse(leave.claim(SaveWrite.LEAVING, finishing = false))
    }

    @Test
    fun `showing the game without a leave keeps the next claim saving`() {
        leave.shown()

        assertTrue(leave.claim(SaveWrite.LEAVING, finishing = false))
    }

    @Test
    fun `a game saved on closing only is saved when Android closes it, even after a leave`() {
        assertFalse(leave.claim(SaveWrite.CLOSING, finishing = false))
        assertTrue(leave.claim(SaveWrite.CLOSING, finishing = true))
        assertFalse(leave.claim(SaveWrite.CLOSING, finishing = true))
    }

    @Test
    fun `a game saved when it was left is not saved again when Android closes it`() {
        leave.claim(SaveWrite.PERIODIC, finishing = false)

        assertFalse(leave.claim(SaveWrite.PERIODIC, finishing = true))
    }

    @Test
    fun `a game the player quit is not saved again`() {
        leave.leftByPlayer()

        assertFalse(leave.claim(SaveWrite.LEAVING, finishing = true))
    }
}
