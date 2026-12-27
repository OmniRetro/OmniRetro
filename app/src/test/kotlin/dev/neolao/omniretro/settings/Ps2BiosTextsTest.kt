package dev.neolao.omniretro.settings

import dev.neolao.omniretro.bios.Ps2Zone
import dev.neolao.omniretro.rom.Ps2BiosRefusal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class Ps2BiosTextsTest {
    @Test
    fun `every reason a PlayStation 2 BIOS is refused has a text of its own`() {
        for (reason in Ps2BiosRefusal.entries) {
            assertNotNull(reason.name, PS2_REFUSAL_TEXTS[reason])
        }
        assertEquals(Ps2BiosRefusal.entries.size, PS2_REFUSAL_TEXTS.values.toSet().size)
    }

    @Test
    fun `every zone of a BIOS the games can use has a name of its own`() {
        val usable = Ps2Zone.entries - Ps2Zone.Arcade

        assertEquals(usable.toSet(), PS2_ZONE_TEXTS.keys)
        assertEquals(usable.size, PS2_ZONE_TEXTS.values.toSet().size)
    }
}
