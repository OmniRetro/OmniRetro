package dev.neolao.omniretro.home.magazine

/** How far the first and the last letters of a giant title go past the page, as a share of its size. */
internal const val TITLE_BLEED = 0.035f

/** A giant title on its [lines], [size] high. */
internal data class CoverTitle(
    val lines: List<String>,
    val size: Float,
)

/**
 * [name] as large as a page [width] wide allows, up to [largest]: on one line, or cut between two words into two when [maxLines]
 * allows it and it is then larger. [widthOf] is the width of a line written one unit high.
 */
internal fun coverTitleOf(
    name: String,
    width: Float,
    largest: Float,
    maxLines: Int,
    widthOf: (String) -> Float,
): CoverTitle {
    fun fitted(lines: List<String>): CoverTitle {
        val widest = lines.maxOf(widthOf)
        return CoverTitle(lines, minOf(largest, width / maxOf(widest - 2 * TITLE_BLEED, TITLE_BLEED)))
    }
    val oneLine = fitted(listOf(name))
    if (maxLines < 2) {
        return oneLine
    }
    val words = name.split(' ')
    val cuts =
        (1 until words.size).map { cut ->
            fitted(listOf(words.take(cut).joinToString(" "), words.drop(cut).joinToString(" ")))
        }
    val best = cuts.maxByOrNull { it.size }
    if (best == null || best.size <= oneLine.size) {
        return oneLine
    }
    return best
}
