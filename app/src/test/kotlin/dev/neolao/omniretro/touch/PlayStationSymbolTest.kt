package dev.neolao.omniretro.touch

import dev.neolao.omniretro.ui.contrastRatio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

/** The radius, in dp, of a face button on the smallest screen scale at 50 %, and on the largest at 200 %. */
private const val SMALLEST_RADIUS_DP = AB_DIAMETER / 2 * LOWEST_SCALE * MIN_RELATIVE_SIZE
private const val LARGEST_RADIUS_DP = AB_DIAMETER / 2 * MAX_SCALE * MAX_RELATIVE_SIZE

class PlayStationSymbolTest {
    private val tolerance = 0.0005f

    private fun assertPoint(
        x: Float,
        y: Float,
        point: Point,
    ) {
        assertEquals(x, point.x, tolerance)
        assertEquals(y, point.y, tolerance)
    }

    @Test
    fun `the stroke is 12 percent of the radius`() {
        assertEquals(0.12f, SYMBOL_STROKE, 0f)
    }

    @Test
    fun `the cross is two diagonals reaching 0_38 radius along each axis`() {
        val shape = PlayStationSymbol.Cross.shape as SymbolShape.Open

        assertEquals(2, shape.strokes.size)
        assertPoint(-0.38f, -0.38f, shape.strokes[0].from)
        assertPoint(0.38f, 0.38f, shape.strokes[0].to)
        assertPoint(0.38f, -0.38f, shape.strokes[1].from)
        assertPoint(-0.38f, 0.38f, shape.strokes[1].to)
    }

    @Test
    fun `the circle has a centreline radius of 0_42`() {
        assertEquals(SymbolShape.Ring(0.42f), PlayStationSymbol.Circle.shape)
    }

    @Test
    fun `the square is 0_82 wide outside, so its centreline is 0_70`() {
        val shape = PlayStationSymbol.Square.shape as SymbolShape.Closed

        assertEquals(4, shape.corners.size)
        assertPoint(-0.35f, -0.35f, shape.corners[0])
        assertPoint(0.35f, -0.35f, shape.corners[1])
        assertPoint(0.35f, 0.35f, shape.corners[2])
        assertPoint(-0.35f, 0.35f, shape.corners[3])
    }

    @Test
    fun `the triangle is equilateral with its apex up and its centroid 0_05 below the centre`() {
        val shape = PlayStationSymbol.Triangle.shape as SymbolShape.Closed

        assertEquals(3, shape.corners.size)
        assertPoint(0f, -0.49f, shape.corners[0])
        assertPoint(0.4677f, 0.32f, shape.corners[1])
        assertPoint(-0.4677f, 0.32f, shape.corners[2])
        assertEquals(0.05f, shape.corners.sumOf { it.y.toDouble() }.toFloat() / 3, tolerance)
    }

    @Test
    fun `every symbol with its stroke stays within its extent of the radius and fills most of it`() {
        for (symbol in PlayStationSymbol.entries) {
            val reach = reachOf(symbol.shape) + SYMBOL_STROKE / 2
            assertTrue("$symbol reaches $reach", reach <= SYMBOL_EXTENT)
            assertTrue("$symbol reaches only $reach", reach >= 0.7f * SYMBOL_EXTENT)
        }
    }

    @Test
    fun `a symbol stays inside its button from the smallest to the largest size`() {
        for (radius in listOf(SMALLEST_RADIUS_DP, AB_DIAMETER / 2, LARGEST_RADIUS_DP)) {
            for (symbol in PlayStationSymbol.entries) {
                val reach = reachOf(symbol.shape) * radius + symbolStroke(radius, 1.5f) / 2
                assertTrue("$symbol reaches $reach of $radius", reach < radius)
            }
        }
    }

    @Test
    fun `a symbol stays inside its cell in a combination of any size`() {
        for (buttonRadius in listOf(SMALLEST_RADIUS_DP, AB_DIAMETER / 2, LARGEST_RADIUS_DP)) {
            for (count in 2..COMBO_BUTTONS.size) {
                val cell = comboCells(count).first()
                val radius = cell.symbolRadius * buttonRadius
                for (symbol in PlayStationSymbol.entries) {
                    val reach = reachOf(symbol.shape) * radius + symbolStroke(radius, 1.5f) / 2
                    val half = cell.size * buttonRadius / 2
                    assertTrue("$symbol of $count reaches $reach of $half", reach <= half + tolerance)
                }
            }
        }
    }

    @Test
    fun `the stroke is proportional, and no thinner than asked until the symbol is tiny`() {
        assertEquals(12f, symbolStroke(100f, 1.5f), tolerance)
        assertEquals(1.5f, symbolStroke(10f, 1.5f), tolerance)
        assertEquals(0.52f, symbolStroke(2f, 1.5f), tolerance)
    }

    private fun reachOf(shape: SymbolShape): Float =
        when (shape) {
            is SymbolShape.Open -> shape.strokes.flatMap { listOf(it.from, it.to) }.maxOf { hypot(it.x, it.y) }
            is SymbolShape.Closed -> shape.corners.maxOf { hypot(it.x, it.y) }
            is SymbolShape.Ring -> shape.radius
        }

    @Test
    fun `the in-game colours are the four given`() {
        assertEquals(
            listOf(0xFF6FA8FFL, 0xFFFF6B6BL, 0xFFF58FC6L, 0xFF3FD08AL),
            listOf(
                PlayStationSymbol.Cross,
                PlayStationSymbol.Circle,
                PlayStationSymbol.Square,
                PlayStationSymbol.Triangle,
            ).map { it.gameColor },
        )
    }

    @Test
    fun `every in-game colour reads on both fills`() {
        assertEquals(0xFF14151FL, SYMBOL_FILL_COLOR)
        assertEquals(0xFF3A3F5CL, NEUTRAL_FILL_COLOR)
        for (symbol in PlayStationSymbol.entries) {
            for (fill in listOf(SYMBOL_FILL_COLOR, NEUTRAL_FILL_COLOR)) {
                val ratio = contrastRatio(symbol.gameColor, fill)
                assertTrue("$symbol on ${fill.toString(16)} is $ratio", ratio >= 3.0)
            }
        }
    }
}
