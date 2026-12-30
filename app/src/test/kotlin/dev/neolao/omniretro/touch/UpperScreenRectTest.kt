package dev.neolao.omniretro.touch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UpperScreenRectTest {
    @Test
    fun `stacked screens leave the strip above the lower screen`() {
        val picture = Rect(0f, 0f, 200f, 300f)
        assertEquals(Rect(0f, 0f, 200f, 150f), upperScreenRect(picture, Rect(0f, 150f, 200f, 300f)))
    }

    @Test
    fun `swapped stacked screens leave the strip below the lower screen`() {
        val picture = Rect(0f, 0f, 200f, 300f)
        assertEquals(Rect(0f, 150f, 200f, 300f), upperScreenRect(picture, Rect(0f, 0f, 200f, 150f)))
    }

    @Test
    fun `a gap between stacked screens stays out of the upper screen only through the lower one`() {
        val picture = Rect(0f, 0f, 200f, 300f)
        assertEquals(Rect(0f, 0f, 200f, 200f), upperScreenRect(picture, Rect(0f, 200f, 200f, 300f)))
    }

    @Test
    fun `side by side screens leave the strip beside the lower screen`() {
        val picture = Rect(10f, 20f, 410f, 220f)
        assertEquals(Rect(10f, 20f, 210f, 220f), upperScreenRect(picture, Rect(210f, 20f, 410f, 220f)))
        assertEquals(Rect(210f, 20f, 410f, 220f), upperScreenRect(picture, Rect(10f, 20f, 210f, 220f)))
    }

    @Test
    fun `a small lower screen in a corner leaves the largest of the strips around it`() {
        val picture = Rect(0f, 0f, 300f, 200f)
        assertEquals(Rect(0f, 0f, 200f, 200f), upperScreenRect(picture, Rect(200f, 100f, 300f, 200f)))
    }

    @Test
    fun `a lower screen filling the picture leaves no upper screen`() {
        val picture = Rect(5f, 6f, 105f, 206f)
        assertNull(upperScreenRect(picture, picture))
    }

    @Test
    fun `without a lower screen the upper one is the whole picture`() {
        val picture = Rect(5f, 6f, 105f, 206f)
        assertEquals(picture, upperScreenRect(picture, null))
    }
}
