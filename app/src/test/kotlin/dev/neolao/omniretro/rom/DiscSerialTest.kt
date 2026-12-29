package dev.neolao.omniretro.rom

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.EOFException

class DiscSerialTest {
    private fun imageOf(volume: ByteArray): DiscImage = checkNotNull(openDiscImage("v.iso", CountingFile(volume).open))

    private fun psxSerial(
        vararg files: Pair<String, String>,
        fillers: Int = 0,
    ): String {
        val volume = isoVolume(files.map { it.first to it.second.toByteArray() }, fillers)
        return discSerial("psx", imageOf(volume))
    }

    private fun cnf(text: String) = arrayOf("SYSTEM.CNF;1" to text)

    @Test
    fun `reads a PlayStation serial from the BOOT line with a root path and version`() {
        assertEquals("SLUS-01234", psxSerial(*cnf("BOOT = cdrom:\\SLUS_012.34;1\r\nTCB = 4\r\n")))
    }

    @Test
    fun `reads a PlayStation serial without backslash or version`() {
        assertEquals("SLUS-01234", psxSerial(*cnf("BOOT = cdrom:SLUS_012.34\n")))
    }

    @Test
    fun `reads a PlayStation serial of a file in a folder`() {
        assertEquals("SLES-00581", psxSerial(*cnf("BOOT = cdrom:\\GAME\\SLES_005.81;1\n")))
    }

    @Test
    fun `reads a PlayStation serial with spaces around the equal sign and lower case`() {
        assertEquals("SLPS-00012", psxSerial(*cnf("  boot   =   cdrom:\\slps_000.12;1  \n")))
        assertEquals("SCUS-94163", psxSerial(*cnf("BOOT=cdrom:\\SCUS_941.63;1")))
    }

    @Test
    fun `ignores the BOOT2 line`() {
        assertEquals("", psxSerial(*cnf("BOOT2 = cdrom:\\SLUS_999.99;1\n")))
    }

    @Test
    fun `reads the BOOT line after other lines`() {
        assertEquals(
            "SLUS-01234",
            psxSerial(*cnf("TCB = 4\nBOOT2 = cdrom:\\SLUS_999.99;1\nBOOT = cdrom:\\SLUS_012.34;1\n")),
        )
    }

    @Test
    fun `falls back to the first root file named like a serial when SYSTEM_CNF is missing`() {
        assertEquals("SCES-10001", psxSerial("README.TXT;1" to "x", "SCES_100.01;1" to "x", "SLUS_012.34;1" to "x"))
    }

    @Test
    fun `falls back to the file name when SYSTEM_CNF has no BOOT line`() {
        assertEquals("SLUS-01234", psxSerial("SYSTEM.CNF;1" to "TCB = 4\n", "SLUS_012.34;1" to "x"))
    }

    @Test
    fun `finds SYSTEM_CNF whatever its case and in the second sector of the root directory`() {
        assertEquals("SLUS-01234", psxSerial("system.cnf;1" to "BOOT = cdrom:\\SLUS_012.34;1", fillers = 80))
    }

    @Test
    fun `gives no serial for a PlayStation disc without one`() {
        assertEquals("", psxSerial("README.TXT;1" to "x"))
        assertEquals("", psxSerial(*cnf("BOOT = cdrom:\\GAME.EXE;1\n")))
    }

    @Test
    fun `gives no serial when the image has no volume`() {
        assertEquals("", discSerial("psx", imageOf(ByteArray(2048 * 40))))
    }

    @Test
    fun `reads a PSP serial from UMD_DATA_BIN`() {
        val volume = isoVolume(listOf("UMD_DATA.BIN;1" to "ULUS10041|0000|1.00|".toByteArray()))

        assertEquals("ULUS-10041", discSerial("psp", imageOf(volume)))
        val hyphenated = isoVolume(listOf("UMD_DATA.BIN;1" to "ULUS-10041|0000|1.00|".toByteArray()))
        assertEquals("ULUS-10041", discSerial("psp", imageOf(hyphenated)))
    }

    @Test
    fun `reads a PSP serial from a file named in lower case`() {
        val volume = isoVolume(listOf("umd_data.bin" to "NPJH50123|0000".toByteArray()))

        assertEquals("NPJH-50123", discSerial("psp", imageOf(volume)))
    }

    @Test
    fun `gives no serial for a PSP disc without UMD_DATA_BIN or with other text`() {
        assertEquals("", discSerial("psp", imageOf(isoVolume(listOf("A;1" to byteArrayOf(1))))))
        assertEquals("", discSerial("psp", imageOf(isoVolume(listOf("UMD_DATA.BIN;1" to "hello".toByteArray())))))
    }

    private fun segaCdVolume(
        signature: String,
        product: String,
    ): ByteArray {
        val volume = ByteArray(2048 * 20)
        "SEGADISCSYSTEM  ".toByteArray().copyInto(volume, 0)
        signature.toByteArray().copyInto(volume, 0x100)
        product.toByteArray().copyInto(volume, 0x180)
        return volume
    }

    @Test
    fun `reads a Sega CD product number with its version`() {
        assertEquals("MK-4407-00", discSerial("segacd", imageOf(segaCdVolume("SEGA MEGA DRIVE ", "GM MK-4407 -00  "))))
        assertEquals("T-93175-00", discSerial("segacd", imageOf(segaCdVolume("SEGA GENESIS    ", "GM T-93175 -00  "))))
    }

    @Test
    fun `reads a Sega CD product number from a raw mode 1 image`() {
        val frames = rawFrames(segaCdVolume("SEGA MEGA DRIVE ", "GM T-95035 -05  "), 1)

        assertEquals(
            "T-95035-05",
            discSerial("segacd", checkNotNull(openDiscImage("a.bin", CountingFile(frames).open))),
        )
    }

    @Test
    fun `reads a Sega CD product number without a version`() {
        assertEquals("G-6026", discSerial("segacd", imageOf(segaCdVolume("SEGA MEGA DRIVE ", "GM G-6026      "))))
    }

    @Test
    fun `gives no serial for a Sega CD sector without the SEGA signature`() {
        assertEquals("", discSerial("segacd", imageOf(segaCdVolume("NOT A SEGA DISC ", "GM MK-4407 -00  "))))
    }

    private fun dreamcastTrack(
        signature: String,
        product: String,
    ): ByteArray {
        val track = ByteArray(2048 * 2) { ' '.code.toByte() }
        signature.toByteArray().copyInto(track)
        product.toByteArray().copyInto(track, 0x40)
        return track
    }

    @Test
    fun `reads a Dreamcast product number without its separators`() {
        assertEquals(
            "T38706M",
            discSerial("dreamcast", imageOf(dreamcastTrack("SEGA SEGAKATANA ", "T-38706M  V1.000"))),
        )
        assertEquals(
            "MK5105950",
            discSerial("dreamcast", imageOf(dreamcastTrack("SEGA SEGAKATANA ", "MK-5105950V1.0"))),
        )
        assertEquals("T8101D50", discSerial("dreamcast", imageOf(dreamcastTrack("SEGA SEGAKATANA ", "T-8101D 50V1.0"))))
        assertEquals("", discSerial("dreamcast", imageOf(dreamcastTrack("SEGA MEGA DRIVE ", "T-38706M  V1.000"))))
    }

    @Test
    fun `reads the header of a Dreamcast chd at the start of its high-density area`() {
        val image = checkNotNull(openDiscImage("a.chd", CountingFile(resourceBytes("dreamcast.chd")).open))

        assertEquals("MK5105950", discSerial("dreamcast", image))
        assertEquals("GD AREA alpha".take(7), String(checkNotNull(image.userData(29)), 0, 7))
    }

    @Test
    fun `finds the header of a Dreamcast disc in its third track, or in its only one`() {
        assertEquals(2, headerTrackOf("dreamcast", 3))
        assertEquals(2, headerTrackOf("dreamcast", 20))
        assertEquals(0, headerTrackOf("dreamcast", 1))
        assertEquals(0, headerTrackOf("psx", 12))
    }

    @Test
    fun `reads serials for exactly PlayStation, PlayStation 2, Sega CD, PSP, GameCube, Dreamcast and Nintendo 3DS`() {
        assertEquals(setOf("psx", "ps2", "segacd", "psp", "gamecube", "dreamcast", "3ds"), SERIAL_SYSTEMS)
    }

    private fun ps2Serial(
        vararg files: Pair<String, String>,
        name: String = "v.iso",
    ): String {
        val volume = isoVolume(files.map { it.first to it.second.toByteArray() })
        return discSerial("ps2", checkNotNull(openDiscImage(name, CountingFile(volume).open)))
    }

    @Test
    fun `reads a PlayStation 2 serial from the BOOT2 line`() {
        assertEquals("SLES-54355", ps2Serial(*cnf("BOOT2 = cdrom0:\\SLES_543.55;1\r\nVER = 1.00\r\n")))
        assertEquals("SLUS-20001", ps2Serial(*cnf("boot2=cdrom0:\\slus_200.01;1")))
    }

    @Test
    fun `prefers the BOOT2 line of a PlayStation 2 disc to the BOOT line of a dual-format one`() {
        val text = "BOOT = cdrom:\\SLUS_012.34;1\nBOOT2 = cdrom0:\\SLUS_200.01;1\n"

        assertEquals("SLUS-20001", ps2Serial(*cnf(text)))
    }

    @Test
    fun `reads the BOOT line of a PlayStation 2 disc that has no BOOT2 line`() {
        assertEquals("SLUS-01234", ps2Serial(*cnf("BOOT = cdrom:\\SLUS_012.34;1\n")))
    }

    @Test
    fun `reads a PlayStation 2 serial from the first root file named like one when SYSTEM_CNF has none`() {
        assertEquals("SLES-54355", ps2Serial("SYSTEM.CNF;1" to "VER = 1.00\n", "SLES_543.55;1" to "x"))
        assertEquals("", ps2Serial("README.TXT;1" to "x"))
    }

    @Test
    fun `reads the serial of a PlayStation 2 DVD from its CHD`() {
        val image = checkNotNull(openDiscImage("a.chd", CountingFile(resourceBytes("ps2-dvd.chd")).open))

        assertEquals("SLES-54355", discSerial("ps2", image))
    }

    @Test
    fun `reads a serial from a big image reading only a few kilobytes`() {
        val frames = ByteArray(2352 * 20_000)
        val volume = isoVolume(listOf("SYSTEM.CNF;1" to "BOOT = cdrom:\\SLUS_012.34;1".toByteArray()))
        for (sector in listOf(0, 16, 18)) {
            putRawFrame(frames, sector, 2, volume.copyOfRange(sector * 2048, sector * 2048 + 2048))
        }
        putRawFrame(frames, 20, 2, volume.copyOfRange(20 * 2048, 21 * 2048))
        val file = CountingFile(frames)

        val serial = discSerial("psx", checkNotNull(openDiscImage("big.bin", file.open)))

        assertEquals("SLUS-01234", serial)
        assert(file.bytesRead < 20_000) { "read ${file.bytesRead}" }
    }

    @Test
    fun `reads PlayStation, PSP and Sega CD serials from the CHD files`() {
        val psx = checkNotNull(openDiscImage("a.chd", CountingFile(resourceBytes("psx-cdlz.chd")).open))
        val psp = checkNotNull(openDiscImage("a.chd", CountingFile(resourceBytes("psp.chd")).open))
        val segaCd = checkNotNull(openDiscImage("a.chd", CountingFile(resourceBytes("segacd-mode1.chd")).open))
        val cooked = checkNotNull(openDiscImage("a.chd", CountingFile(resourceBytes("segacd-2048.chd")).open))

        assertEquals("SLUS-01234", discSerial("psx", psx))
        assertEquals("ULUS-10041", discSerial("psp", psp))
        assertEquals("MK-4407-00", discSerial("segacd", segaCd))
        assertEquals("MK-4407-00", discSerial("segacd", cooked))
    }

    @Test
    fun `reads the serial of every CHD codec and hunk size but gives none for the FLAC one`() {
        for (name in listOf(
            "psx-cdzl.chd",
            "psx-none.chd",
            "psx-cdfl.chd",
            "psx-hunk-2-frames.chd",
            "psx-hunk-27-frames.chd",
        )) {
            val image = openDiscImage(name, CountingFile(resourceBytes(name)).open)
            val expected = if (name == "psx-cdfl.chd") "" else "SLUS-01234"

            assertEquals(name, expected, image?.let { discSerial("psx", it) } ?: "")
        }
    }

    private val smash = gameCubeHeader("GALE01")

    private fun gameCubeCode(
        name: String,
        bytes: ByteArray,
    ): String? = openDiscImage(name, CountingFile(bytes).open)?.let { discSerial("gamecube", it) }

    @Test
    fun `reads the game code of a GameCube disc from its id`() {
        assertEquals("GALE", gameCubeCode("g.iso", smash))
        assertEquals("GALE", gameCubeCode("g.gcm", smash))
        assertEquals("G4BE", gameCubeCode("g.iso", gameCubeHeader("G4BE01")))
    }

    @Test
    fun `reads the game code of a ciso and an rvz`() {
        assertEquals("GALE", gameCubeCode("g.ciso", cisoOf(smash)))
        assertEquals("GALE", gameCubeCode("g.rvz", rvzOf(smash)))
    }

    @Test
    fun `gives no game code without the disc magic or with an id of other characters`() {
        assertEquals("", gameCubeCode("g.iso", gameCubeHeader("GALE01", magic = 0)))
        assertEquals("", gameCubeCode("g.iso", gameCubeHeader("gale01")))
        assertEquals("", gameCubeCode("g.iso", ByteArray(2048)))
        assertEquals("", gameCubeCode("g.rvz", rvzOf(gameCubeHeader("GALE01", magic = 1))))
    }

    @Test
    fun `reads no image from a ciso or rvz that is another file or has no first block`() {
        assertNull(openDiscImage("g.ciso", CountingFile(smash).open))
        assertNull(openDiscImage("g.ciso", CountingFile(cisoOf(smash, present = 0)).open))
        assertNull(openDiscImage("g.ciso", CountingFile(cisoOf(smash, blockSize = 1024)).open))
        assertNull(openDiscImage("g.rvz", CountingFile(smash).open))
        assertNull(openDiscImage("g.rvz", CountingFile(rvzOf(smash, "XXX\u0001")).open))
    }

    @Test
    fun `reads the serial of every image extension a system titled by serial plays in place, but the listed ones`() {
        val unreadable = setOf("gcz", "cso", "cue", "gdi", "cdi", "m3u", "pbp")
        for (system in SERIAL_SYSTEMS - THREE_DS_SYSTEM) {
            val inPlace = checkNotNull(platformOfSystem(system)).inPlaceExtensions
            assertEquals(system, emptySet<String>(), inPlace - unreadable - DISC_IMAGE_EXTENSIONS)
        }
    }

    @Test
    fun `fails with an end of file when a GameCube image ends before its header`() {
        assertThrows(EOFException::class.java) { gameCubeCode("g.iso", smash.copyOf(100)) }
        assertThrows(EOFException::class.java) { gameCubeCode("g.ciso", cisoOf(smash).copyOf(0x8000 + 10)) }
        assertThrows(EOFException::class.java) { gameCubeCode("g.rvz", rvzOf(smash).copyOf(0x60)) }
    }

    @Test
    fun `reads a GameCube game code from a big ciso reading only a few kilobytes`() {
        val file = CountingFile(cisoOf(smash) + ByteArray(5_000_000))

        assertEquals("GALE", discSerial("gamecube", checkNotNull(openDiscImage("big.ciso", file.open))))
        assert(file.bytesRead < 100_000) { "read ${file.bytesRead}" }
    }
}
