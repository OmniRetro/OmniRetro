package dev.neolao.omniretro.touch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot

class ComboCellTest {
    private fun corners(cell: ComboCell): List<Pair<Float, Float>> {
        val half = cell.size / 2
        return listOf(
            cell.x - half to cell.y - half,
            cell.x + half to cell.y - half,
            cell.x - half to cell.y + half,
            cell.x + half to cell.y + half,
        )
    }

    @Test
    fun `every possible count gives one cell per member, its corners within 0_9 of the radius`() {
        for (count in 2..COMBO_BUTTONS.size) {
            val cells = comboCells(count)
            assertEquals(count, cells.size)
            for (cell in cells) {
                for ((x, y) in corners(cell)) {
                    assertTrue("$count members: corner at ${hypot(x, y)}", hypot(x, y) <= 0.9f + 0.0001f)
                }
            }
        }
    }

    @Test
    fun `the cells do not overlap`() {
        for (count in 2..COMBO_BUTTONS.size) {
            val cells = comboCells(count)
            for (first in cells.indices) {
                for (second in first + 1 until cells.size) {
                    val a = cells[first]
                    val b = cells[second]
                    val apart = abs(a.x - b.x) >= a.size - 0.0001f || abs(a.y - b.y) >= a.size - 0.0001f
                    assertTrue("$count members: $first and $second overlap", apart)
                }
            }
        }
    }

    @Test
    fun `the cells are as large as the circle allows`() {
        val expected =
            mapOf(
                2 to 0.805f,
                3 to 0.636f,
                4 to 0.636f,
                5 to 0.5f,
                6 to 0.5f,
                7 to 0.5f,
                8 to 0.424f,
                9 to 0.424f,
                10 to 0.424f,
            )
        for ((count, size) in expected) {
            assertEquals("$count members", size, comboCells(count).first().size, 0.001f)
        }
    }

    @Test
    fun `two members share one row, centred`() {
        val (left, right) = comboCells(2)

        assertEquals(-0.4025f, left.x, 0.001f)
        assertEquals(0.4025f, right.x, 0.001f)
        assertEquals(0f, left.y, 0f)
        assertEquals(0f, right.y, 0f)
    }

    @Test
    fun `three members are two on top and one centred below`() {
        val cells = comboCells(3)

        assertEquals(cells[0].y, cells[1].y, 0f)
        assertTrue(cells[0].x < 0f && cells[1].x > 0f)
        assertEquals(0f, cells[2].x, 0f)
        assertTrue(cells[2].y > cells[0].y)
    }

    @Test
    fun `four members are two rows of two read from left to right, top to bottom`() {
        val cells = comboCells(4)

        assertEquals(listOf(-1, 1, -1, 1), cells.map { Math.signum(it.x).toInt() })
        assertEquals(listOf(-1, -1, 1, 1), cells.map { Math.signum(it.y).toInt() })
    }

    @Test
    fun `ten members are three rows with the widest in the middle`() {
        val rows =
            comboCells(10)
                .groupBy { it.y }
                .toSortedMap()
                .values
                .map { it.size }

        assertEquals(listOf(3, 4, 3), rows)
    }

    @Test
    fun `a symbol fills 90 percent of its cell`() {
        val cell = comboCells(4).first()

        assertEquals(0.9f * cell.size / 2, cell.symbolRadius * SYMBOL_EXTENT, 0.0001f)
    }

    @Test
    fun `a single button or more than a combination can hold are refused`() {
        assertThrows(IllegalArgumentException::class.java) { comboCells(1) }
        assertThrows(IllegalArgumentException::class.java) { comboCells(COMBO_BUTTONS.size + 1) }
    }
}
