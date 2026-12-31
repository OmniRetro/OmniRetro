package dev.neolao.omniretro.home.bedroom

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private const val WIDE_HEIGHT = 540f
private const val WIDE_MIN_WIDTH = 900f
private const val TALL_WIDTH = 480f
private const val TALL_MIN_HEIGHT = 1000f

/** The measures of the room, drawn for a screen 540 units high in landscape and 480 units wide in portrait: a unit is [unit] dp. */
@Immutable
data class RoomScale(
    private val unit: Float,
) {
    fun dp(units: Int): Dp = (units * unit).dp

    fun dp(units: Float): Dp = (units * unit).dp

    fun sp(units: Int): TextUnit = (units * unit).sp

    fun unitsOf(size: Dp): Float = size.value / unit
}

/** The scale of a screen of [widthDp] by [heightDp], the bars of the system left out: the whole room always fits. */
fun roomScaleOf(
    widthDp: Float,
    heightDp: Float,
): RoomScale {
    if (isWide(widthDp, heightDp)) {
        return RoomScale(minOf(heightDp / WIDE_HEIGHT, widthDp / WIDE_MIN_WIDTH))
    }
    return RoomScale(minOf(widthDp / TALL_WIDTH, heightDp / TALL_MIN_HEIGHT))
}

fun isWide(
    widthDp: Float,
    heightDp: Float,
): Boolean = widthDp > heightDp
