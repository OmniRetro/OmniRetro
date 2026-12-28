package dev.neolao.omniretro.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HighestThermalStatusTest {
    @Test
    fun `nothing is told before a status is seen`() {
        assertNull(HighestThermalStatus().name())
    }

    @Test
    fun `the highest status seen is told by its name`() {
        val highest = HighestThermalStatus()
        for (status in listOf(0, 3, 1, 2)) {
            highest.record(status)
        }
        assertEquals("severe", highest.name())
    }

    @Test
    fun `a status of none is told as none`() {
        val highest = HighestThermalStatus()
        highest.record(0)
        assertEquals("none", highest.name())
    }

    @Test
    fun `the last named status is shutdown`() {
        val highest = HighestThermalStatus()
        highest.record(6)
        assertEquals("shutdown", highest.name())
    }

    @Test
    fun `a status Android adds later is told by its number`() {
        val highest = HighestThermalStatus()
        highest.record(7)
        assertEquals("status 7", highest.name())
    }
}
