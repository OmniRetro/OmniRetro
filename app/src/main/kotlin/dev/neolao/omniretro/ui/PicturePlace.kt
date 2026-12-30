package dev.neolao.omniretro.ui

import androidx.compose.foundation.layout.offset
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import dev.neolao.omniretro.display.DisplaySettings
import dev.neolao.omniretro.display.PictureRect
import dev.neolao.omniretro.display.SlotDp
import dev.neolao.omniretro.display.pictureSlot
import dev.neolao.omniretro.touch.ContentSize
import dev.neolao.omniretro.touch.Rect
import dev.neolao.omniretro.touch.TouchPlacement

/** This picture in dp on a screen of [density] pixels per dp. */
fun PictureRect.inDp(density: Float): Rect =
    Rect(left / density, top / density, (left + width) / density, (top + height) / density)

fun Rect.asSlot(): SlotDp = SlotDp(left, top, width, height)

/** Where the picture goes in [content] beside the controls of [placement]; the whole of it when the controls are not shown. */
fun pictureSlotOf(
    touchShown: Boolean,
    placement: TouchPlacement,
    content: ContentSize,
    display: DisplaySettings,
): SlotDp =
    pictureSlot(
        touchShown,
        placement.picture.asSlot(),
        content.width,
        content.height,
        placement.landscape,
        display,
    )

/** The view is exactly the picture, in whole pixels. */
fun pictureModifier(rect: PictureRect): Modifier =
    Modifier.offset { IntOffset(rect.left, rect.top) }.layout { measurable, _ ->
        val placeable = measurable.measure(Constraints.fixed(rect.width, rect.height))
        layout(rect.width, rect.height) { placeable.place(0, 0) }
    }
