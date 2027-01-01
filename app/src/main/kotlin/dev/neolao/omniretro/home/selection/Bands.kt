package dev.neolao.omniretro.home.selection

import kotlin.math.abs

/** Where a band stands along the screen; [light] goes from 0, a band among the others, to 1, the chosen one. */
internal data class Band(
    val start: Float,
    val size: Float,
    val light: Float,
) {
    val centre: Float get() = start + size / 2
}

/** The sizes of the bands on a screen [length] long; their slant makes them reach [overhang] past both ends. */
internal data class BandSizes(
    val length: Float,
    val overhang: Float,
    val chosen: Float,
    val other: Float,
)

/**
 * [count] bands side by side, the one at [focus] wide and in the middle of the screen, or as near as the first and the last
 * band allow: they always fill the screen. Between two bands, a [focus] shares the width of the chosen one.
 */
internal fun bandsOf(
    count: Int,
    focus: Float,
    sizes: BandSizes,
): List<Band> {
    if (count == 0) {
        return emptyList()
    }
    val seen = sizes.length + 2 * sizes.overhang
    if (count == 1) {
        return listOf(Band(-sizes.overhang, seen, 1f))
    }
    // A few bands grow to fill the screen.
    val other = maxOf(sizes.other, (seen - sizes.chosen) / (count - 1))
    val held = focus.coerceIn(0f, count - 1f)
    val total = sizes.chosen + other * (count - 1)
    val middle = other * held + sizes.chosen / 2
    // Bands that just fill the screen leave no room, which rounding could make less than none.
    val last = minOf(sizes.length + sizes.overhang - total, -sizes.overhang)
    val first = (sizes.length / 2 - middle).coerceIn(last, -sizes.overhang)
    var start = first
    return List(count) { index ->
        val light = maxOf(0f, 1 - abs(index - held))
        val size = other + (sizes.chosen - other) * light
        val band = Band(start, size, light)
        start += size
        band
    }
}
