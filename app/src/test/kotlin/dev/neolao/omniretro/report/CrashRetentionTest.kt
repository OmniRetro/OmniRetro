package dev.neolao.omniretro.report

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class CrashRetentionTest {
    private fun crash(day: Int) = crashReportFileName("202612%02d-101500".format(day))

    @Test
    fun `names a crash report from its date`() {
        assertEquals("crash-20261229-101530.txt", crashReportFileName("20261229-101530"))
        assertThrows(IllegalArgumentException::class.java) { crashReportFileName("../x") }
    }

    @Test
    fun `deletes the oldest crash reports past the limit`() {
        val names = (1..23).map { crash(it) }
        assertEquals(listOf(crash(1), crash(2), crash(3)), crashReportsToDelete(names).sorted())
    }

    @Test
    fun `deletes nothing up to the limit`() {
        assertEquals(emptyList<String>(), crashReportsToDelete((1..20).map { crash(it) }))
    }

    @Test
    fun `never deletes a performance report nor another file`() {
        val names = (1..25).map { crash(it) } + listOf("performance-20200101-000000.txt", "notes.txt", "crash-x.txt")
        assertEquals((1..5).map { crash(it) }, crashReportsToDelete(names).sorted())
    }
}
