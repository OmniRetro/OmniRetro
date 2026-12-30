package dev.neolao.omniretro.companion

import dev.neolao.omniretro.touch.Rect

private const val MIN_WIDTH = 110f
private const val MIN_HEIGHT = 150f
private const val CONTROLS_GAP = 4f

/** What the picture keeps of the width in landscape. */
private const val PICTURE_SHARE = 0.66f

/** What it keeps of the room between the two columns of controls, when the companion goes there. */
private const val SHARED_PICTURE = 0.6f

/** The part of the height that is enough for a companion above the controls. */
private const val ENOUGH_HEIGHT = 0.42f

/** Where the picture and the companion go in landscape. */
class CompanionPlaces(
    val picture: Rect,
    val companion: Rect,
)

/** In portrait: under the [picture], down to the first control, or behind the controls to keep a height one can read. Null without room. */
fun companionUnder(
    content: Rect,
    picture: Rect,
    controls: List<Rect>,
): Rect? {
    val controlsBelow = controls.filter { it.bottom > picture.bottom }
    var bottom = content.height
    if (controlsBelow.isNotEmpty()) {
        bottom = controlsBelow.minOf { it.top } - CONTROLS_GAP
    }
    bottom = maxOf(bottom, picture.bottom + MIN_HEIGHT)
    return readable(Rect(0f, picture.bottom, content.width, bottom), content)
}

/**
 * In landscape: on the right, down to the first control there; when that leaves too little height (a console with shoulder
 * buttons), between the two columns of controls, which the picture shares. Null without room.
 */
fun companionBesidePicture(
    content: Rect,
    controls: List<Rect>,
): CompanionPlaces? {
    val split = content.width * PICTURE_SHARE
    val controlsRight = controls.filter { it.right > split }
    var bottom = content.height
    if (controlsRight.isNotEmpty()) {
        bottom = controlsRight.minOf { it.top } - CONTROLS_GAP
    }
    if (bottom >= content.height * ENOUGH_HEIGHT) {
        val companion = readable(Rect(split, 0f, content.width, bottom), content)
        return companion?.let { CompanionPlaces(Rect(0f, 0f, split, content.height), it) }
    }
    val (leftColumn, rightColumn) = controls.partition { it.center.x < content.width / 2 }
    val start = (leftColumn.maxOfOrNull { it.right } ?: 0f) + CONTROLS_GAP
    val end = (rightColumn.minOfOrNull { it.left } ?: content.width) - CONTROLS_GAP
    val pictureEnd = start + (end - start) * SHARED_PICTURE
    val companion = readable(Rect(pictureEnd + CONTROLS_GAP, 0f, end, content.height), content)
    return companion?.let { CompanionPlaces(Rect(start, 0f, pictureEnd, content.height), it) }
}

private fun readable(
    place: Rect,
    content: Rect,
): Rect? {
    if (place.width < MIN_WIDTH || place.height < MIN_HEIGHT || place.bottom > content.height) {
        return null
    }
    return place
}

/** Whether one of [controls] is over [place], which then goes behind them. */
fun isCovered(
    place: Rect,
    controls: List<Rect>,
): Boolean =
    controls.any {
        it.left < place.right && place.left < it.right && it.top < place.bottom && place.top < it.bottom
    }
