package dev.neolao.omniretro.home.selection

import dev.neolao.omniretro.library.GameGroup
import dev.neolao.omniretro.rom.KNOWN_SYSTEMS
import dev.neolao.omniretro.theme.Staging
import dev.neolao.omniretro.theme.builtInThemes
import dev.neolao.omniretro.theme.themeDir
import dev.neolao.omniretro.ui.contrastRatio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

private const val WHITE = 0xFFFFFFFF
private const val READABLE = 4.5

class SelectionDressingTest {
    private val theme = builtInThemes().first { it.staging == Staging.Selection }
    private val dressing = selectionDressingOf(theme.dressingWith { null })

    @Test
    fun `the built-in theme has the font and the words the selection screen reads`() {
        assertTrue(File("src/main/assets/${themeDir(theme.id)}/${dressing.labelFont}").exists())
        assertEquals(setOf(CHOOSE_TEXT, START_TEXT, PLAYER_TEXT), theme.texts.keys)
    }

    @Test
    fun `every known system has its band, as the groups of games`() {
        assertEquals((KNOWN_SYSTEMS + GameGroup.Recent.id + GameGroup.Favorites.id).toSet(), dressing.bands.keys)
    }

    @Test
    fun `a system without a band takes the colour of the games played last`() {
        assertEquals(dressing.bands.getValue("recent"), dressing.bandOf(GameGroup.OfSystem("unknown")))
    }

    @Test
    fun `the names read on every band`() {
        for ((id, color) in dressing.bands) {
            val ratio = contrastRatio(WHITE, color)
            assertTrue("$id: $ratio", ratio >= READABLE)
        }
    }

    @Test
    fun `the tags read in every highlight colour`() {
        for (option in theme.settings.first { it.id == "accent" }.options) {
            val accent = selectionDressingOf(theme.dressingWith { id -> option.id.takeIf { id == "accent" } }).accent
            val ratio = contrastRatio(ACCENT_INK, accent)
            assertTrue("${option.id}: $ratio", ratio >= READABLE)
        }
    }

    @Test
    fun `the lines are drawn and the videos silent until the player says otherwise`() {
        val changed = selectionDressingOf(theme.dressingWith { id -> mapOf("lines" to "off", "sound" to "on")[id] })

        assertTrue(dressing.lines)
        assertFalse(dressing.videoSound)
        assertFalse(changed.lines)
        assertTrue(changed.videoSound)
    }
}
