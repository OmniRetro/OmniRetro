package dev.neolao.omniretro.rom

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class SystemCoresTest {
    private val allPackaged = { _: Core -> true }

    private val expected =
        mapOf(
            "gba" to listOf(Core.MGBA),
            "nes" to listOf(Core.FCEUMM),
            "snes" to listOf(Core.SNES9X),
            "gb" to listOf(Core.GAMBATTE, Core.MGBA),
            "gbc" to listOf(Core.GAMBATTE, Core.MGBA),
            "md" to listOf(Core.GENESIS_PLUS_GX),
            "sms" to listOf(Core.GENESIS_PLUS_GX),
            "gg" to listOf(Core.GENESIS_PLUS_GX),
            "nds" to listOf(Core.MELONDS_DS),
            "atari2600" to listOf(Core.STELLA),
            "atari7800" to listOf(Core.PROSYSTEM),
            "lynx" to listOf(Core.HANDY),
            "pce" to listOf(Core.MEDNAFEN_PCE_FAST),
            "ngp" to listOf(Core.MEDNAFEN_NGP),
            "ngc" to listOf(Core.MEDNAFEN_NGP),
            "ws" to listOf(Core.MEDNAFEN_WSWAN),
            "wsc" to listOf(Core.MEDNAFEN_WSWAN),
            "n64" to listOf(Core.MUPEN64PLUS_NEXT),
            "psp" to listOf(Core.PPSSPP),
            "gamecube" to listOf(Core.DOLPHIN),
            "dreamcast" to listOf(Core.FLYCAST),
            "3ds" to listOf(Core.AZAHAR),
            "ps2" to listOf(Core.ARMSX2, Core.PCEE2),
            "psx" to listOf(Core.PCSX_REARMED),
            "segacd" to listOf(Core.GENESIS_PLUS_GX),
            "pcecd" to listOf(Core.MEDNAFEN_PCE_FAST),
            "arcade" to listOf(Core.FBNEO),
        )

    @Test
    fun `the table covers every known system and lists the cores each offers`() {
        assertEquals(expected.keys, KNOWN_SYSTEMS.toSet())
        for ((system, cores) in expected) {
            assertEquals(system, cores, coresOf(system))
        }
    }

    @Test
    fun `the first core offered is the one the platform table runs by default`() {
        for (system in KNOWN_SYSTEMS) {
            assertEquals(system, defaultCoreOf(system), coresOf(system).first())
        }
    }

    @Test
    fun `an unknown system offers no core`() {
        assertEquals(emptyList<Core>(), coresOf("unknown"))
    }

    @Test
    fun `the stored core is the chosen one when the system offers it`() {
        assertEquals(Core.MGBA, chosenCoreOf("gb", "mgba", allPackaged))
        assertEquals(Core.GAMBATTE, chosenCoreOf("gbc", "gambatte", allPackaged))
    }

    @Test
    fun `nothing stored gives the default core`() {
        assertEquals(Core.GAMBATTE, chosenCoreOf("gb", null, allPackaged))
        assertEquals(Core.SNES9X, chosenCoreOf("snes", null, allPackaged))
    }

    @Test
    fun `an unknown stored id gives the default core`() {
        assertEquals(Core.GAMBATTE, chosenCoreOf("gb", "nonsense", allPackaged))
    }

    @Test
    fun `the id of a core the system does not offer gives the default core`() {
        assertEquals(Core.SNES9X, chosenCoreOf("snes", "mgba", allPackaged))
        assertEquals(Core.MGBA, chosenCoreOf("gba", "gambatte", allPackaged))
    }

    @Test
    fun `an unknown system has no chosen core`() {
        assertNull(chosenCoreOf("unknown", "mgba", allPackaged))
        assertNull(chosenCoreOf("unknown", null, allPackaged))
    }

    @Test
    fun `picking the default core stores nothing and another core stores its id`() {
        assertNull(storedCoreOf("gb", Core.GAMBATTE))
        assertEquals("mgba", storedCoreOf("gb", Core.MGBA))
        assertNull(storedCoreOf("gba", Core.MGBA))
    }

    @Test
    fun `what a pick stores gives that core back`() {
        for (system in listOf("gb", "gbc", "ps2")) {
            for (core in coresOf(system)) {
                assertEquals(core, chosenCoreOf(system, storedCoreOf(system, core), allPackaged))
            }
        }
    }

    @Test
    fun `only the cores a console can be switched between have a display name`() {
        assertEquals("Gambatte", coreNameOf(Core.GAMBATTE))
        assertEquals("mGBA", coreNameOf(Core.MGBA))
        assertEquals("ARMSX2", coreNameOf(Core.ARMSX2))
        assertEquals("PCEE2", coreNameOf(Core.PCEE2))
        for (core in Core.entries - setOf(Core.GAMBATTE, Core.MGBA, Core.ARMSX2, Core.PCEE2)) {
            assertNull(core.id, coreNameOf(core))
        }
    }

    @Test
    fun `every core of a console with several has a display name`() {
        for (system in KNOWN_SYSTEMS.filter { coresOf(it).size > 1 }) {
            for (core in coresOf(system)) {
                assertNotNull("$system ${core.id}", coreNameOf(core))
            }
        }
    }

    @Test
    fun `a core whose library is not in the apk is neither offered nor chosen`() {
        val withoutArmsx2 = { core: Core -> core != Core.ARMSX2 }

        assertEquals(listOf(Core.PCEE2), offeredCoresOf("ps2", withoutArmsx2))
        assertEquals(Core.PCEE2, chosenCoreOf("ps2", null, withoutArmsx2))
        assertEquals(Core.PCEE2, chosenCoreOf("ps2", "armsx2", withoutArmsx2))
        assertEquals(listOf(Core.GAMBATTE, Core.MGBA), offeredCoresOf("gb", withoutArmsx2))
    }

    @Test
    fun `every core is offered when every library is in the apk, the default first`() {
        assertEquals(listOf(Core.ARMSX2, Core.PCEE2), offeredCoresOf("ps2", allPackaged))
        assertEquals(Core.ARMSX2, chosenCoreOf("ps2", null, allPackaged))
        assertEquals(Core.PCEE2, chosenCoreOf("ps2", "pcee2", allPackaged))
    }

    @Test
    fun `a console none of whose libraries is in the apk keeps its default core`() {
        val none = { _: Core -> false }

        assertEquals(listOf(Core.ARMSX2), offeredCoresOf("ps2", none))
        assertEquals(Core.ARMSX2, chosenCoreOf("ps2", "pcee2", none))
        assertEquals(Core.DOLPHIN, chosenCoreOf("gamecube", null, none))
        assertEquals(emptyList<Core>(), offeredCoresOf("unknown", allPackaged))
    }

    @Test
    fun `the choice stored for a core that is not offered here stays stored`() {
        assertNull(storedCoreOf("ps2", Core.ARMSX2))
        assertEquals("pcee2", storedCoreOf("ps2", Core.PCEE2))
        assertEquals(Core.ARMSX2, chosenCoreOf("ps2", null, allPackaged))
    }

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun `a core is packaged when its library file is in the folder`() {
        File(tmp.root, Core.PCEE2.libraryFileName).writeBytes(byteArrayOf(1))

        val packaged = corePackagedIn(tmp.root)

        assertEquals(true, packaged(Core.PCEE2))
        assertEquals(false, packaged(Core.ARMSX2))
        assertEquals(false, corePackagedIn(File(tmp.root, "missing"))(Core.PCEE2))
    }

    @Test
    fun `a prepared game and a disc game take the chosen core and keep the rest`() {
        val prepared = RomResolution.Prepared(File("game.gb"), Core.GAMBATTE, "gb")
        val disc = RomResolution.Disc(emptyList(), Core.GAMBATTE, "gb", listOf("a"))
        assertEquals(RomResolution.Prepared(File("game.gb"), Core.MGBA, "gb"), prepared.withCore(Core.MGBA))
        assertEquals(RomResolution.Disc(emptyList(), Core.MGBA, "gb", listOf("a")), disc.withCore(Core.MGBA))
    }

    @Test
    fun `a failure has no core to replace`() {
        val failure = RomResolution.Failure.Empty("game.gb")
        assertEquals(failure, failure.withCore(Core.MGBA))
    }

    @Test
    fun `the PlayStation 2 is played by the cores built on PCSX2`() {
        assertEquals(PCSX2_CORES, coresOf("ps2").toSet())
    }
}
