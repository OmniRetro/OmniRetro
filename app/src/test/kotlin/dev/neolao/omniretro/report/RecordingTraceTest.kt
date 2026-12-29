package dev.neolao.omniretro.report

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordingTraceTest {
    private val start = recordingStartLines("L1", "2026-12-29 10:00:00 +0100", "performance-20261229-100000.txt", 31.5f)
    private val samples = listOf(SpeedSample(0, 60, false), SpeedSample(1, 58, true))
    private val changes = listOf(SettingChange(1, "Picture", "a", "b"))

    @Test
    fun `reads a recording that was still running`() {
        val text = start + recordingProgressLines(samples, changes, 33.0f, "light")
        val trace = parseRecordingTrace(text, "L1")!!
        assertEquals("performance-20261229-100000.txt", trace.fileName)
        assertEquals(31.5f, trace.batteryStart)
        assertEquals(33.0f, trace.batteryLast)
        assertEquals("light", trace.highestThermalStatus)
        assertEquals(samples, trace.samples)
        assertEquals(changes, trace.changes)
        assertFalse(trace.stopped)
    }

    @Test
    fun `reads a recording that was stopped`() {
        val text = start + recordingProgressLines(samples, emptyList(), null, null) + RECORDING_END_LINE
        val trace = parseRecordingTrace(text, "L1")!!
        assertTrue(trace.stopped)
        assertNull(trace.batteryLast)
        assertNull(trace.highestThermalStatus)
    }

    @Test
    fun `drops the last line when it was cut`() {
        val whole = start + recordingProgressLines(samples, emptyList(), 33.0f, "light")
        val cut = whole.substringBefore("S\t1\t") + "S\t1\t5"
        val trace = parseRecordingTrace(cut, "L1")!!
        assertEquals(listOf(samples[0]), trace.samples)
        assertNull(trace.batteryLast)
    }

    @Test
    fun `keeps the batches written in order`() {
        val second = recordingProgressLines(listOf(SpeedSample(2, 59, false)), emptyList(), 34.0f, "moderate")
        val trace = parseRecordingTrace(start + recordingProgressLines(samples, changes, 33f, "light") + second, "L1")!!
        assertEquals(listOf(0, 1, 2), trace.samples.map { it.second })
        assertEquals("moderate", trace.highestThermalStatus)
        assertEquals(34.0f, trace.batteryLast)
    }

    @Test
    fun `ignores the trace of another launch and a trace without a start`() {
        assertNull(parseRecordingTrace(start, "L2"))
        assertNull(parseRecordingTrace(launchHeader("L1"), "L1"))
        assertNull(parseRecordingTrace("", "L1"))
    }

    @Test
    fun `the start of a recording is handed over each second, the rest every ten seconds`() {
        assertEquals(1, secondsBetweenTraces(measured = 0, diagnostic = true))
        assertEquals(1, secondsBetweenTraces(measured = 59, diagnostic = true))
        assertEquals(10, secondsBetweenTraces(measured = 60, diagnostic = true))
        assertEquals(10, secondsBetweenTraces(measured = 0, diagnostic = false))
    }
}
