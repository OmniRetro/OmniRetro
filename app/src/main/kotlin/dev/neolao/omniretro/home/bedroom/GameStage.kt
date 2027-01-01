package dev.neolao.omniretro.home.bedroom

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import coil.compose.AsyncImage
import dev.neolao.omniretro.home.GameUi
import dev.neolao.omniretro.home.staging.GamePicture
import dev.neolao.omniretro.home.staging.StageScale
import dev.neolao.omniretro.home.staging.WholeCover
import dev.neolao.omniretro.home.staging.groupPicture
import dev.neolao.omniretro.library.Game
import dev.neolao.omniretro.library.GameGroup

/** The sizes of the devices, in units of the room. */
data class DeviceSizes(
    val televisionWidth: Int,
    val televisionHeight: Int,
    val upright: Int,
    val wide: Int,
    val folding: Int,
    /** How high the middle of the screens of a handheld is above the furniture. */
    val uprightRise: Int,
    val rise: Int,
)

internal val WIDE_SIZES = DeviceSizes(430, 322, upright = 470, wide = 480, folding = 370, uprightRise = 186, rise = 164)
internal val TALL_SIZES = DeviceSizes(332, 286, upright = 420, wide = 450, folding = 320, uprightRise = 166, rise = 150)

/** Where a device is: its middle at [centreX], on the furniture whose top is at [board]. */
data class DevicePlace(
    val centreX: Dp,
    val board: Dp,
    val sizes: DeviceSizes,
)

/** Whether the furniture hides the foot of [device]. */
fun standsBehind(device: GameDevice): Boolean =
    device is GameDevice.Handheld && device.photo.shape == HandheldShape.Upright

/** The chosen [game] on its [device]; the console stands beside a television. */
@Composable
fun GameStage(
    device: GameDevice,
    game: Game,
    title: String,
    ui: GameUi,
    room: StageScale,
    style: BedroomStyle,
    place: DevicePlace,
    onGlow: (Color) -> Unit,
) {
    var ratio by remember(game) { mutableFloatStateOf(1f) }
    val picture = @Composable { scaleOf: (Float) -> ContentScale ->
        GamePicture(game, ui, style.dressing.videoSound, onRatio = { ratio = it }, scaleOf, onGlow) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                WholeCover(game, ui) { WrittenTitle(title, style, room) }
            }
        }
    }
    val sizes = place.sizes
    val width = room.dp(sizes.televisionWidth)
    val height = room.dp(sizes.televisionHeight)
    val left = place.centreX - width / 2
    val onFurniture = Modifier.offset(left, place.board - height + room.dp(4)).size(width, height)
    val address = groupPicture(GameGroup.OfSystem(game.system))
    // The name and the state of the game are written beside it.
    Box(Modifier.clearAndSetSemantics {}) {
        when (device) {
            is GameDevice.Handheld -> {
                val photo = device.photo
                val stacked = photo.isStacked(ratio)
                Handheld(
                    photo,
                    address,
                    stacked,
                    room.dp(widthOf(photo.shape, sizes)),
                    place.centreX,
                    place.board - room.dp(riseOf(photo.shape, sizes)),
                ) { picture { scaleOnHandheld(photo, it) } }
            }
            is GameDevice.Television -> {
                Television(device.model, room, onFurniture) { corner ->
                    TelevisionScreen(title, game, corner, room, style) { picture(::wholeOrStretched) }
                }
                AsyncImage(
                    address,
                    contentDescription = null,
                    Modifier
                        .offset(left + width - room.dp(68), place.board - room.dp(108))
                        .size(room.dp(136), room.dp(116)),
                    alignment = Alignment.BottomEnd,
                )
            }
            GameDevice.ArcadeCabinet -> ArcadeCabinet(title, room, style, onFurniture) { picture(::wholeOrStretched) }
        }
    }
}

private fun widthOf(
    shape: HandheldShape,
    sizes: DeviceSizes,
): Int =
    when (shape) {
        HandheldShape.Upright -> sizes.upright
        HandheldShape.Wide -> sizes.wide
        HandheldShape.Folding -> sizes.folding
    }

private fun riseOf(
    shape: HandheldShape,
    sizes: DeviceSizes,
): Int {
    if (shape == HandheldShape.Upright) {
        return sizes.uprightRise
    }
    return sizes.rise
}

/** A picture of both screens fills them; a tall one on a single screen, of a console held upright, is seen whole. */
private fun scaleOnHandheld(
    photo: HandheldPhoto,
    ratio: Float,
): ContentScale {
    if (photo.isStacked(ratio)) {
        return ContentScale.FillBounds
    }
    return wholeOrStretched(ratio)
}

/** A tall picture is seen whole; any other takes the whole screen, as a console of its days did. */
internal fun wholeOrStretched(ratio: Float): ContentScale {
    if (ratio < 1f) {
        return ContentScale.Fit
    }
    return ContentScale.FillBounds
}
