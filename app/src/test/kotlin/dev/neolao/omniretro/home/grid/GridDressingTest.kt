package dev.neolao.omniretro.home.grid

import dev.neolao.omniretro.library.GameGroup
import dev.neolao.omniretro.rom.KNOWN_SYSTEMS
import dev.neolao.omniretro.theme.Staging
import dev.neolao.omniretro.theme.builtInThemes
import dev.neolao.omniretro.ui.contrastRatio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val WHITE = 0xFFFFFFFF
private const val READABLE = 4.5

class GridDressingTest {
    private val theme = builtInThemes().first { it.staging == Staging.Grid }
    private val dressing = gridDressingOf(theme.dressingWith { null })

    @Test
    fun `every known system has its colour, as the groups of games`() {
        assertEquals((KNOWN_SYSTEMS + GameGroup.Recent.id + GameGroup.Favorites.id).toSet(), dressing.grounds.keys)
    }

    @Test
    fun `a system without a colour takes that of the games played last`() {
        assertEquals(dressing.grounds.getValue("recent"), dressing.groundOf(GameGroup.OfSystem("unknown")))
    }

    @Test
    fun `the names read on every colour`() {
        for ((id, color) in dressing.grounds) {
            val ratio = contrastRatio(WHITE, color)
            assertTrue("$id: $ratio", ratio >= READABLE)
        }
    }
}
