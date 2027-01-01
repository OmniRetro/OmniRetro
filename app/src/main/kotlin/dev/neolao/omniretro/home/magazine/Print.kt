package dev.neolao.omniretro.home.magazine

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isUnspecified
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import dev.neolao.omniretro.home.staging.StageScale
import java.text.Normalizer
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin
import coil.size.Size as ImageSize

private const val DOT_STEP = 13
private const val DOT_SIZE = 5.2f

// The dots fade along this direction, gone after this share of the page.
private const val DOT_DIRECTION = 0.44f
private const val DOT_REACH = 0.62f

private const val OUTLINE = 5
private const val OUTLINE_STEPS = 16

// The room around a cut out picture for its outline and its shadow, in widths of the outline.
private const val CUT_MARGIN = 3
private val MARK = Regex("""\p{M}""")
private val HARD_SHADOW = Color.Black.copy(alpha = 0.32f)
private val TAPE = Color(0xD1FFEC96)

// The height of a capital and the space between two lines, as shares of the size of the title font.
private const val CAPITAL = 0.87f
private const val ACCENT = 0.17f
private const val TITLE_LINE = 0.97f
private const val TITLE_SPACING = -0.019f
private const val MEASURED_AT = 100f

/** A page printed in [colors], with the dots of the printing when [halftone]. */
internal fun Modifier.printed(
    colors: CoverColors,
    halftone: Boolean,
    stage: StageScale,
): Modifier =
    drawWithCache {
        val step = stage.dp(DOT_STEP).toPx()
        val direction = Offset(cos(DOT_DIRECTION), sin(DOT_DIRECTION))
        val reach = (size.width * direction.x + size.height * direction.y) * DOT_REACH
        val fading =
            Brush.linearGradient(
                listOf(Color(colors.dots), Color(colors.dots).copy(alpha = 0f)),
                Offset.Zero,
                direction * reach,
            )
        val dots = mutableListOf<Offset>()
        if (halftone) {
            for (row in 0..(size.height / step).toInt()) {
                for (column in 0..(size.width / step).toInt()) {
                    val dot = Offset((column + 0.5f) * step, (row + 0.5f) * step)
                    if (dot.x * direction.x + dot.y * direction.y < reach) {
                        dots += dot
                    }
                }
            }
        }
        onDrawBehind {
            drawRect(Color(colors.ground))
            drawPoints(dots, PointMode.Points, fading, stage.dp(DOT_SIZE).toPx(), StrokeCap.Round)
        }
    }

/** The giant [name] of a page from edge to edge, its capitals at the top of the element, which is as high as its lines. */
@Composable
internal fun GiantTitle(
    name: String,
    width: Dp,
    largest: Dp,
    maxLines: Int,
    color: Color,
    style: MagazineStyle,
) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val measured = style.title(with(density) { MEASURED_AT.toSp() }, color)
    var first = CAPITAL
    if (hasAccent(name)) {
        first += ACCENT
    }
    // An accent takes its room from the letters: the title is never higher.
    val tallest = largest * (CAPITAL / first)
    val title =
        remember(name, width, tallest, maxLines, measured) {
            with(density) {
                coverTitleOf(name, width.toPx(), tallest.toPx(), maxLines) { line ->
                    val written = measurer.measure(line, measured, softWrap = false, maxLines = 1)
                    written.size.width / MEASURED_AT + line.length * TITLE_SPACING
                }
            }
        }
    val lines =
        remember(title, measured) {
            with(density) {
                val size = title.size.toSp()
                val written = measured.copy(fontSize = size, letterSpacing = size * TITLE_SPACING)
                title.lines.map { measurer.measure(AnnotatedString(it), written, softWrap = false, maxLines = 1) }
            }
        }
    val height = title.size * (first + TITLE_LINE * (lines.size - 1))
    Canvas(Modifier.size(width, with(density) { height.toDp() })) {
        lines.forEachIndexed { index, line ->
            val baseline = title.size * (first + TITLE_LINE * index)
            drawText(line, topLeft = Offset(-title.size * TITLE_BLEED, baseline - line.firstBaseline))
        }
    }
}

private fun hasAccent(text: String): Boolean = MARK.containsMatchIn(Normalizer.normalize(text, Normalizer.Form.NFD))

/** The picture at [address] cut out with scissors: a white outline and a hard shadow. */
@Composable
internal fun CutOut(
    address: String,
    stage: StageScale,
    tilt: Float,
    modifier: Modifier,
    outline: Int = OUTLINE,
) {
    val context = LocalContext.current
    // Whole: the loader would else wait for a first drawing, which waits for the size of the picture.
    val request =
        remember(address) {
            ImageRequest
                .Builder(context)
                .data(address)
                .size(ImageSize.ORIGINAL)
                .build()
        }
    val painter = rememberAsyncImagePainter(request, filterQuality = FilterQuality.Medium)
    Box(
        modifier.rotate(tilt).drawWithCache {
            val picture = painter.intrinsicSize
            if (picture.isUnspecified || picture.isEmpty()) {
                return@drawWithCache onDrawBehind {}
            }
            val scale = minOf(size.width / picture.width, size.height / picture.height)
            val shown = Size(picture.width * scale, picture.height * scale)
            val edge = stage.dp(outline).toPx()
            val margin = edge * CUT_MARGIN
            val left = (size.width - shown.width) / 2 - margin
            val top = (size.height - shown.height) / 2 - margin
            // Drawn once and kept: a turning page would else draw every copy of the picture on each frame.
            val cut = obtainGraphicsLayer()
            cut.compositingStrategy = CompositingStrategy.Offscreen
            cut.record(
                size = IntSize(ceil(shown.width + 2 * margin).toInt(), ceil(shown.height + 2 * margin).toInt()),
            ) {
                translate(margin, margin) { drawCut(painter, shown, edge) }
            }
            onDrawBehind { translate(left, top) { drawLayer(cut) } }
        },
    )
}

/** [painter] in [shown], its white outline [edge] pixels wide, over its shadow. */
private fun DrawScope.drawCut(
    painter: Painter,
    shown: Size,
    edge: Float,
) {
    val white = ColorFilter.tint(Color.White)
    val shadow = ColorFilter.tint(HARD_SHADOW)
    translate(edge * 1.8f, edge * 2.8f) { with(painter) { draw(shown, colorFilter = shadow) } }
    for (turn in 0 until OUTLINE_STEPS) {
        val angle = 2 * Math.PI.toFloat() * turn / OUTLINE_STEPS
        translate(edge * cos(angle), edge * sin(angle)) {
            with(painter) { draw(shown, colorFilter = white) }
        }
    }
    with(painter) { draw(shown) }
}

/** A photo in its white frame, stuck askew with a piece of tape. */
@Composable
internal fun TapedPhoto(
    stage: StageScale,
    tilt: Float,
    photo: @Composable BoxScope.() -> Unit,
) {
    Box(Modifier.rotate(tilt), contentAlignment = Alignment.TopCenter) {
        Box(
            Modifier
                .shadow(stage.dp(9), RectangleShape)
                .background(Color.White)
                .padding(stage.dp(7)),
            content = photo,
        )
        Box(
            Modifier
                .offset(y = stage.dp(-14))
                .rotate(-4f)
                .size(stage.dp(92), stage.dp(27))
                .background(TAPE),
        )
    }
}
