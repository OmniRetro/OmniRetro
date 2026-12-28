package dev.neolao.omniretro.trial

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ConsoleMemoryTest {
    private val memory = byteArrayOf(1, 0, 3, 2, 5, 4)
    private val swapped = MemoryArea("wram", 0xFF0000, 6, swapped = true)

    @Test
    fun `gives the bytes in the order of the console`() {
        assertArrayEquals(byteArrayOf(0, 1, 2, 3, 4, 5), consoleBytes(swapped, memory, 0xFF0000, 6))
        assertArrayEquals(byteArrayOf(3), consoleBytes(swapped, memory, 0xFF0003, 1))
    }

    @Test
    fun `leaves the bytes of a core that does not swap them`() {
        val plain = MemoryArea("wram", 0x7E0000, 6, swapped = false)
        assertArrayEquals(byteArrayOf(0, 3), consoleBytes(plain, memory, 0x7E0001, 2))
    }

    @Test
    fun `refuses what is outside the memory`() {
        assertThrows(IllegalArgumentException::class.java) { consoleBytes(swapped, memory, 0xFF0005, 2) }
        assertThrows(IllegalArgumentException::class.java) { consoleBytes(swapped, memory, 0xFEFFFF, 1) }
    }
}
