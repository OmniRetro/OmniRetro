package dev.neolao.omniretro.trial

import android.widget.FrameLayout
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import dev.neolao.omniretro.display.SlotDp
import dev.neolao.omniretro.touch.Rect

private const val MIN_HEIGHT_DP = 110f
private const val CONTROLS_GAP_DP = 4f

/** What the picture takes of the width in landscape. */
private const val PICTURE_SHARE = 0.66f
private const val SHARED_PICTURE = 0.6f

/** The part of the height that is enough for a panel above the controls. */
private const val ENOUGH_HEIGHT = 0.45f

/**
 * In landscape the panel stands on the right, down to the first control there; when that leaves too little (a console with
 * shoulder buttons), the picture and the panel share the room between the two columns of controls.
 */
fun besidePicture(
    content: Rect,
    controls: List<Rect>,
): Pair<SlotDp, Rect> {
    val left = content.width * PICTURE_SHARE
    val firstControl = controls.filter { it.right > left }.minOfOrNull { it.top } ?: content.height
    if (firstControl >= content.height * ENOUGH_HEIGHT) {
        return SlotDp(0f, 0f, left, content.height) to Rect(left, 0f, content.width, firstControl - CONTROLS_GAP_DP)
    }
    val middle = content.width / 2
    val start = controls.filter { it.center.x < middle }.maxOfOrNull { it.right } ?: 0f
    val end = controls.filter { it.center.x >= middle }.minOfOrNull { it.left } ?: content.width
    val room = end - start - 2 * CONTROLS_GAP_DP
    val slot = SlotDp(start + CONTROLS_GAP_DP, 0f, room * SHARED_PICTURE, content.height)
    return slot to Rect(slot.left + slot.width + CONTROLS_GAP_DP, 0f, end - CONTROLS_GAP_DP, content.height)
}

/** In portrait the panel goes under the picture, down to the first control; at least [MIN_HEIGHT_DP], behind the controls then. */
fun underPicture(
    content: Rect,
    picture: Rect,
    controls: List<Rect>,
): Rect {
    val controlsBelow = controls.filter { it.top >= picture.bottom - 1 }
    val firstControl = (controlsBelow.minOfOrNull { it.top } ?: content.height) - CONTROLS_GAP_DP
    val bottom = maxOf(firstControl, picture.bottom + MIN_HEIGHT_DP)
    return Rect(0f, picture.bottom, content.width, minOf(bottom, content.height))
}

fun overlaps(
    first: Rect,
    second: Rect,
): Boolean =
    first.left < second.right && second.left < first.right && first.top < second.bottom && second.top < first.bottom

@Composable
fun PanelArea(
    panel: PanelView,
    place: Rect,
) {
    AndroidView(
        // A WebView alone draws its background over the whole window.
        factory = { context ->
            FrameLayout(context).apply {
                (panel.web.parent as? FrameLayout)?.removeView(panel.web)
                addView(
                    panel.web,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT,
                    ),
                )
            }
        },
        modifier =
            Modifier
                .offset(place.left.dp, place.top.dp)
                .size(place.width.dp, place.height.dp)
                .clipToBounds(),
        onRelease = { it.removeAllViews() },
    )
}
