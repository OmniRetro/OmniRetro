package dev.neolao.omniretro.home.staging

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private const val WIDE_HEIGHT = 540f
private const val WIDE_WIDTH = 960
private const val WIDE_MIN_WIDTH = 900f
private const val TALL_WIDTH = 480f
private const val TALL_MIN_HEIGHT = 1000f

/** The measures of a staging, drawn for a screen 540 units high in landscape and 480 units wide in portrait: a unit is [unit] dp. */
@Immutable
data class StageScale(
    private val unit: Float,
) {
    fun dp(units: Int): Dp = (units * unit).dp

    fun dp(units: Float): Dp = (units * unit).dp

    /** What a landscape screen of [width] has beyond the one the staging is drawn for, 960 units wide. */
    fun spareOf(width: Dp): Dp = maxOf(width - dp(WIDE_WIDTH), 0.dp)

    fun sp(units: Int): TextUnit = (units * unit).sp
}

/** The scale of a screen of [widthDp] by [heightDp], the bars of the system left out: the whole staging always fits. */
fun stageScaleOf(
    widthDp: Float,
    heightDp: Float,
): StageScale {
    if (isWide(widthDp, heightDp)) {
        return StageScale(minOf(heightDp / WIDE_HEIGHT, widthDp / WIDE_MIN_WIDTH))
    }
    return StageScale(minOf(widthDp / TALL_WIDTH, heightDp / TALL_MIN_HEIGHT))
}

fun isWide(
    widthDp: Float,
    heightDp: Float,
): Boolean = widthDp > heightDp
