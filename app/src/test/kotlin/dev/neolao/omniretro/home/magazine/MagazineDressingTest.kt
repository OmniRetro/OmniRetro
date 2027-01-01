package dev.neolao.omniretro.home.magazine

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

private const val READABLE = 4.5

// Titles and drawings are far larger than a text.
private const val READABLE_LARGE = 3.0

class MagazineDressingTest {
    private val theme = builtInThemes().first { it.staging == Staging.Magazine }
    private val dressing = magazineDressingOf(theme.dressingWith { null })

    private fun assertContrast(
        name: String,
        ink: Long,
        ground: Long,
        least: Double,
    ) {
        val ratio = contrastRatio(ink, ground)
        assertTrue("$name: $ratio", ratio >= least)
    }

    @Test
    fun `the built-in theme has the font and the words the magazine reads`() {
        assertTrue(File("src/main/assets/${themeDir(theme.id)}/${dressing.labelFont}").exists())
        assertEquals(setOf(OPEN_TEXT, PLAY_TEXT, TAGLINE_TEXT, CONTENTS_TEXT), theme.texts.keys)
    }

    @Test
    fun `every known system has its cover, as the groups of games`() {
        assertEquals((KNOWN_SYSTEMS + GameGroup.Recent.id + GameGroup.Favorites.id).toSet(), dressing.covers.keys)
    }

    @Test
    fun `a system without a cover takes the one of the games played last`() {
        assertEquals(dressing.covers.getValue("recent"), dressing.coverOf(GameGroup.OfSystem("unknown")))
    }

    @Test
    fun `every cover can be read`() {
        for ((id, cover) in dressing.covers) {
            assertContrast("$id title", cover.title, cover.ground, READABLE_LARGE)
            assertContrast("$id text", cover.ink, cover.ground, READABLE)
            assertContrast("$id sticker", inkOn(cover.sticker), cover.sticker, READABLE)
        }
    }

    @Test
    fun `the contents read on every paper`() {
        for (option in theme.settings.first { it.id == "paper" }.options) {
            val printed = magazineDressingOf(theme.dressingWith { id -> option.id.takeIf { id == "paper" } })
            assertContrast("${option.id} title", printed.paperInk, printed.paper, READABLE)
            assertContrast("${option.id} state", printed.paperMuted, printed.paper, READABLE)
            assertContrast("${option.id} number", printed.number, printed.paper, READABLE)
        }
        assertContrast("marker", dressing.markerInk, dressing.marker, READABLE)
        assertContrast("marker number", dressing.markerNumber, dressing.marker, READABLE_LARGE)
    }

    @Test
    fun `the dots are printed and the videos silent until the player says otherwise`() {
        val changed =
            magazineDressingOf(
                theme.dressingWith { id ->
                    mapOf("halftone" to "off", "sound" to "on")[id]
                },
            )

        assertTrue(dressing.halftone)
        assertFalse(dressing.videoSound)
        assertFalse(changed.halftone)
        assertTrue(changed.videoSound)
    }

    @Test
    fun `writes in black on a light ground and in white on a dark one`() {
        assertEquals(0xFF141414, inkOn(0xFFFFD400))
        assertEquals(0xFFFFFFFF, inkOn(0xFF0B57D0))
    }
}
