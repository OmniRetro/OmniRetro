package dev.neolao.omniretro.game

import dev.neolao.omniretro.rom.DiscFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException

class CrashMarkerTest {
    @get:Rule val temp = TemporaryFolder()

    private val marker =
        CrashMarker("gba", "MGBA", "/cache/rom/Pokémon = Ruby\n[é].gba", "Pokémon: Ruby\\Sapphire=\n#1", "launch-1")

    @Test
    fun `the library file name of the game survives the marker`() {
        val marker =
            CrashMarker("gba", "MGBA", "/cache/rom/Zelda (EU).gba", "Zelda", "launch-1", 7, "gba:1", "Zelda.zip")
        writeCrashMarker(temp.root, marker)
        assertEquals("Zelda.zip", readCrashMarker(temp.root)?.romName)
    }

    @Test
    fun `the files of a disc game survive the marker in order, none for a marker without one`() {
        val files =
            listOf(
                DiscFile("/disc/G.m3u", "file:///cache/disc/G.m3u"),
                DiscFile("/disc/G (Disc 1).chd", "content://tree/document/MM8%3Adisc\n1"),
                DiscFile("/disc/G (Disc 2).chd", "content://tree/document/MM8%3Adisc2"),
            )
        writeCrashMarker(temp.root, marker.copy(romPath = "/disc/G.m3u", discFiles = files))
        assertEquals(files, readCrashMarker(temp.root)?.discFiles)
        writeCrashMarker(temp.root, marker)
        assertEquals(emptyList<DiscFile>(), readCrashMarker(temp.root)?.discFiles)
    }

    @Test
    fun `the part of a file a disc game reads survives the marker, a marker without it reads the whole file`() {
        val files = listOf(DiscFile("/disc/G.cxi", "content://tree/document/G.cia", 0x2C40, 0x1234))
        writeCrashMarker(temp.root, marker.copy(romPath = "/disc/G.cxi", discFiles = files))
        assertEquals(files, readCrashMarker(temp.root)?.discFiles)

        val old =
            crashMarkerFile(temp.root).readLines().filterNot {
                it.startsWith("disc_offset_") ||
                    it.startsWith("disc_length_")
            }
        crashMarkerFile(temp.root).writeText(old.joinToString("\n"))
        assertEquals(
            listOf(DiscFile("/disc/G.cxi", "content://tree/document/G.cia")),
            readCrashMarker(temp.root)?.discFiles,
        )
    }

    @Test
    fun `the disc names of a disc game survive the marker in order, none for a marker without them`() {
        val names = listOf("G (Disc 2).cue", "Dr. G\u00e9 (Disc 1).chd")
        writeCrashMarker(temp.root, marker.copy(discNames = names))
        assertEquals(names, readCrashMarker(temp.root)?.discNames)
        writeCrashMarker(temp.root, marker)
        assertEquals(emptyList<String>(), readCrashMarker(temp.root)?.discNames)
    }

    @Test
    fun `the serial of the disc survives the marker, empty for a marker without one`() {
        writeCrashMarker(temp.root, marker.copy(serial = "SLES-54355"))
        assertEquals("SLES-54355", readCrashMarker(temp.root)?.serial)
        writeCrashMarker(temp.root, marker)
        assertEquals("", readCrashMarker(temp.root)?.serial)
    }

    @Test
    fun `reads back what was written, special characters included`() {
        writeCrashMarker(temp.root, marker)

        assertEquals(marker, readCrashMarker(temp.root))
    }

    @Test
    fun `reads none when no marker was written`() {
        assertNull(readCrashMarker(temp.root))
    }

    @Test
    fun `reads none from a corrupt marker`() {
        crashMarkerFile(temp.root).writeBytes(byteArrayOf(0x5c, 0x75, 0x7a, 0x00, 0x7f, -1))

        assertNull(readCrashMarker(temp.root))
    }

    @Test
    fun `reads none from a marker missing a field`() {
        crashMarkerFile(temp.root).writeText("system=gba\n")

        assertNull(readCrashMarker(temp.root))
    }

    @Test
    fun `clear removes the marker and is harmless without one`() {
        writeCrashMarker(temp.root, marker)

        clearCrashMarker(temp.root)
        clearCrashMarker(temp.root)

        assertNull(readCrashMarker(temp.root))
    }

    @Test
    fun `clears only the marker of its own launch`() {
        writeCrashMarker(temp.root, marker)

        clearOwnCrashMarker(temp.root, "launch-2")
        assertEquals(marker, readCrashMarker(temp.root))

        clearOwnCrashMarker(temp.root, "launch-1")
        assertNull(readCrashMarker(temp.root))
    }

    @Test
    fun `kills the game process only when no screen is left and the last one finishes`() {
        assertTrue(shouldKillGameProcess(liveScreens = 0, finishing = true))
        assertFalse(shouldKillGameProcess(liveScreens = 1, finishing = true))
        assertFalse(shouldKillGameProcess(liveScreens = 0, finishing = false))
    }

    @Test
    fun `a failed write leaves the previous marker whole and no temp file`() {
        writeCrashMarker(temp.root, marker)
        val tempPath = temp.root.resolve("game-running.properties.tmp")
        tempPath.mkdir()

        assertThrows(IOException::class.java) { writeCrashMarker(temp.root, marker.copy(saveBaseName = "Other")) }

        assertEquals(marker, readCrashMarker(temp.root))
        assertEquals(listOf("game-running.properties"), temp.root.list()!!.toList())
    }

    private val launched = marker.copy(pid = 4242)

    @Test
    fun `shows the crash screen only for a marker`() {
        assertTrue(showCrashScreen(marker, gameExits = null))
        assertFalse(showCrashScreen(null, gameExits = null))
    }

    private fun screenAfterExit(reason: Int) = showCrashScreen(launched, listOf(GameExit(4242, reason)))

    @Test
    fun `shows the crash screen after a java crash, a native crash or an ANR`() {
        assertTrue(screenAfterExit(4))
        assertTrue(screenAfterExit(5))
        assertTrue(screenAfterExit(6))
    }

    @Test
    fun `shows no crash screen after a force stop`() {
        assertFalse(screenAfterExit(10))
    }

    @Test
    fun `shows the crash screen after a game in sight ended by itself, by a signal or for lack of memory`() {
        assertTrue(screenAfterExit(1))
        assertTrue(screenAfterExit(2))
        assertTrue(screenAfterExit(3))
    }

    @Test
    fun `shows no crash screen after an update of the app`() {
        assertFalse(screenAfterExit(16))
    }

    @Test
    fun `looks again only while the process of a marked game is still there`() {
        assertTrue(waitsForGameEnd(launched, gameProcessRunning = true))
        assertFalse(waitsForGameEnd(launched, gameProcessRunning = false))
        assertFalse(waitsForGameEnd(null, gameProcessRunning = true))
    }

    @Test
    fun `shows the crash screen when only the exit of an earlier game process is recorded`() {
        assertTrue(showCrashScreen(launched, listOf(GameExit(1111, 10))))
    }

    @Test
    fun `shows the crash screen when no exit is recorded yet`() {
        assertTrue(showCrashScreen(launched, emptyList()))
    }

    @Test
    fun `reads the pid back`() {
        writeCrashMarker(temp.root, launched)

        assertEquals(4242, readCrashMarker(temp.root)?.pid)
    }

    @Test
    fun `shows the crash screen for a marker without a pid`() {
        writeCrashMarker(temp.root, launched)
        val file = crashMarkerFile(temp.root)
        file.writeText(file.readLines().filterNot { it.startsWith("pid") }.joinToString("\n"))

        assertEquals(0, readCrashMarker(temp.root)?.pid)
        assertTrue(showCrashScreen(readCrashMarker(temp.root), listOf(GameExit(1111, 10))))
    }

    @Test
    fun `reads back the game key, and none for a marker written without one`() {
        val keyed = marker.copy(gameKey = "gba:0badf00d")
        writeCrashMarker(temp.root, keyed)
        assertEquals("gba:0badf00d", readCrashMarker(temp.root)?.gameKey)

        writeCrashMarker(temp.root, marker)
        assertNull(readCrashMarker(temp.root)?.gameKey)
    }

    private fun titled(title: String?) =
        CrashMarker("arcade", "FBNEO", "/cache/rom/sf2ce.zip", "sf2ce", "launch-1", 7, "arcade:1", "sf2ce.zip", title)

    @Test
    fun `the library title survives the marker and is the shown name`() {
        writeCrashMarker(temp.root, titled("Street Fighter II': Champion Edition (USA 920313)"))

        val read = readCrashMarker(temp.root)

        assertEquals("Street Fighter II': Champion Edition (USA 920313)", read?.gameTitle)
        assertEquals("Street Fighter II': Champion Edition (USA 920313)", read?.shownName)
    }

    @Test
    fun `an accented title survives the marker unchanged`() {
        writeCrashMarker(temp.root, titled("Pokémon"))

        assertEquals("Pokémon", readCrashMarker(temp.root)?.gameTitle)
    }

    @Test
    fun `a marker written without a title reads none and shows the file name`() {
        crashMarkerFile(temp.root).writeText(
            "system=gba\ncore=MGBA\nrom_path=/cache/rom/Zelda.gba\ngame_name=Zelda\nlaunch_id=launch-1\n",
        )

        val read = readCrashMarker(temp.root)

        assertNull(read?.gameTitle)
        assertEquals("Zelda", read?.shownName)
    }

    @Test
    fun `a marker missing a required field is ignored even with a title`() {
        crashMarkerFile(temp.root).writeText("system=gba\ngame_title=Zelda\n")

        assertNull(readCrashMarker(temp.root))
    }
}
