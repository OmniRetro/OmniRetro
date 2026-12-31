package dev.neolao.omniretro.companion

import dev.neolao.omniretro.update.Version
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

private const val OTHER_CRC = 0x12345678L

class DownloadVerdictTest {
    private val snes = COMPANION_CONSOLES.getValue("snes")
    private val release = CompanionRelease(Version(1, 0, 1), "https://example.org/a.companion", 100)

    private fun manifest(
        version: String = "1.0.1",
        crc: String = "777aac2f",
        api: Int = 1,
    ) = """{"api":$api,"version":"$version","games":[{"console":"supernintendo","crc":"$crc"}]}"""

    private fun verdict(
        downloaded: ByteArray,
        crc: Long = ZELDA_CRC,
    ) = verdictOn(downloaded, release, CompanionManifest.of(JSONObject(manifest("1.0.0"))), snes, crc)

    @Test
    fun `the announced version for this game is usable`() {
        assertEquals(DownloadVerdict.Usable, verdict(companionZip(manifest())))
    }

    @Test
    fun `a file that is cut or not a companion is unusable`() {
        assertEquals(DownloadVerdict.Unusable, verdict(companionZip(manifest()).copyOf(60)))
        assertEquals(DownloadVerdict.Unusable, verdict("<html>".toByteArray()))
    }

    @Test
    fun `another version than the announced one is unusable`() {
        assertEquals(DownloadVerdict.Unusable, verdict(companionZip(manifest(version = "1.0.0"))))
        assertEquals(DownloadVerdict.Unusable, verdict(companionZip(manifest(version = ""))))
    }

    @Test
    fun `a companion that is no longer for this game is unusable`() {
        assertEquals(DownloadVerdict.Unusable, verdict(companionZip(manifest(crc = "12345678"))))
    }

    @Test
    fun `a companion the player put by name beside another version of the game can be updated`() {
        assertEquals(DownloadVerdict.Usable, verdict(companionZip(manifest()), crc = OTHER_CRC))
    }

    @Test
    fun `a companion of a later format needs a newer app`() {
        assertEquals(DownloadVerdict.NeedsNewerApp, verdict(companionZip(manifest(api = 2))))
    }
}
