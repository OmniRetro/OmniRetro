package dev.neolao.omniretro.home.grid

import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

private val FRAME = 3.dp

/** The white frame of the console or the game that has the focus. The focus ring of the app gives each one a layer, which slows the scroll down. */
internal fun Modifier.focusFrame(
    focused: Boolean,
    shape: Shape,
): Modifier {
    if (!focused) {
        return this
    }
    return border(FRAME, Color.White, shape)
}
