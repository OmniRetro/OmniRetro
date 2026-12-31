package dev.neolao.omniretro.home.bedroom

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.sqrt

private const val GRAIN_PERIOD = 16f

// Along the grain, a little off the horizontal.
private const val GRAIN_X = 0.035f
private const val STRIPE_STEP = 46f
private const val STRIPE_WIDTH = 2f
private const val STRIPE_ALPHA = 0.16f
private const val GLOW_SHARE = 0.45f
private const val HALO_FRAMES = 8
private const val HALO_STEP = 2.5f
private const val DARKENED = 0.5f
private val NIGHT = Color(0xFF0C0A14)
private val SQUARE_ROOT_OF_TWO = sqrt(2f)

/** Keeps what the element draws as a picture: gradients over the whole screen are too slow to draw again at each step of an animation. */
fun Modifier.drawnOnce(): Modifier = graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)

/** Boards of wood lit from above, with their grain. */
fun Modifier.wood(
    dressing: BedroomDressing,
    room: RoomScale,
): Modifier =
    drawWithCache {
        val period = room.dp(GRAIN_PERIOD).toPx()
        val wood = Color(dressing.wood)
        val dark = Color(dressing.woodDark)
        val light = Color(dressing.woodLight)
        val grain =
            Brush.linearGradient(
                0f to wood,
                0.31f to wood,
                0.32f to dark,
                0.56f to dark,
                0.57f to light,
                1f to light,
                start = Offset.Zero,
                end = Offset(period * GRAIN_X, period),
                tileMode = TileMode.Repeated,
            )
        val lighting =
            Brush.verticalGradient(
                0f to Color.White.copy(alpha = 0.16f),
                0.08f to Color.Transparent,
                1f to Color.Black.copy(alpha = 0.42f),
            )
        onDrawBehind {
            drawRect(grain)
            drawRect(lighting)
        }
    }

/** The edge of the board the television stands on, over the front of the furniture in its shade. */
fun Modifier.furniture(
    dressing: BedroomDressing,
    room: RoomScale,
    edge: Dp,
): Modifier =
    wood(dressing, room).drawBehind {
        val top = edge.toPx()
        drawRect(Color.Black.copy(alpha = DARKENED), Offset(0f, top), Size(size.width, size.height - top))
        val shade = room.dp(40).toPx()
        drawRect(
            Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.75f), Color.Transparent), top, top + shade),
            Offset(0f, top),
            Size(size.width, shade),
        )
    }

/** A compartment of the shelf, in the shade of the board above it. */
fun Modifier.compartment(
    dressing: BedroomDressing,
    room: RoomScale,
): Modifier =
    drawBehind {
        drawRect(Brush.verticalGradient(listOf(Color(dressing.woodDeep), Color(dressing.woodBack))))
        innerShade(room.dp(34).toPx(), 0.75f)
        drawRect(Color.Black, style = Stroke(1.dp.toPx()))
    }

/** The dark hollow the games stand in. */
fun Modifier.hollow(room: RoomScale): Modifier =
    drawBehind {
        drawRect(HOLLOW)
        innerShade(room.dp(30).toPx(), 1f)
    }

private val HOLLOW = Color(0xFF0C0705)

/** The shade the edges of a hollow throw inside it, deepest under the top one. */
private fun DrawScope.innerShade(
    reach: Float,
    alpha: Float,
) {
    val shade = Color.Black.copy(alpha = alpha)
    val side = Color.Black.copy(alpha = alpha * 0.6f)
    drawRect(Brush.verticalGradient(listOf(shade, Color.Transparent), 0f, reach))
    drawRect(Brush.horizontalGradient(listOf(side, Color.Transparent), 0f, reach * 0.6f))
    drawRect(Brush.horizontalGradient(listOf(Color.Transparent, side), size.width - reach * 0.6f, size.width))
}

/** The light of a lamp above a compartment, and its halo around it. */
fun Modifier.lamp(
    dressing: BedroomDressing,
    room: RoomScale,
): Modifier =
    drawBehind {
        val lamp = Color(dressing.lamp)
        // Fainter and fainter away from the edge: each frame adds to the ones it holds.
        for (frame in 1..HALO_FRAMES) {
            val out = room.dp(HALO_STEP * frame).toPx()
            drawRoundRect(
                lamp.copy(alpha = 0.05f),
                Offset(-out, -out),
                Size(size.width + out * 2, size.height + out * 2),
                CornerRadius(out),
            )
        }
        ellipse(
            Offset(size.width / 2, 0f),
            Size(size.width / 2, size.height) * SQUARE_ROOT_OF_TWO,
            0f to lerp(lamp, Color.White, 0.6f),
            0.45f to lerp(lamp, Color(dressing.wood), 0.55f),
            1f to Color(dressing.woodBack),
        )
    }

/**
 * The wall behind the television, striped, in the light the [glow] of its screen throws around [centre] (as shares of the size).
 * The light is read while drawing, so that a change of it only redraws.
 */
fun Modifier.wallpaper(
    dressing: BedroomDressing,
    room: RoomScale,
    centre: Offset,
    glow: () -> Color,
): Modifier =
    drawBehind {
        val light = lerp(Color(dressing.wallLight), glow().copy(alpha = 1f), GLOW_SHARE * glow().alpha)
        val at = Offset(size.width * centre.x, size.height * centre.y)
        val reach = Size(maxOf(at.x, size.width - at.x), maxOf(at.y, size.height - at.y)) * SQUARE_ROOT_OF_TWO
        ellipse(at, reach, 0f to light, 0.38f to Color(dressing.wall), 0.78f to NIGHT, 1f to NIGHT)
        val step = room.dp(STRIPE_STEP + STRIPE_WIDTH).toPx()
        var x = 0f
        while (x < size.width) {
            drawRect(
                Color.White.copy(alpha = STRIPE_ALPHA),
                Offset(x, 0f),
                Size(room.dp(STRIPE_WIDTH).toPx(), size.height),
            )
            x += step
        }
    }

/** Fills the element with a gradient that spreads as an ellipse from [centre], as far as [reach] each way. */
internal fun DrawScope.ellipse(
    centre: Offset,
    reach: Size,
    vararg stops: Pair<Float, Color>,
) {
    if (reach.width <= 0f || reach.height <= 0f) {
        return
    }
    val stretch = reach.height / reach.width
    val brush = Brush.radialGradient(*stops, center = centre, radius = reach.width)
    withTransform({
        clipRect()
        scale(1f, stretch, centre)
    }) {
        val top = centre.y - centre.y / stretch
        drawRect(brush, Offset(0f, top), Size(size.width, size.height / stretch))
    }
}
