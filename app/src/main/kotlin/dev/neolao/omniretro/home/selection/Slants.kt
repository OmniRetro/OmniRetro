package dev.neolao.omniretro.home.selection

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import dev.neolao.omniretro.home.staging.StageScale
import dev.neolao.omniretro.ui.FitText
import kotlin.math.atan

// How far a band leans, as a share of its height; and of its width for one that lies.
internal const val LEAN = 0.249f
internal const val RISE = 0.123f

/** How far a text turns, in degrees, to follow a side that moves by [slope], a share of its length. */
internal fun tiltOf(slope: Float): Float = Math.toDegrees(atan(slope).toDouble()).toFloat()

private const val LINE_STEP = 4
private val LINE_INK = Color.Black.copy(alpha = 0.1f)
internal val TAG_INK = Color(ACCENT_INK)

/** The ground of the screens, and that of a band or a cell before its colour. */
internal val NIGHT = Color(0xFF0A0A12)
internal val UNLIT = Color(0xFF1A1A26)

/** A band standing, its top [lean] pixels on the right of its foot; its sides are straight up where [leftLeans] or [rightLeans] is off. */
internal fun standingBand(
    lean: Float,
    gap: Float = 0f,
    leftLeans: Boolean = true,
    rightLeans: Boolean = true,
): Shape =
    GenericShape { size, _ ->
        var top = 0f
        if (leftLeans) {
            top = lean
        }
        var foot = size.width
        if (rightLeans) {
            foot -= lean
        }
        moveTo(top + gap, 0f)
        lineTo(size.width - gap, 0f)
        lineTo(foot - gap, size.height)
        lineTo(gap, size.height)
        close()
    }

/** A band lying, its right end [rise] pixels higher than its left one; its edges are level where [topRises] or [footRises] is off. */
internal fun lyingBand(
    rise: Float,
    gap: Float = 0f,
    topRises: Boolean = true,
    footRises: Boolean = true,
): Shape =
    GenericShape { size, _ ->
        var top = 0f
        if (topRises) {
            top = rise
        }
        var foot = size.height
        if (footRises) {
            foot -= rise
        }
        moveTo(0f, top + gap)
        lineTo(size.width, gap)
        lineTo(size.width, foot - gap)
        lineTo(0f, size.height - gap)
        close()
    }

/** The lines of an arcade screen over the element, when [on]. */
internal fun Modifier.screenLines(
    on: Boolean,
    stage: StageScale,
): Modifier {
    if (!on) {
        return this
    }
    return drawWithCache {
        val step = stage.dp(LINE_STEP).toPx()
        val lines =
            Brush.linearGradient(
                0f to LINE_INK,
                0.5f to LINE_INK,
                0.5f to Color.Transparent,
                1f to Color.Transparent,
                start = Offset.Zero,
                end = Offset(0f, step),
                tileMode = TileMode.Repeated,
            )
        onDrawWithContent {
            drawContent()
            drawRect(lines)
        }
    }
}

/** Turns the element to be read from bottom to top. */
internal fun Modifier.upwards(): Modifier =
    layout { measurable, constraints ->
        val placeable =
            measurable.measure(
                Constraints(maxWidth = constraints.maxHeight, maxHeight = constraints.maxWidth),
            )
        layout(placeable.height, placeable.width) {
            placeable.placeWithLayer(
                (placeable.height - placeable.width) / 2,
                (placeable.width - placeable.height) / 2,
            ) { rotationZ = -90f }
        }
    }

/** [text] on a slanted tag in the colour of the choice. */
@Composable
internal fun SlantedTag(
    text: String,
    size: Int,
    lean: Dp,
    style: SelectionStyle,
    stage: StageScale,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .leaning(lean, Color(style.dressing.accent))
            .padding(horizontal = lean + stage.dp(6), vertical = stage.dp(3)),
    ) { FitText(text, style = style.title(stage.sp(size), TAG_INK)) }
}

private fun Modifier.leaning(
    lean: Dp,
    color: Color,
): Modifier =
    drawWithCache {
        val outline = standingBand(lean.toPx()).createOutline(size, layoutDirection, this)
        onDrawBehind { drawOutline(outline, color) }
    }
