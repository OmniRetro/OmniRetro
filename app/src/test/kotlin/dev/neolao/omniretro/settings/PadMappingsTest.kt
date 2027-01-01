package dev.neolao.omniretro.settings

import dev.neolao.omniretro.gamepad.Assignment
import dev.neolao.omniretro.gamepad.PadMapping
import dev.neolao.omniretro.gamepad.Role
import dev.neolao.omniretro.gamepad.generalMapping
import dev.neolao.omniretro.rom.KNOWN_SYSTEMS
import dev.neolao.omniretro.touch.PadButton
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private val A = Role.Game(PadButton.A)
private val B = Role.Game(PadButton.B)

private val DEFAULT =
    PadMapping(linkedMapOf(A to 96, B to 97, Role.Pause to 4, Role.FastForward to 105, Role.Rewind to null))

class PadMappingsTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private fun gba(default: PadMapping = DEFAULT) = PadMappings(file, "gba") { default }

    private val file by lazy { SettingsFile(tmp.root.resolve("s.properties")) { emptyMap() } }

    @Test
    fun `a pad never edited has the default mapping and is not listed`() {
        val mappings = gba()
        assertEquals(DEFAULT, mappings.mapping("Pad"))
        assertEquals(emptyList<String>(), mappings.padNames())
    }

    @Test
    fun `an assignment is stored and read back`() {
        val mappings = gba()
        val result = mappings.assign("Pad", A, 110)
        assertEquals(Assignment.Done(PadMapping(DEFAULT.inputs + (A to 110))), result)
        assertEquals(110, gba().mapping("Pad").inputs[A])
        assertEquals(listOf("Pad"), mappings.padNames())
    }

    @Test
    fun `the first edit keeps the whole table so a later default never moves a button`() {
        gba().assign("Pad", A, 110)
        val laterDefault = PadMapping(DEFAULT.inputs + (Role.FastForward to 104))
        assertEquals(105, gba(laterDefault).mapping("Pad").inputs[Role.FastForward])
    }

    @Test
    fun `a taken input changes nothing and names its role`() {
        val mappings = gba()
        assertEquals(Assignment.Taken(B), mappings.assign("Pad", A, 97))
        assertEquals(emptyList<String>(), mappings.padNames())
    }

    @Test
    fun `swap and clear are stored`() {
        val mappings = gba()
        mappings.swap("Pad", A, 97)
        mappings.clear("Pad", Role.FastForward)
        val stored = mappings.mapping("Pad")
        assertEquals(97, stored.inputs[A])
        assertEquals(96, stored.inputs[B])
        assertNull(stored.inputs[Role.FastForward])
    }

    @Test
    fun `pads and consoles are independent and names are trimmed`() {
        val mappings = gba()
        mappings.assign(" Pad ", A, 110)
        assertEquals(110, mappings.mapping("Pad").inputs[A])
        assertEquals(96, mappings.mapping("Other").inputs[A])
        assertEquals(96, PadMappings(file, "snes") { DEFAULT }.mapping("Pad").inputs[A])
    }

    @Test
    fun `reset forgets only that pad`() {
        val mappings = gba()
        mappings.assign("One", A, 110)
        mappings.assign("Two", A, 111)
        mappings.reset("One")
        assertEquals(listOf("Two"), mappings.padNames())
        assertEquals(96, mappings.mapping("One").inputs[A])
    }

    @Test
    fun `an unreadable stored value reads as the default`() {
        file.set("gamepad_mapping_v1_gba", "###")
        assertEquals(DEFAULT, gba().mapping("Pad"))
    }

    @Test
    fun `the legacy shortcut settings are left alone`() {
        file.set("fast_forward_button", "l2")
        gba().assign("Pad", A, 110)
        assertEquals("l2", file.get("fast_forward_button"))
        assertNull(file.get("rewind_button"))
    }

    @Test
    fun `a pause chord is stored per pad and read back, the roles untouched`() {
        val chorded = PadMapping(DEFAULT.inputs, 109 to 108)
        val mappings = gba(chorded)
        mappings.setPauseChord("Pad", 103 to 102)
        assertEquals(103 to 102, gba(chorded).mapping("Pad").pauseChord)
        assertEquals(DEFAULT.inputs, gba(chorded).mapping("Pad").inputs)
        assertEquals(109 to 108, gba(chorded).mapping("Other").pauseChord)
    }

    @Test
    fun `a chord on the key of a shortcut clears that shortcut and keeps the other roles`() {
        val onStart = PadMapping(DEFAULT.inputs + (Role.Rewind to 108) + (A to 120), 103 to 102)
        val mappings = gba(onStart)
        mappings.assign("Pad", A, 121)
        mappings.setPauseChord("Pad", 109 to 108)
        val stored = gba(onStart).mapping("Pad")
        assertEquals(109 to 108, stored.pauseChord)
        assertEquals(DEFAULT.inputs + (A to 121) + (Role.Rewind to null), stored.inputs)
    }

    private fun general() =
        PadMappings(file, "general") {
            generalMapping(fastForward = 105, rewind = 104, dsScreen = null)
        }

    private fun console(system: String) = consolePadMappings(file, general(), system, rewindEnabled = false)

    @Test
    fun `a console follows the general table of the pad until it is edited`() {
        general().swap("Pad", A, 97)
        assertEquals(97, console("gba").mapping("Pad").inputs[A])
        assertEquals(97, console("nes").mapping(" Pad ").inputs[A])
        assertEquals(96, console("gba").mapping("Other").inputs[A])
    }

    @Test
    fun `a console that was edited no longer follows the general table, until it is reset`() {
        console("gba").assign("Pad", A, 110)
        general().assign("Pad", B, 111)
        assertEquals(110, console("gba").mapping("Pad").inputs[A])
        assertEquals(97, console("gba").mapping("Pad").inputs[B])
        console("gba").reset("Pad")
        assertEquals(96, console("gba").mapping("Pad").inputs[A])
        assertEquals(111, console("gba").mapping("Pad").inputs[B])
    }

    @Test
    fun `no console has the id of the general tables`() {
        assertEquals(false, "general" in KNOWN_SYSTEMS)
    }
}
