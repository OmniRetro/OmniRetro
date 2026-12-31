package dev.neolao.omniretro.home.bedroom

import dev.neolao.omniretro.theme.Staging
import dev.neolao.omniretro.theme.builtInThemes
import dev.neolao.omniretro.theme.themeDir
import dev.neolao.omniretro.ui.contrastRatio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BedroomDressingTest {
    private val theme = builtInThemes().first { it.staging == Staging.Bedroom }

    @Test
    fun `reads the default dressing of the built-in theme`() {
        val dressing = bedroomDressingOf(theme.dressingWith { null })

        assertEquals(0xFF6B3F22, dressing.wood)
        assertTrue(dressing.scanlines)
    }

    @Test
    fun `the built-in theme has the fonts and the words the bedroom reads`() {
        val dressing = bedroomDressingOf(theme.dressingWith { null })

        for (font in listOf(dressing.labelFont, dressing.screenFont)) {
            assertTrue(font, File("src/main/assets/${themeDir(theme.id)}/$font").exists())
        }
        assertEquals(setOf(OPEN_TEXT, PLAY_TEXT), theme.texts.keys)
    }

    @Test
    fun `turns the old television effect off`() {
        val dressing = bedroomDressingOf(theme.dressingWith { id -> "off".takeIf { id == "screen" } })

        assertFalse(dressing.scanlines)
    }

    @Test
    fun `the texts read on every wood and every wallpaper`() {
        for (setting in theme.settings) {
            for (option in setting.options) {
                val dressing = bedroomDressingOf(theme.dressingWith { id -> option.id.takeIf { id == setting.id } })
                for (ground in listOf(dressing.wood, dressing.woodLight, dressing.woodDark, dressing.wall)) {
                    val ratio = contrastRatio(theme.palette.text, ground)
                    assertTrue("${option.id}: $ratio", ratio >= 4.5)
                }
            }
        }
    }
}
