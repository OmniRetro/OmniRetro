package dev.neolao.omniretro.home.bedroom

import org.junit.Assert.assertEquals
import org.junit.Test

class ConsoleShelfTest {
    @Test
    fun `a row holds the number of compartments nearest to its width, never none`() {
        assertEquals(4, columnsOf(910f, 217f, 14f))
        assertEquals(1, columnsOf(50f, 217f, 14f))
    }
}
