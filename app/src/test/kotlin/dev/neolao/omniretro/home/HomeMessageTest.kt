package dev.neolao.omniretro.home

import dev.neolao.omniretro.rom.Ps2BiosProblem
import dev.neolao.omniretro.rom.Ps2BiosRefusal
import dev.neolao.omniretro.rom.RomResolution.Failure
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeMessageTest {
    @Test
    fun `goes away once a BIOS folder is chosen when a BIOS is missing`() {
        val failure = Failure.MissingBios("game.gba", listOf("gba_bios.bin"))

        assertNull(homeMessageOf(failure, "Needs a BIOS").afterBiosFolderChosen())
    }

    @Test
    fun `goes away once a BIOS folder is chosen when the BIOS is the wrong version`() {
        val failure = Failure.WrongVersionBios("game.gba", listOf("gba_bios.bin"))

        assertNull(homeMessageOf(failure, "Wrong BIOS").afterBiosFolderChosen())
    }

    @Test
    fun `goes away once a BIOS folder is chosen when the PlayStation 2 has no BIOS folder`() {
        val failure = Failure.Ps2Bios("game.iso", Ps2BiosProblem.NoFolder)

        assertNull(homeMessageOf(failure, "No folder").afterBiosFolderChosen())
    }

    @Test
    fun `goes away once a BIOS folder is chosen when the PlayStation 2 finds no BIOS`() {
        val failure = Failure.Ps2Bios("game.iso", Ps2BiosProblem.NoneFound)

        assertNull(homeMessageOf(failure, "None found").afterBiosFolderChosen())
    }

    @Test
    fun `goes away once a BIOS folder is chosen when the PlayStation 2 folder is unreadable`() {
        val failure = Failure.Ps2Bios("game.iso", Ps2BiosProblem.FolderUnreadable)

        assertNull(homeMessageOf(failure, "Unreadable").afterBiosFolderChosen())
    }

    @Test
    fun `goes away once a BIOS folder is chosen when the only PlayStation 2 BIOS is refused`() {
        val failure = Failure.Ps2Bios("game.iso", Ps2BiosProblem.OnlyRefused("x.bin", Ps2BiosRefusal.TooSmall))

        assertNull(homeMessageOf(failure, "Refused").afterBiosFolderChosen())
    }

    @Test
    fun `stays with its text when the PlayStation 2 BIOS could not be copied`() {
        val message = homeMessageOf(Failure.Ps2Bios("game.iso", Ps2BiosProblem.CopyFailed), "Copy failed")

        assertEquals(HomeMessage("Copy failed"), message.afterBiosFolderChosen())
    }

    @Test
    fun `stays with its text when a parent romset is missing`() {
        val message = homeMessageOf(Failure.MissingParent("clone.zip", "parent.zip"), "Needs parent")

        assertEquals(HomeMessage("Needs parent"), message.afterBiosFolderChosen())
    }

    @Test
    fun `stays with its text when Vulkan is missing`() {
        val message = homeMessageOf(Failure.NeedsVulkan("game.iso", "ps2"), "Needs Vulkan")

        assertEquals("Needs Vulkan", message.afterBiosFolderChosen()?.text)
    }

    @Test
    fun `stays with its text when the file is unsupported`() {
        val message = homeMessageOf(Failure.Unsupported("game.xyz"), "Unsupported")

        assertEquals("Unsupported", message.afterBiosFolderChosen()?.text)
    }

    @Test
    fun `stays when it was not made from a failure`() {
        val message = HomeMessage("Shortcut is gone")

        assertEquals(message, message.afterBiosFolderChosen())
    }

    @Test
    fun `stays none when there was no message`() {
        val none: HomeMessage? = null

        assertNull(none.afterBiosFolderChosen())
    }
}
