package dev.neolao.omniretro.game

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import dev.neolao.omniretro.R
import dev.neolao.omniretro.rom.Core
import dev.neolao.omniretro.rom.graphicsApiShown
import dev.neolao.omniretro.touch.Rect
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

private const val WINDOW_MILLIS = 2_000L

/**
 * The line of measures over the game: the graphics API where the player chooses it, the pictures per second and the
 * time between two. It reads the core every 2 seconds while it is in the composition, so the caller keeps it out
 * of it unless the game runs; it shows from the first window. It is put where [measuresSpot] says, [picture] and
 * [content] in dp, nowhere when there is no room.
 */
@Composable
fun SpeedMeasures(
    session: CoreSession,
    core: Core,
    picture: Rect,
    content: Rect,
    obstacles: List<Rect>,
) {
    var speed by remember(session) { mutableStateOf<GameSpeed?>(null) }
    var api by remember(session) { mutableStateOf<String?>(null) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(session, lifecycle) {
        // The engine stops when the player leaves the app: that time is not the game's.
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            speed = null
            api = graphicsApiShown(core, session.isVulkanActive())?.label
            // The first step after a start waits for the engine.
            session.frames.first()
            var last = session.pictureCount()
            while (true) {
                delay(WINDOW_MILLIS)
                val now = session.pictureCount()
                speed = gameSpeed(last, now)
                last = now
            }
        }
    }
    val measured = speed ?: return
    val millis = measured.millisPerPicture
    val line =
        if (millis == null) {
            stringResource(R.string.speed_line_idle)
        } else {
            stringResource(R.string.speed_line, measured.picturesPerSecond, millis)
        }
    val text = listOfNotNull(api, line).joinToString(" · ")
    val density = LocalDensity.current.density
    Layout(
        content = { Chip(text, Modifier, MaterialTheme.typography.bodySmall) },
    ) { measurables, constraints ->
        val chip = measurables.single().measure(constraints.copy(minWidth = 0, minHeight = 0))
        val spot = measuresSpot(chip.width / density, chip.height / density, picture, content, obstacles)
        layout(constraints.maxWidth, constraints.maxHeight) {
            if (spot != null) {
                chip.place((spot.left * density).toInt(), (spot.top * density).toInt())
            }
        }
    }
}
