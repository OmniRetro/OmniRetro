package dev.neolao.omniretro.game

import com.swordfish.libretrodroid.session.PictureCount
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow

/**
 * The speed of the game over each window of [windowMillis], read from [session] while the flow is collected. The first
 * window starts at the first step of the engine, which a start waits for; a window without an answer gives null.
 */
fun speedsEvery(
    session: CoreSession,
    windowMillis: Long,
): Flow<GameSpeed?> = speedsEvery({ session.frames.first() }, { session.pictureCount() }, windowMillis)

/** The same from a signal of the first step and a [reading] of the picture count. */
fun speedsEvery(
    firstStep: suspend () -> Unit,
    reading: suspend () -> PictureCount?,
    windowMillis: Long,
): Flow<GameSpeed?> =
    flow {
        firstStep()
        var last = reading()
        while (true) {
            delay(windowMillis)
            val now = reading()
            emit(gameSpeed(last, now))
            last = now
        }
    }
