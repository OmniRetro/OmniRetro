package dev.neolao.omniretro.touch

import kotlin.math.sqrt

/** The stroke of a symbol, as a fraction of the radius it is drawn at. */
const val SYMBOL_STROKE = 0.12f

/** How far a symbol and its stroke reach from its centre, as a fraction of the radius it is drawn at. */
const val SYMBOL_EXTENT = 0.63f

/** The fill of a button that shows a symbol, at rest. */
const val SYMBOL_FILL_COLOR = 0xFF14151FL

/** The fill of the neutral buttons, and of a button that shows a symbol while it is pressed. */
const val NEUTRAL_FILL_COLOR = 0xFF3A3F5CL

/** A symbol's centreline in units of the radius it is drawn at, x to the right and y downwards from its centre. */
sealed interface SymbolShape {
    data class Open(
        val strokes: List<Segment>,
    ) : SymbolShape

    data class Closed(
        val corners: List<Point>,
    ) : SymbolShape

    data class Ring(
        val radius: Float,
    ) : SymbolShape
}

data class Segment(
    val from: Point,
    val to: Point,
)

/** The widest stroke, as a fraction of the radius, that keeps a symbol inside its cell of a combination button. */
private const val WIDEST_STROKE = 0.26f

/**
 * The width of the stroke of a symbol drawn at [radius]: [SYMBOL_STROKE] of it, or [thinnest] when that is wider and
 * [WIDEST_STROKE] allows it. [radius] and [thinnest] are in the same unit.
 */
fun symbolStroke(
    radius: Float,
    thinnest: Float,
): Float {
    val floor = minOf(thinnest, WIDEST_STROKE * radius)
    return maxOf(SYMBOL_STROKE * radius, floor)
}

private const val TRIANGLE_CIRCUMRADIUS = 0.54f
private const val TRIANGLE_CENTROID_DROP = 0.05f
private const val SQUARE_HALF = (0.82f - SYMBOL_STROKE) / 2
private const val CROSS_HALF = 0.38f

private val TRIANGLE_HALF_BASE = TRIANGLE_CIRCUMRADIUS * sqrt(3f) / 2

private val CROSS =
    SymbolShape.Open(
        listOf(
            Segment(Point(-CROSS_HALF, -CROSS_HALF), Point(CROSS_HALF, CROSS_HALF)),
            Segment(Point(CROSS_HALF, -CROSS_HALF), Point(-CROSS_HALF, CROSS_HALF)),
        ),
    )
private val SQUARE =
    SymbolShape.Closed(
        listOf(
            Point(-SQUARE_HALF, -SQUARE_HALF),
            Point(SQUARE_HALF, -SQUARE_HALF),
            Point(SQUARE_HALF, SQUARE_HALF),
            Point(-SQUARE_HALF, SQUARE_HALF),
        ),
    )
private val TRIANGLE =
    SymbolShape.Closed(
        listOf(
            Point(0f, TRIANGLE_CENTROID_DROP - TRIANGLE_CIRCUMRADIUS),
            Point(TRIANGLE_HALF_BASE, TRIANGLE_CENTROID_DROP + TRIANGLE_CIRCUMRADIUS / 2),
            Point(-TRIANGLE_HALF_BASE, TRIANGLE_CENTROID_DROP + TRIANGLE_CIRCUMRADIUS / 2),
        ),
    )

/** The four symbols the PlayStation pads draw on their face buttons, with their colour on the dark fill of the game. */
enum class PlayStationSymbol(
    val shape: SymbolShape,
    val gameColor: Long,
) {
    Cross(CROSS, 0xFF6FA8FF),
    Circle(SymbolShape.Ring(0.42f), 0xFFFF6B6B),
    Square(SQUARE, 0xFFF58FC6),
    Triangle(TRIANGLE, 0xFF3FD08A),
}
