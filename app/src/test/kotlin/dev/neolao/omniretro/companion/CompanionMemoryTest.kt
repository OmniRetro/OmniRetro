package dev.neolao.omniretro.companion

import dev.neolao.omniretro.rom.KNOWN_SYSTEMS
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CompanionMemoryTest {
    private val megaDrive = COMPANION_CONSOLES.getValue("md")
    private val superNintendo = COMPANION_CONSOLES.getValue("snes")
    private val memory = byteArrayOf(0, 1, 2, 3, 4, 5, 6, 7)

    @Test
    fun `every console with companions is a known system`() {
        for (system in COMPANION_CONSOLES.keys) {
            assertTrue(system, system in KNOWN_SYSTEMS)
        }
    }

    @Test
    fun `holds no place that ends or starts outside the memory, however far`() {
        assertTrue(superNintendo.holds(MemoryPlace(0x7E0000, 0x20000)))
        assertTrue(superNintendo.holds(MemoryPlace(0x7FFFFF, 1)))
        for (address in listOf(Long.MIN_VALUE, -1L, 0x7DFFFF, 0x800000, Long.MAX_VALUE)) {
            assertFalse("$address", superNintendo.holds(MemoryPlace(address, 1)))
        }
        for (size in listOf(Int.MIN_VALUE, 0, 0x20001, Int.MAX_VALUE)) {
            assertFalse("$size", superNintendo.holds(MemoryPlace(0x7E0000, size)))
        }
    }

    @Test
    fun `the bytes of the Super Nintendo are read as the core holds them`() {
        val places = listOf(MemoryPlace(0x7E0002, 3), MemoryPlace(0x7E0000, 1))

        assertArrayEquals(byteArrayOf(2, 3, 4, 0), superNintendo.bytesAt(places, memory))
    }

    @Test
    fun `the bytes of the Mega Drive are put back in the order of the console`() {
        assertArrayEquals(byteArrayOf(1, 0, 3, 2), megaDrive.bytesAt(listOf(MemoryPlace(0xFF0000, 4)), memory))
        assertArrayEquals(byteArrayOf(0, 3), megaDrive.bytesAt(listOf(MemoryPlace(0xFF0001, 2)), memory))
    }

    @Test
    fun `a write goes where a read of the same place finds it`() {
        for (console in listOf(megaDrive, superNintendo)) {
            val place = MemoryPlace(console.at + 3, 2)
            val written = memory.copyOf()
            val offsets = console.offsetsOf(place)
            written[offsets[0]] = 70
            written[offsets[1]] = 71

            assertArrayEquals(byteArrayOf(70, 71), console.bytesAt(listOf(place), written))
        }
    }
}
