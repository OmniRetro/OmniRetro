package dev.neolao.omniretro.companion

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CompanionWatchesTest {
    private val watches = CompanionWatches(COMPANION_CONSOLES.getValue("snes"))
    private val memory = ByteArray(16)

    private fun add(
        id: Int,
        rate: Int,
        offset: Int = 0,
    ) = watches.add(CompanionCall.Watch(1, id, listOf(MemoryPlace(0x7E0000L + offset, 1)), rate))

    private fun idsAt(millis: Long): List<Int> = watches.changed(millis * 1_000_000, memory).map { it.id }

    @Test
    fun `sends the bytes at once, then only when they change`() {
        add(id = 5, rate = 10)
        memory[0] = 9

        val first = watches.changed(0, memory).single()
        assertEquals(5, first.id)
        assertArrayEquals(byteArrayOf(9), first.bytes)
        assertEquals(emptyList<Int>(), idsAt(100))
        memory[0] = 8
        assertEquals(listOf(5), idsAt(200))
    }

    @Test
    fun `does not send more often than the rate`() {
        add(id = 5, rate = 10)
        idsAt(0)
        memory[0] = 1

        assertFalse(watches.isDue(99_000_000))
        assertEquals(emptyList<Int>(), idsAt(99))
        assertTrue(watches.isDue(100_000_000))
        assertEquals(listOf(5), idsAt(100))
    }

    @Test
    fun `each watch has its own bytes and its own end`() {
        add(id = 1, rate = 60, offset = 0)
        add(id = 2, rate = 60, offset = 1)
        assertEquals(listOf(1, 2), idsAt(0))
        memory[1] = 1
        assertEquals(listOf(2), idsAt(50))

        watches.remove(2)
        memory[1] = 2
        assertEquals(emptyList<Int>(), idsAt(100))
    }

    @Test
    fun `nothing is due without a watch`() {
        assertFalse(watches.isDue(0))
    }

    @Test
    fun `refuses a watch past the limit, and takes one again once another ends`() {
        repeat(MAX_WATCHES) { assertTrue(add(id = it, rate = 10)) }

        assertFalse(add(id = MAX_WATCHES, rate = 10))
        assertTrue("an existing watch can still be replaced", add(id = 0, rate = 60))
        watches.remove(3)
        assertTrue(add(id = MAX_WATCHES, rate = 10))
    }
}
