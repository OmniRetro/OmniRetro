package dev.neolao.omniretro.home.bedroom

import android.graphics.Matrix
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import coil.compose.AsyncImage
import kotlin.math.hypot

private const val CORNERS = 4

/**
 * The console on [photo], the image at [address], [width] wide, turned so that its screens are level, with their middle at [centreX] and [centreY]
 * of the element. [content] is laid out as one picture, both screens high when it is [stacked], and shown on the screens.
 */
@Composable
fun Handheld(
    photo: HandheldPhoto,
    address: String,
    stacked: Boolean,
    width: Dp,
    centreX: Dp,
    centreY: Dp,
    content: @Composable () -> Unit,
) {
    val height = width * photo.height / photo.width
    val centre = photo.centre
    Box(
        Modifier
            .wrapContentSize(Alignment.TopStart, unbounded = true)
            .offset(centreX - width * centre.x, centreY - height * centre.y)
            .requiredSize(width, height)
            .graphicsLayer {
                rotationZ = -photo.tilt
                transformOrigin = TransformOrigin(centre.x, centre.y)
            },
    ) {
        AsyncImage(address, contentDescription = null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
        val screen = photo.screens.first()
        val screenWidth = lengthOf(screen.topLeft, screen.topRight, width, height)
        val screenHeight = lengthOf(screen.topLeft, screen.bottomLeft, width, height)
        var pictureHeight = screenHeight
        if (stacked) {
            pictureHeight = screenHeight * 2
        }
        Box(
            Modifier
                .size(screenWidth, pictureHeight)
                .onScreens(photo, stacked, width, height),
        ) { content() }
    }
}

private fun lengthOf(
    from: Corner,
    to: Corner,
    width: Dp,
    height: Dp,
): Dp = Dp(hypot((to.x - from.x) * width.value, (to.y - from.y) * height.value))

/** Draws the element on the screens of the [photo], [width] by [height], seen at the angle of the console. */
private fun Modifier.onScreens(
    photo: HandheldPhoto,
    stacked: Boolean,
    width: Dp,
    height: Dp,
): Modifier =
    drawWithContent {
        val photoSize = Size(width.toPx(), height.toPx())
        val parts = partsOf(size, photo, stacked)
        for ((index, screen) in photo.screens.withIndex()) {
            val part = parts.getOrNull(index)
            val source = part ?: Rect(Offset.Zero, size)
            drawIntoCanvas { canvas ->
                canvas.save()
                canvas.nativeCanvas.concat(matrixOf(source, screen, photoSize))
                clipRect(source.left, source.top, source.right, source.bottom) {
                    drawRect(Color.Black, source.topLeft, source.size)
                    if (part != null) {
                        this@drawWithContent.drawContent()
                    }
                    drawRect(shineOf(source), source.topLeft, source.size)
                }
                canvas.restore()
            }
        }
    }

/** The part of a picture of [size] each screen shows, from top to bottom; a screen without one is dark. */
private fun partsOf(
    size: Size,
    photo: HandheldPhoto,
    stacked: Boolean,
): List<Rect> {
    if (!stacked) {
        return listOf(Rect(Offset.Zero, size))
    }
    val half = size.height / 2
    val side = size.width * (1 - photo.lowerWidth) / 2
    return listOf(Rect(0f, 0f, size.width, half), Rect(side, half, size.width - side, size.height))
}

private fun shineOf(screen: Rect): Brush =
    Brush.linearGradient(
        0f to Color.White.copy(alpha = 0.2f),
        0.32f to Color.White.copy(alpha = 0.06f),
        0.33f to Color.Transparent,
        start = screen.topLeft,
        end = screen.bottomRight,
    )

/** What takes [source] to the corners of the [screen] on a photo of [photoSize]. */
private fun matrixOf(
    source: Rect,
    screen: ScreenCorners,
    photoSize: Size,
): Matrix {
    val from =
        listOf(
            source.topLeft,
            source.topRight,
            source.bottomRight,
            source.bottomLeft,
        ).flatMap { listOf(it.x, it.y) }
    val to = screen.all.flatMap { listOf(it.x * photoSize.width, it.y * photoSize.height) }
    val matrix = Matrix()
    matrix.setPolyToPoly(from.toFloatArray(), 0, to.toFloatArray(), 0, CORNERS)
    return matrix
}
