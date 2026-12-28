package dev.neolao.omniretro.game

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle

private const val SECOND_MILLIS = 1_000L

/**
 * Adds one second of speed to [recording] each second while it is in the composition, so the caller keeps it out of it
 * unless the game runs and is not rewinding. A second counts as fast forward when [fastForward] was on as it began or
 * as it ended; each start of the measuring also looks at the settings, with [picture].
 */
@Composable
fun RecordingSampler(
    session: CoreSession,
    recording: PerformanceRecording,
    fastForward: Boolean,
    picture: String,
) {
    val fastForwardNow by rememberUpdatedState(fastForward)
    val pictureNow by rememberUpdatedState(picture)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(session, recording, lifecycle) {
        // The engine stops when the player leaves the app: that time is not the game's.
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            recording.startMeasuring(pictureNow, fastForwardNow)
            speedsEvery(session, SECOND_MILLIS).collect { speed ->
                recording.addSample(speed?.picturesPerSecond, fastForwardAtEnd = fastForwardNow)
            }
        }
    }
}
