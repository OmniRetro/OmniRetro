package dev.neolao.omniretro.home.staging

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints

/**
 * [text] in the first of [sizes], largest first, that shows it whole on [maxLines] at most and in the height given, no word cut; when none does,
 * in the last one on a line more, with an ellipsis if it is still too long. [styleOf] gives the style of a size.
 */
@Composable
internal fun LargestText(
    text: String,
    sizes: List<Int>,
    maxLines: Int,
    styleOf: (Int) -> TextStyle,
    modifier: Modifier,
) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier) {
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val styles = sizes.map(styleOf)
        // One word on each line.
        val words = text.replace(' ', '\n')
        val fitting =
            remember(text, styles, width, height) {
                styles.firstOrNull { style ->
                    val widestWord = measurer.measure(words, style, softWrap = false).size.width
                    val whole =
                        measurer.measure(
                            text,
                            style,
                            maxLines = maxLines,
                            constraints = Constraints(maxWidth = width, maxHeight = height),
                        )
                    widestWord <= width && !whole.hasVisualOverflow
                }
            }
        if (fitting != null) {
            Text(text, maxLines = maxLines, style = fitting)
        } else {
            Text(text, maxLines = maxLines + 1, overflow = TextOverflow.Ellipsis, style = styles.last())
        }
    }
}
