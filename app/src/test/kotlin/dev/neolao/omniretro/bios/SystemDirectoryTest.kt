package dev.neolao.omniretro.bios

import dev.neolao.omniretro.rom.Core
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class SystemDirectoryTest {
    private val files = File("files")

    @Test
    fun `each PlayStation 2 core has a system folder of its own`() {
        assertEquals(File(files, "system/armsx2"), systemDirectory(files, Core.ARMSX2))
        assertEquals(File(files, "system/pcee2"), systemDirectory(files, Core.PCEE2))
    }

    @Test
    fun `the other cores share the system folder`() {
        for (core in Core.entries - setOf(Core.ARMSX2, Core.PCEE2)) {
            assertEquals(core.id, systemDirectory(files), systemDirectory(files, core))
        }
    }
}
