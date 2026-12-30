package dev.neolao.omniretro.touch

import kotlin.math.abs
import kotlin.math.hypot

/** The part of a combination button's radius its cells may use, so none reaches the rim. */
private const val USABLE_RADIUS = 0.9f

/** The part of a cell a symbol fills. */
private const val CELL_FILL = 0.9f

/** The members per row of a combination, from 2 to 10 members; rows are centred, the widest is not at an end. */
private val ROWS_BY_COUNT =
    mapOf(
        2 to listOf(2),
        3 to listOf(2, 1),
        4 to listOf(2, 2),
        5 to listOf(3, 2),
        6 to listOf(3, 3),
        7 to listOf(2, 3, 2),
        8 to listOf(3, 3, 2),
        9 to listOf(3, 3, 3),
        10 to listOf(3, 4, 3),
    )

/**
 * The square one member of a combination button takes, from the centre of the button: [x] and [y] its centre, [size] its
 * side, all as fractions of the button's radius.
 */
data class ComboCell(
    val x: Float,
    val y: Float,
    val size: Float,
) {
    /** The radius a symbol is drawn at in this cell, as a fraction of the button's radius. */
    val symbolRadius: Float get() = size * CELL_FILL / 2 / SYMBOL_EXTENT
}

/** The cells of a combination of [count] members (2 to 10), in reading order, as large as the button's circle allows. */
fun comboCells(count: Int): List<ComboCell> {
    val rows = requireNotNull(ROWS_BY_COUNT[count]) { "A combination has 2 to 10 members, not $count" }
    val size = USABLE_RADIUS / rows.indices.maxOf { farthestCorner(rows, it) }
    val cells = ArrayList<ComboCell>(count)
    for ((row, members) in rows.withIndex()) {
        val y = (row - (rows.size - 1) / 2f) * size
        for (column in 0 until members) {
            cells.add(ComboCell((column - (members - 1) / 2f) * size, y, size))
        }
    }
    return cells
}

/** The distance from the centre to the farthest corner of [row], in cell sides. */
private fun farthestCorner(
    rows: List<Int>,
    row: Int,
): Float {
    val across = rows[row] / 2f
    val down = abs(row - (rows.size - 1) / 2f) + 0.5f
    return hypot(across, down)
}
