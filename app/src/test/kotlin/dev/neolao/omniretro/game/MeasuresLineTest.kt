package dev.neolao.omniretro.game

import org.junit.Assert.assertEquals
import org.junit.Test

class MeasuresLineTest {
    @Test
    fun `the parts are joined by a dot with the recording first`() {
        assertEquals("● Recording · Vulkan · 60 fps", measuresLine("● Recording", "Vulkan", "60 fps"))
    }

    @Test
    fun `a missing part leaves no gap`() {
        assertEquals("Vulkan · 60 fps", measuresLine(null, "Vulkan", "60 fps"))
        assertEquals("● Recording · 60 fps", measuresLine("● Recording", null, "60 fps"))
        assertEquals("● Recording", measuresLine("● Recording", null, null))
    }

    @Test
    fun `the graphics API shows only with a speed`() {
        assertEquals("", measuresLine(null, "Vulkan", null))
        assertEquals("● Recording", measuresLine("● Recording", "Vulkan", null))
    }

    @Test
    fun `no part gives an empty line`() {
        assertEquals("", measuresLine(null, null, null))
    }
}
