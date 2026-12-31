package dev.neolao.omniretro.home.bedroom

import org.junit.Assert.assertEquals
import org.junit.Test

class RoomScaleTest {
    @Test
    fun `follows the height in landscape and the width in portrait`() {
        assertEquals(RoomScale(1f), roomScaleOf(960f, 540f))
        assertEquals(RoomScale(0.75f), roomScaleOf(900f, 405f))
        assertEquals(RoomScale(0.75f), roomScaleOf(360f, 800f))
    }

    @Test
    fun `shrinks on a squarer screen, where the room would not fit`() {
        assertEquals(RoomScale(0.8f), roomScaleOf(720f, 700f))
        assertEquals(RoomScale(0.8f), roomScaleOf(700f, 800f))
    }

    @Test
    fun `a row holds the number of compartments nearest to its width, never none`() {
        assertEquals(4, columnsOf(910f, 217f, 14f))
        assertEquals(1, columnsOf(50f, 217f, 14f))
    }
}
