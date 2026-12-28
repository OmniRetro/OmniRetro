package dev.neolao.omniretro.game

import com.swordfish.libretrodroid.session.PictureCount
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpeedFlowTest {
    private val second = 1_000_000_000L

    private fun readings(vararg counts: PictureCount?): suspend () -> PictureCount? {
        val remaining = counts.toMutableList()
        return { remaining.removeAt(0) }
    }

    @Test
    fun `gives the speed of each window from two readings`() =
        runBlocking {
            val read =
                readings(
                    PictureCount(100, 10 * second),
                    PictureCount(160, 11 * second),
                    PictureCount(190, 12 * second),
                )
            val speeds = speedsEvery({ }, read, windowMillis = 1).take(2).toList()
            assertEquals(listOf(60, 30), speeds.map { it?.picturesPerSecond })
        }

    @Test
    fun `gives no speed for a window the core did not answer`() =
        runBlocking {
            val read = readings(PictureCount(100, 10 * second), null, PictureCount(190, 12 * second))
            val speeds = speedsEvery({ }, read, windowMillis = 1).take(2).toList()
            assertNull(speeds[0])
            assertNull(speeds[1])
        }

    @Test
    fun `reads nothing before the first step of the engine`() =
        runBlocking {
            val firstStep = CompletableDeferred<Unit>()
            var reads = 0
            val read: suspend () -> PictureCount? = {
                reads += 1
                PictureCount(reads.toLong(), reads * second)
            }
            val collecting = launch { speedsEvery({ firstStep.await() }, read, windowMillis = 1).take(1).toList() }
            kotlinx.coroutines.delay(50)
            assertEquals(0, reads)
            firstStep.complete(Unit)
            collecting.join()
            assertEquals(2, reads)
        }
}
