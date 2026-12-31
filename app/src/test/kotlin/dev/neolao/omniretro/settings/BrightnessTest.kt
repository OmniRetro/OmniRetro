package dev.neolao.omniretro.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BrightnessTest {
    @Test
    fun `reads a missing value as automatic`() {
        assertEquals(Brightness.AUTOMATIC, brightnessOf(null))
    }

    @Test
    fun `reads an unknown value as automatic`() {
        assertEquals(Brightness.AUTOMATIC, brightnessOf("sepia"))
    }

    @Test
    fun `reads back each stored id`() {
        for (choice in Brightness.entries) {
            assertEquals(choice, brightnessOf(choice.id))
        }
    }

    @Test
    fun `stores each choice under its name`() {
        assertEquals("light", Brightness.LIGHT.id)
        assertEquals("dark", Brightness.DARK.id)
        assertEquals("automatic", Brightness.AUTOMATIC.id)
    }

    @Test
    fun `light stays light when the phone is dark`() {
        assertFalse(isDark(Brightness.LIGHT, systemIsDark = true))
    }

    @Test
    fun `dark stays dark when the phone is light`() {
        assertTrue(isDark(Brightness.DARK, systemIsDark = false))
    }

    @Test
    fun `automatic follows the phone`() {
        assertTrue(isDark(Brightness.AUTOMATIC, systemIsDark = true))
        assertFalse(isDark(Brightness.AUTOMATIC, systemIsDark = false))
    }
}
