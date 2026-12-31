package dev.neolao.omniretro.untrusted

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.IOException

class ReadCappedTest {
    @Test
    fun `reading stops past 5 MiB and keeps exactly 5 MiB`() {
        val limit = 5 * 1024 * 1024
        assertEquals(limit, readCapped(ByteArrayInputStream(ByteArray(limit))).size)
        assertThrows(IOException::class.java) { readCapped(ByteArrayInputStream(ByteArray(limit + 1))) }
    }

    @Test
    fun `reading stops past the limit it is given`() {
        assertEquals(3, readCapped(ByteArrayInputStream(ByteArray(3)), maxBytes = 3).size)
        assertThrows(IOException::class.java) { readCapped(ByteArrayInputStream(ByteArray(4)), maxBytes = 3) }
    }
}
