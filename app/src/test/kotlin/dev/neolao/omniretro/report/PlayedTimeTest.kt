package dev.neolao.omniretro.report

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlayedTimeTest {
    private val journal = listOf(JournalEvent(0, "Game loaded"), JournalEvent(95_000, "Paused"))

    @Test
    fun `is the time from the launch to the stop when both are known`() {
        assertEquals(PlayedTime(125_000, atLeast = false), playedTimeOf(1_000, 126_000, journal))
    }

    @Test
    fun `is at least the last journal event when the stop is not known`() {
        assertEquals(PlayedTime(95_000, atLeast = true), playedTimeOf(1_000, null, journal))
        assertEquals(PlayedTime(95_000, atLeast = true), playedTimeOf(null, null, journal))
    }

    @Test
    fun `is unknown without a stop and without a journal`() {
        assertNull(playedTimeOf(1_000, null, null))
        assertNull(playedTimeOf(1_000, null, emptyList()))
        assertNull(playedTimeOf(null, 5_000, null))
    }
}
