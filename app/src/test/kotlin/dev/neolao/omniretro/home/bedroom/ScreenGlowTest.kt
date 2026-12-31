package dev.neolao.omniretro.home.bedroom

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScreenGlowTest {
    @Test
    fun `throws the mean colour of the picture`() {
        val pixels = intArrayOf(0xFFFF0000.toInt(), 0xFF0000FF.toInt())

        assertEquals(0xFF7F007F, glowOf(pixels))
    }

    @Test
    fun `throws an opaque light whatever the picture lets through`() =
        assertEquals(0xFF102030, glowOf(intArrayOf(0x00102030)))

    @Test
    fun `throws no light without a picture`() = assertNull(glowOf(IntArray(0)))
}
