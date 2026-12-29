package dev.neolao.omniretro.report

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExitReasonTest {
    @Test
    fun `pins the Android exit reason codes`() {
        assertEquals(listOf(1, 2, 3, 4, 5, 6), ExitReason.entries.map { it.code })
    }

    @Test
    fun `knows the reasons that mean an unexpected stop and no other`() {
        assertEquals(ExitReason.CRASH_NATIVE, exitReasonOf(5))
        assertNull(exitReasonOf(10))
    }

    @Test
    fun `names the exit reasons in words`() {
        assertEquals("the process ended by itself", exitReasonName(1))
        assertEquals("killed by a signal", exitReasonName(2))
        assertEquals("killed by Android for lack of memory", exitReasonName(3))
        assertEquals("Java exception", exitReasonName(4))
        assertEquals("native crash", exitReasonName(5))
        assertEquals("application not responding", exitReasonName(6))
        assertEquals("reason 99", exitReasonName(99))
    }

    @Test
    fun `the stop kind follows the exit reason and the exception file`() {
        assertEquals(StopKind.EXCEPTION, stopKindOf(reason = 4, exceptionFound = false))
        assertEquals(StopKind.EXCEPTION, stopKindOf(reason = null, exceptionFound = true))
        assertEquals(StopKind.NATIVE, stopKindOf(reason = 5, exceptionFound = false))
        assertEquals(StopKind.FROZEN, stopKindOf(reason = 6, exceptionFound = false))
        assertEquals(StopKind.ENDED, stopKindOf(reason = 1, exceptionFound = false))
        assertEquals(StopKind.KILLED, stopKindOf(reason = 2, exceptionFound = false))
        assertEquals(StopKind.OUT_OF_MEMORY, stopKindOf(reason = 3, exceptionFound = false))
        assertEquals(StopKind.UNKNOWN, stopKindOf(reason = null, exceptionFound = false))
        assertEquals(StopKind.UNKNOWN, stopKindOf(reason = 10, exceptionFound = false))
    }

    private fun exit(
        pid: Int,
        process: String,
        timestamp: Long,
    ) = ExitRecord(pid, process, 5, null, 100, timestamp, 0, 0) { null }

    @Test
    fun `chooses the newest record of the game process, not before the launch`() {
        val records =
            listOf(
                exit(10, "dev.neolao.omniretro:game", 500),
                exit(10, "dev.neolao.omniretro:game", 900),
                exit(10, "dev.neolao.omniretro:game", 1500),
            )
        assertEquals(1500L, latestGameExit(records, ":game", 10, 1000)?.timestamp)
        assertEquals(1500L, latestGameExit(records, ":game", 10, 0)?.timestamp)
    }

    @Test
    fun `leaves out an exit before the launch and one of another process`() {
        val records =
            listOf(
                exit(10, "dev.neolao.omniretro:game", 500),
                exit(10, "dev.neolao.omniretro", 2000),
                exit(11, "dev.neolao.omniretro:game", 2000),
            )
        assertNull(latestGameExit(records, ":game", 10, 1000))
        assertNull(latestGameExit(emptyList(), ":game", 10, 0))
    }
}
