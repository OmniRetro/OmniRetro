package dev.neolao.omniretro.home.staging

import org.junit.Assert.assertEquals
import org.junit.Test

class UncoverTest {
    @Test
    fun `leaves an item that is whole on the screen where it is`() {
        assertEquals(0, hiddenPart(offset = 0, size = 100, end = 300))
        assertEquals(0, hiddenPart(offset = 200, size = 100, end = 300))
    }

    @Test
    fun `scrolls back to an item cut at the top and on to one cut at the bottom`() {
        assertEquals(-40, hiddenPart(offset = -40, size = 100, end = 300))
        assertEquals(30, hiddenPart(offset = 230, size = 100, end = 300))
    }
}
