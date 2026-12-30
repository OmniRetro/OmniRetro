package dev.neolao.omniretro.ui

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.neolao.omniretro.R
import dev.neolao.omniretro.touch.ButtonFace
import dev.neolao.omniretro.touch.PlayStationSymbol
import dev.neolao.omniretro.touch.Point
import dev.neolao.omniretro.touch.SYMBOL_EXTENT
import dev.neolao.omniretro.touch.SymbolShape
import dev.neolao.omniretro.touch.symbolStroke

/** The thinnest stroke a symbol is drawn with, in dp. */
private const val MIN_STROKE_DP = 1.5f

/** The side of the box of a symbol beside a text, as a multiple of the text size. */
private const val BOX_PER_TEXT_SIZE = 1.25f

@StringRes
private fun nameOf(symbol: PlayStationSymbol): Int =
    when (symbol) {
        PlayStationSymbol.Cross -> R.string.symbol_cross
        PlayStationSymbol.Circle -> R.string.symbol_circle
        PlayStationSymbol.Square -> R.string.symbol_square
        PlayStationSymbol.Triangle -> R.string.symbol_triangle
    }

/** The word that names [face]: its text, or its symbol's name. */
fun faceName(
    context: Context,
    face: ButtonFace,
): String =
    when (face) {
        is ButtonFace.Text -> face.text
        is ButtonFace.Symbol -> context.getString(nameOf(face.symbol))
    }

/** The word that names [face]: its text, or its symbol's name. */
@Composable
fun faceName(face: ButtonFace): String = faceName(LocalContext.current, face)

/**
 * [symbol] drawn at [radius] pixels around [center] in [color]: strokes as wide as [symbolStroke] says, with round caps and joins and no fill. [path] is cleared and reused, so a redraw allocates no
 * outline.
 */
fun DrawScope.drawSymbol(
    symbol: PlayStationSymbol,
    center: Offset,
    radius: Float,
    color: Color,
    path: Path,
) {
    val width = symbolStroke(radius, MIN_STROKE_DP * density)
    val stroke = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round)
    when (val shape = symbol.shape) {
        is SymbolShape.Open ->
            for (index in shape.strokes.indices) {
                val line = shape.strokes[index]
                drawLine(
                    color,
                    center + line.from.scaled(radius),
                    center + line.to.scaled(radius),
                    width,
                    StrokeCap.Round,
                )
            }
        is SymbolShape.Closed -> {
            path.reset()
            path.moveTo(center.x + shape.corners[0].x * radius, center.y + shape.corners[0].y * radius)
            for (index in 1 until shape.corners.size) {
                path.lineTo(center.x + shape.corners[index].x * radius, center.y + shape.corners[index].y * radius)
            }
            path.close()
            drawPath(path, color, style = stroke)
        }
        is SymbolShape.Ring -> drawCircle(color, shape.radius * radius, center, style = stroke)
    }
}

private fun Point.scaled(scale: Float): Offset = Offset(x * scale, y * scale)

/** [symbol] in the colour of the theme, as tall as [style] has text; it is decoration, the words beside it name it. */
@Composable
private fun SymbolIcon(
    symbol: PlayStationSymbol,
    style: TextStyle,
) {
    val color = LocalExtraColors.current.of(symbol)
    val path = remember { Path() }
    val box = with(LocalDensity.current) { style.fontSize.toDp() * BOX_PER_TEXT_SIZE }
    Canvas(Modifier.size(box)) {
        val radius = size.minDimension / 2 / SYMBOL_EXTENT
        drawSymbol(symbol, Offset(size.width / 2, size.height / 2), radius, color, path)
    }
}

/** [text], with [symbol] drawn before it when there is one. */
@Composable
fun SymbolText(
    text: String,
    symbol: PlayStationSymbol?,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    maxLines: Int = Int.MAX_VALUE,
) {
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (symbol != null) {
            SymbolIcon(symbol, style)
        }
        Text(text, maxLines = maxLines, overflow = TextOverflow.Ellipsis, style = style)
    }
}
