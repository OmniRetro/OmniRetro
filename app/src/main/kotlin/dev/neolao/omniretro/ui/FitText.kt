package dev.neolao.omniretro.ui

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

private const val SHRINK_FACTOR = 0.9f
private const val MIN_FIT_SIZE = 8f

/** The smallest font size in sp at [fontScale]: a large system font never cuts a text that fits at the normal one. */
fun minFitSize(fontScale: Float): Float = MIN_FIT_SIZE / maxOf(fontScale, 1f)

/** The next smaller font size in sp after [size], or null when it is already at [min]. */
fun smallerFontSize(
    size: Float,
    min: Float,
): Float? {
    if (size <= min) {
        return null
    }
    return maxOf(size * SHRINK_FACTOR, min)
}

/** A one-line text that shrinks step by step until the whole text fits its width, down to a minimum size. */
@Composable
fun FitText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
) {
    val min = minFitSize(LocalDensity.current.fontScale)
    var size by remember(text, style.fontSize) { mutableStateOf(style.fontSize) }
    Text(
        text,
        modifier,
        style = style.copy(fontSize = size),
        maxLines = 1,
        softWrap = false,
        onTextLayout = { layout ->
            val current = size
            if (layout.hasVisualOverflow && current != TextUnit.Unspecified) {
                smallerFontSize(current.value, min)?.let { size = it.sp }
            }
        },
    )
}
