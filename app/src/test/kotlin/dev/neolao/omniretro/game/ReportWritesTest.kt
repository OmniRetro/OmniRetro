package dev.neolao.omniretro.game

import dev.neolao.omniretro.report.ReportWrite
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class ReportWritesTest {
    private val failure = ReportWrite.Failed(IOException("full"))

    @Test
    fun `a write gives what the write function gave`() =
        runBlocking {
            assertEquals(ReportWrite.Written, ReportWrites().write { ReportWrite.Written })
        }

    @Test
    fun `nothing is written after the end`() =
        runBlocking {
            var calls = 0
            val writes = ReportWrites()
            writes.end()
            val written =
                writes.write {
                    calls += 1
                    ReportWrite.Written
                }
            assertNull(written)
            assertEquals(0, calls)
        }

    @Test
    fun `the end says nothing was saved when nothing was written`() =
        runBlocking {
            assertFalse(ReportWrites().end())
        }

    @Test
    fun `the end says the last write succeeded`() =
        runBlocking {
            val writes = ReportWrites()
            writes.write { ReportWrite.Written }
            assertTrue(writes.end())
        }

    @Test
    fun `the end says it did not when the last write failed even after a good one`() =
        runBlocking {
            val writes = ReportWrites()
            writes.write { ReportWrite.Written }
            writes.write { failure }
            assertFalse(writes.end())
        }

    @Test
    fun `the end waits for the write in progress and counts it`() =
        runBlocking {
            val release = CompletableDeferred<Unit>()
            val writes = ReportWrites()
            val writing =
                async {
                    writes.write {
                        release.await()
                        ReportWrite.Written
                    }
                }
            delay(20)
            val ending = async { writes.end() }
            delay(50)
            assertFalse(ending.isCompleted)
            release.complete(Unit)
            assertEquals(ReportWrite.Written, writing.await())
            assertTrue(ending.await())
        }

    @Test
    fun `two writes never run at the same time`() =
        runBlocking {
            var running = 0
            var most = 0
            val writes = ReportWrites()
            val slowWrite: suspend () -> ReportWrite = {
                running += 1
                most = maxOf(most, running)
                delay(20)
                running -= 1
                ReportWrite.Written
            }
            val first = async { writes.write(slowWrite) }
            val second = async { writes.write(slowWrite) }
            first.await()
            second.await()
            assertEquals(1, most)
        }
}
