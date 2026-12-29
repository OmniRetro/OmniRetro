package dev.neolao.omniretro.report

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WrittenCrashReportTest {
    private val report = WrittenCrashReport("L1", "crash-20261229-100500.txt")

    @Test
    fun `reads back the report of a launch`() {
        assertEquals(report, parseWrittenReport(writtenReportText(report), "L1"))
    }

    @Test
    fun `ignores the report of another launch`() {
        assertNull(parseWrittenReport(writtenReportText(report), "L2"))
    }

    @Test
    fun `ignores an empty, a cut or a nameless text`() {
        assertNull(parseWrittenReport("", "L1"))
        assertNull(parseWrittenReport(launchHeader("L1"), "L1"))
        assertNull(parseWrittenReport(launchHeader("L1") + "crash-2026", "L1"))
    }
}
