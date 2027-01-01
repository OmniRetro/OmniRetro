package dev.neolao.omniretro.home.selection

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BandsTest {
    private val sizes = BandSizes(length = 960f, overhang = 67f, chosen = 486f, other = 118f)

    private fun List<Band>.end() = last().start + last().size

    @Test
    fun `the chosen band is wide and in the middle, the others beside it`() {
        val bands = bandsOf(26, 12f, sizes)

        assertEquals(Band(237f, 486f, 1f), bands[12])
        assertEquals(Band(119f, 118f, 0f), bands[11])
        assertEquals(Band(723f, 118f, 0f), bands[13])
    }

    @Test
    fun `the first and the last bands fill the screen to its edges`() {
        assertEquals(-67f, bandsOf(26, 0f, sizes).first().start, 0.01f)
        assertEquals(1027f, bandsOf(26, 25f, sizes).end(), 0.01f)
    }

    @Test
    fun `between two bands, both share the width of the chosen one`() {
        val bands = bandsOf(26, 12.5f, sizes)

        assertEquals(302f, bands[12].size, 0.01f)
        assertEquals(302f, bands[13].size, 0.01f)
        assertEquals(480f, bands[13].start, 0.01f)
    }

    @Test
    fun `two or three bands grow to fill the screen`() {
        for (count in 2..3) {
            for (chosen in 0 until count) {
                val bands = bandsOf(count, chosen.toFloat(), sizes)
                assertEquals(-67f, bands.first().start, 0.01f)
                assertEquals(1027f, bands.end(), 0.01f)
            }
        }
    }

    @Test
    fun `a band alone takes the whole screen, none leaves it empty`() {
        assertEquals(listOf(Band(-67f, 1094f, 1f)), bandsOf(1, 0f, sizes))
        assertTrue(bandsOf(0, 0f, sizes).isEmpty())
    }

    @Test
    fun `a gesture past the ends holds the last band`() {
        assertEquals(bandsOf(5, 4f, sizes), bandsOf(5, 7f, sizes))
        assertEquals(bandsOf(5, 0f, sizes), bandsOf(5, -2f, sizes))
    }

    @Test
    fun `a few bands fill a screen of any size, whose sums are rounded`() {
        for (tenth in 6000..12000) {
            val length = tenth / 7f
            val rounded = BandSizes(length, length * 0.0731f, length * 0.4837f, 11.7f)
            for (count in 2..6) {
                val bands = bandsOf(count, 1f, rounded)
                assertEquals(-rounded.overhang, bands.first().start, 0.01f)
                assertEquals(length + rounded.overhang, bands.end(), 0.01f)
            }
        }
    }
}
