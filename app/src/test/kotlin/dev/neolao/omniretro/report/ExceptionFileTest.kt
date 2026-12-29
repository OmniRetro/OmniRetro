package dev.neolao.omniretro.report

import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExceptionFileTest {
    @Test
    fun `an exception file holds the launch and the full stack trace with its causes`() {
        val failure = IllegalStateException("outer", IllegalArgumentException("inner"))
        val trace = parseExceptionFile(exceptionFileText("L1", failure), "L1")!!
        assertTrue(trace.startsWith("java.lang.IllegalStateException: outer"))
        assertTrue(trace.contains("Caused by: java.lang.IllegalArgumentException: inner"))
    }

    @Test
    fun `an exception file of another launch is ignored`() {
        assertNull(parseExceptionFile(exceptionFileText("L1", RuntimeException("x")), "L2"))
        assertNull(parseExceptionFile("", "L1"))
        assertNull(parseExceptionFile(launchHeader("L1"), "L1"))
    }
}
