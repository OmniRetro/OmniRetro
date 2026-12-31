package dev.neolao.omniretro.home.bedroom

import dev.neolao.omniretro.rom.KNOWN_SYSTEMS
import dev.neolao.omniretro.rom.ScreenKind
import dev.neolao.omniretro.rom.screenOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class GameDeviceTest {
    @Test
    fun `every system has a device`() {
        for (system in KNOWN_SYSTEMS) {
            deviceOf(system)
        }
    }

    @Test
    fun `the tables hold no other system`() {
        val handhelds = KNOWN_SYSTEMS.filter { screenOf(it) == ScreenKind.Handheld }.toSet()

        assertEquals(handhelds, HANDHELD_PHOTOS.keys)
        assertEquals(KNOWN_SYSTEMS.toSet() - handhelds - "arcade", HOME_CONSOLE_YEARS.keys)
    }

    @Test
    fun `a television is of the year of its console`() {
        assertEquals(TelevisionModel.Wooden, televisionOf(1982))
        assertEquals(TelevisionModel.Dark, televisionOf(1983))
        assertEquals(TelevisionModel.Dark, televisionOf(1993))
        assertEquals(TelevisionModel.Silver, televisionOf(1994))
        assertEquals(GameDevice.Television(TelevisionModel.Wooden), deviceOf("atari2600"))
        assertEquals(GameDevice.Television(TelevisionModel.Dark), deviceOf("snes"))
        assertEquals(GameDevice.Television(TelevisionModel.Silver), deviceOf("psx"))
        assertEquals(GameDevice.ArcadeCabinet, deviceOf("arcade"))
    }

    @Test
    fun `only a tall handheld stands behind the furniture`() {
        assertTrue(standsBehind(deviceOf("gb")))
        assertTrue(standsBehind(deviceOf("gbc")))
        assertFalse(standsBehind(deviceOf("gba")))
        assertFalse(standsBehind(deviceOf("nds")))
        assertFalse(standsBehind(deviceOf("nes")))
        assertFalse(standsBehind(deviceOf("arcade")))
    }

    @Test
    fun `the screens are inside their photo, in the order of the corners`() {
        for ((system, photo) in HANDHELD_PHOTOS) {
            for (screen in photo.screens) {
                assertTrue(system, screen.all.all { it.x in 0f..1f && it.y in 0f..1f })
                assertTrue(system, screen.topLeft.x < screen.topRight.x && screen.bottomLeft.x < screen.bottomRight.x)
                assertTrue(system, screen.topLeft.y < screen.bottomLeft.y && screen.topRight.y < screen.bottomRight.y)
            }
        }
    }

    @Test
    fun `the size of a photo is the one of its file`() {
        for ((system, photo) in HANDHELD_PHOTOS) {
            assertEquals(system, photo.width to photo.height, sizeOfWebp(File("src/main/assets/consoles/$system.webp")))
        }
    }

    @Test
    fun `a handheld stands by its screens and its sides`() {
        assertEquals(HandheldShape.Folding, HANDHELD_PHOTOS.getValue("nds").shape)
        assertEquals(HandheldShape.Upright, HANDHELD_PHOTOS.getValue("gb").shape)
        assertEquals(HandheldShape.Wide, HANDHELD_PHOTOS.getValue("gba").shape)
    }

    @Test
    fun `the middle and the tilt of a photo come from its screens`() {
        val level = ScreenCorners(Corner(0.2f, 0.2f), Corner(0.6f, 0.2f), Corner(0.6f, 0.4f), Corner(0.2f, 0.4f))
        assertEquals(Corner(0.4f, 0.3f), HandheldPhoto(200, 100, listOf(level)).centre)
        assertEquals(0f, HandheldPhoto(200, 100, listOf(level)).tilt, 0.001f)

        // The right end is 50 pixels lower than the left one, 50 pixels away: turned clockwise by half a right angle.
        val leaning = level.copy(topLeft = Corner(0.25f, 0f), topRight = Corner(0.5f, 0.5f))
        assertEquals(45f, HandheldPhoto(200, 100, listOf(leaning)).tilt, 0.001f)
    }

    @Test
    fun `only a tall picture on two screens is cut in two`() {
        assertTrue(HANDHELD_PHOTOS.getValue("nds").isStacked(256f / 384))
        assertFalse(HANDHELD_PHOTOS.getValue("nds").isStacked(256f / 192))
        assertFalse(HANDHELD_PHOTOS.getValue("ws").isStacked(144f / 224))
    }

    /** The size in the header of an extended WebP file: each side less one, on three bytes. */
    private fun sizeOfWebp(file: File): Pair<Int, Int> {
        val bytes = file.readBytes()
        assertEquals("VP8X", String(bytes, 12, 4, Charsets.US_ASCII))
        return sideAt(bytes, 24) to sideAt(bytes, 27)
    }

    private fun sideAt(
        bytes: ByteArray,
        offset: Int,
    ): Int {
        var side = 1
        for (index in 0 until 3) {
            side += (bytes[offset + index].toInt() and 0xFF) shl (8 * index)
        }
        return side
    }
}
