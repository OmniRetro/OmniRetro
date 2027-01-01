package dev.neolao.omniretro.home.magazine

import org.junit.Assert.assertEquals
import org.junit.Test

class CoverTitleTest {
    // Every letter and every space is as wide as half its height.
    private fun titleOf(
        name: String,
        largest: Float,
        maxLines: Int,
    ) = coverTitleOf(name, width = 400f, largest, maxLines) { it.length * 0.5f }

    @Test
    fun `a short name takes the largest size`() {
        assertEquals(CoverTitle(listOf("NES"), 200f), titleOf("NES", 200f, 1))
    }

    @Test
    fun `a long name fills the width, a little past both edges`() {
        val title = titleOf("SUPER NINTENDO", 200f, 1)

        assertEquals(listOf("SUPER NINTENDO"), title.lines)
        assertEquals(400f, title.size * (7f - 2 * TITLE_BLEED), 0.01f)
    }

    @Test
    fun `is cut where its lines are the largest`() {
        assertEquals(listOf("GAME BOY", "ADVANCE"), titleOf("GAME BOY ADVANCE", 200f, 2).lines)
    }

    @Test
    fun `stays on one line when a second one would not make it larger`() {
        assertEquals(listOf("MEGA CD"), titleOf("MEGA CD", 100f, 2).lines)
        assertEquals(listOf("DREAMCAST"), titleOf("DREAMCAST", 200f, 2).lines)
    }

    @Test
    fun `an empty name has a size`() {
        assertEquals(CoverTitle(listOf(""), 200f), titleOf("", 200f, 2))
    }
}
