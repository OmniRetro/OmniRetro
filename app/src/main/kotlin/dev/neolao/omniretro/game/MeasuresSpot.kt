package dev.neolao.omniretro.game

import dev.neolao.omniretro.touch.Rect

/**
 * Where a line [width] by [height] goes over [picture]: the first free place of the top row, left, centre then right,
 * then of each row below down to the bottom of the picture. A place must lie inside [content] and clear of [obstacles];
 * null when there is none.
 */
fun measuresSpot(
    width: Float,
    height: Float,
    picture: Rect,
    content: Rect,
    obstacles: List<Rect>,
): Rect? {
    val lefts = listOf(picture.left, picture.center.x - width / 2, picture.right - width)
    var top = picture.top
    while (top + height <= picture.bottom) {
        for (left in lefts) {
            val spot = Rect(left, top, left + width, top + height)
            if (isInside(spot, content) && obstacles.none { overlap(spot, it) }) {
                return spot
            }
        }
        top += height
    }
    return null
}

private fun isInside(
    spot: Rect,
    area: Rect,
): Boolean = spot.left >= area.left && spot.right <= area.right && spot.top >= area.top && spot.bottom <= area.bottom

private fun overlap(
    first: Rect,
    second: Rect,
): Boolean =
    first.left < second.right && second.left < first.right && first.top < second.bottom && second.top < first.bottom
