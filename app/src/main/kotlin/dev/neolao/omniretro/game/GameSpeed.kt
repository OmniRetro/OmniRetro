package dev.neolao.omniretro.game

import com.swordfish.libretrodroid.session.PictureCount
import kotlin.math.roundToInt

private const val NANOS_PER_SECOND = 1_000_000_000.0
private const val MILLIS_PER_SECOND = 1_000.0

/** The pictures given each second and the milliseconds between two of them; [millisPerPicture] is null when no picture came. */
data class GameSpeed(
    val picturesPerSecond: Int,
    val millisPerPicture: Float?,
)

/** The speed between two readings; null when one is missing or no time passed. */
fun gameSpeed(
    from: PictureCount?,
    to: PictureCount?,
): GameSpeed? {
    if (from == null || to == null) {
        return null
    }
    val seconds = (to.nanos - from.nanos) / NANOS_PER_SECOND
    if (seconds <= 0) {
        return null
    }
    val pictures = to.pictures - from.pictures
    if (pictures <= 0) {
        return GameSpeed(0, null)
    }
    val millis = seconds * MILLIS_PER_SECOND / pictures
    return GameSpeed((pictures / seconds).roundToInt(), millis.toFloat())
}
