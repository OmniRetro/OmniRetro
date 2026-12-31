package dev.neolao.omniretro.home.bedroom

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy

/** How far to scroll to show the whole of an item [size] long that starts at [offset], in a list seen from 0 to [end]: 0 when it already is. */
internal fun hiddenPart(
    offset: Int,
    size: Int,
    end: Int,
): Int {
    if (offset < 0) {
        return offset
    }
    return maxOf(offset + size - end, 0)
}

internal suspend fun ScrollableState.scroll(
    distance: Int,
    animated: Boolean,
) {
    if (animated) {
        animateScrollBy(distance.toFloat())
    } else {
        scrollBy(distance.toFloat())
    }
}
