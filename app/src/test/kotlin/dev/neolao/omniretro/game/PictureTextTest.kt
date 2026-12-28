package dev.neolao.omniretro.game

import dev.neolao.omniretro.display.DisplaySettings
import dev.neolao.omniretro.display.Filter
import dev.neolao.omniretro.display.HdQuality
import org.junit.Assert.assertEquals
import org.junit.Test

class PictureTextTest {
    private val display = DisplaySettings.DEFAULT.copy(filter = Filter.Sharp, hdMode = true, hdQuality = HdQuality.High)

    @Test
    fun `names the filter alone without HD mode`() {
        assertEquals("sharp", pictureText(display.copy(hdMode = false), hdCapable = true))
    }

    @Test
    fun `adds the HD quality in HD mode`() {
        assertEquals("sharp, HD high", pictureText(display, hdCapable = true))
    }

    @Test
    fun `leaves HD out on a device that cannot draw it`() {
        assertEquals("sharp", pictureText(display, hdCapable = false))
    }
}
