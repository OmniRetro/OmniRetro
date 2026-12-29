package dev.neolao.omniretro.report

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ReportNamesTest {
    @Test
    fun `names both kinds of report from a date`() {
        assertEquals("performance-20261229-101530.txt", performanceReportFileName("20261229-101530"))
        assertEquals("crash-20261229-101530.txt", crashReportFileName("20261229-101530"))
        assertThrows(IllegalArgumentException::class.java) { crashReportFileName("../x") }
        assertThrows(IllegalArgumentException::class.java) { performanceReportFileName("2026") }
    }

    @Test
    fun `writes a stamp that makes a valid file name`() {
        assertTrue(CRASH_REPORT_NAME.matches(crashReportFileName(fileStamp(1_800_000_000_000))))
    }

    @Test
    fun `writes a readable date with its time zone`() {
        assertTrue(Regex("""\d{4}-\d\d-\d\d \d\d:\d\d:\d\d [+-]\d{4}""").matches(readableDate(1_800_000_000_000)))
    }
}
