package dev.neolao.omniretro.folder

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile

class FileFolderTest {
    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun `finds only the exact name`() {
        File(tmp.root, "Game.srm").writeBytes(byteArrayOf(1))
        val folder = FileFolder(tmp.root)
        assertEquals("Game.srm", folder.find("Game.srm")?.name)
        assertNull(folder.find("game.srm"))
        assertNull(folder.find("Game.srm.bak"))
    }

    @Test
    fun `find gives the modification time of the file`() {
        val file = File(tmp.root, "Game.srm")
        file.writeBytes(byteArrayOf(1))
        file.setLastModified(1_700_000_000_000L)
        assertEquals(1_700_000_000_000L, FileFolder(tmp.root).find("Game.srm")?.modified)
    }

    @Test
    fun `creates a subfolder only when asked`() {
        val folder = FileFolder(tmp.root)
        assertNull(folder.subfolder("gba", create = false))
        assertTrue(folder.subfolder("gba", create = true) != null)
        assertTrue(File(tmp.root, "gba").isDirectory)
        assertTrue(folder.subfolder("gba", create = false) != null)
    }

    @Test
    fun `writes then reads the same bytes`() {
        val folder = FileFolder(tmp.root)
        val entry = folder.create("a.srm")
        folder.writeSynced(entry, byteArrayOf(4, 5, -1))
        assertArrayEquals(byteArrayOf(4, 5, -1), folder.read(folder.find("a.srm")!!))
    }

    @Test
    fun `rename refuses to overwrite an existing file`() {
        File(tmp.root, "a").writeBytes(byteArrayOf(1))
        File(tmp.root, "b").writeBytes(byteArrayOf(2))
        val folder = FileFolder(tmp.root)
        try {
            folder.rename(folder.find("a")!!, "b")
            throw AssertionError("expected IOException")
        } catch (expected: IOException) {
            assertArrayEquals(byteArrayOf(2), File(tmp.root, "b").readBytes())
            assertArrayEquals(byteArrayOf(1), File(tmp.root, "a").readBytes())
        }
    }

    @Test
    fun `rename returns the name given`() {
        File(tmp.root, "a").writeBytes(byteArrayOf(1))
        val folder = FileFolder(tmp.root)
        assertEquals("c", folder.rename(folder.find("a")!!, "c"))
        assertTrue(File(tmp.root, "c").exists())
    }

    @Test
    fun `listing a folder that is not a directory fails`() {
        val notADir = tmp.newFile("f")
        try {
            FileFolder(notADir).find("x")
            throw AssertionError("expected IOException")
        } catch (expected: IOException) {
            assertTrue(notADir.isFile)
        }
    }

    @Test
    fun `deletes an empty subfolder`() {
        File(tmp.root, "empty").mkdir()
        val folder = FileFolder(tmp.root)
        folder.deleteFolder("empty")
        assertNull(folder.subfolder("empty", create = false))
    }

    @Test
    fun `refuses to delete a subfolder that holds a file`() {
        File(tmp.root, "full").mkdir()
        File(tmp.root, "full/a.bin").writeBytes(byteArrayOf(1))
        val folder = FileFolder(tmp.root)
        assertThrows(IOException::class.java) { folder.deleteFolder("full") }
        assertTrue(File(tmp.root, "full/a.bin").exists())
    }

    @Test
    fun `refuses to delete a folder that is absent or a file`() {
        File(tmp.root, "a.bin").writeBytes(byteArrayOf(1))
        val folder = FileFolder(tmp.root)
        assertThrows(IOException::class.java) { folder.deleteFolder("missing") }
        assertThrows(IOException::class.java) { folder.deleteFolder("a.bin") }
        assertTrue(File(tmp.root, "a.bin").exists())
    }

    @Test
    fun `refuses a name that leaves the folder`() {
        val outside = tmp.newFolder("outside")
        File(outside, "photo.jpg").writeBytes(byteArrayOf(1))
        val folder = FileFolder(tmp.newFolder("saves"))
        for (name in listOf("../outside", "a/../../outside", "..", ".", "", "a/b")) {
            assertThrows(name, IOException::class.java) { folder.subfolder(name, create = true) }
            assertThrows(name, IOException::class.java) { folder.create(name) }
            assertThrows(name, IOException::class.java) { folder.deleteFolder(name) }
        }
        val kept = folder.create("Game.srm")
        assertThrows(IOException::class.java) { folder.rename(kept, "../outside/Game.srm") }
        assertEquals(listOf("photo.jpg"), outside.list()?.toList())
    }

    @Test
    fun `a file larger than the memory is a failure, not a crash`() {
        val file = File(tmp.root, "Game.auto.omstate")
        RandomAccessFile(file, "rw").use { it.setLength(3L * 1024 * 1024 * 1024) }
        val folder = FileFolder(tmp.root)
        assertThrows(IOException::class.java) { folder.read(folder.find("Game.auto.omstate")!!) }
    }
}
