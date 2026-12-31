package dev.neolao.omniretro.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SavedPictureTest {
    @Test
    fun `a picture of a game is read as it is`() {
        assertEquals(1, pictureReduction(240, 160))
        assertEquals(1, pictureReduction(2048, 1536))
    }

    @Test
    fun `a larger picture is reduced until its longest side fits`() {
        assertEquals(2, pictureReduction(2424, 1080))
        assertEquals(4, pictureReduction(1, 6000))
        assertEquals(4, pictureReduction(8192, 8192))
    }

    @Test
    fun `a picture no screen can have, or no picture, is not read`() {
        assertNull(pictureReduction(8193, 1))
        assertNull(pictureReduction(1, 1_000_000_000))
        assertNull(pictureReduction(-1, -1))
        assertNull(pictureReduction(0, 10))
    }
}
