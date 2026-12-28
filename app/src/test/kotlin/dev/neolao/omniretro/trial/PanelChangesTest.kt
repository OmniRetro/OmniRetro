package dev.neolao.omniretro.trial

import org.json.JSONException
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class PanelChangesTest {
    private fun manifest(changes: String) =
        JSONObject(
            """{"values":{"held":{"at":"0x7E0303","type":"u8"},"rupees":{"at":"0x7EF360","type":"u16"}},"changes":$changes}""",
        )

    @Test
    fun `a change holds only the places of its values`() {
        val changes = changesOf(manifest("""{"item":{"values":["held"]},"rich":{"values":["rupees"],"cheat":true}}"""))

        assertEquals(setOf(0x7E0303L to 1), changes.getValue("item").places)
        assertFalse(changes.getValue("item").isCheat)
        assertEquals(setOf(0x7EF360L to 2), changes.getValue("rich").places)
        assertTrue(changes.getValue("rich").isCheat)
    }

    @Test
    fun `a pack without changes can change nothing`() {
        assertTrue(changesOf(JSONObject("{}")).isEmpty())
    }

    @Test
    fun `refuses a change of a value that does not exist`() {
        assertThrows(IllegalArgumentException::class.java) { changesOf(manifest("""{"item":{"values":["life"]}}""")) }
        assertThrows(JSONException::class.java) { changesOf(manifest("""{"item":{}}""")) }
    }

    @Test
    fun `finds the bytes in the memory of the core`() {
        val swapped = MemoryArea("wram", 0xFF0000, 6, swapped = true)
        val plain = MemoryArea("wram", 0x7E0000, 6, swapped = false)

        assertEquals(listOf(3, 2), coreOffsets(swapped, 0xFF0002, 2))
        assertEquals(listOf(2, 3), coreOffsets(plain, 0x7E0002, 2))
    }

    @Test
    fun `finds nothing outside the memory`() {
        val area = MemoryArea("wram", 0x7E0000, 6, swapped = false)

        assertThrows(IllegalArgumentException::class.java) { coreOffsets(area, 0x7E0005, 2) }
        assertThrows(IllegalArgumentException::class.java) { coreOffsets(area, 0x7DFFFF, 1) }
    }
}
