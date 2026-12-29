package dev.neolao.omniretro.save

import dev.neolao.omniretro.folder.FaultyFolder
import dev.neolao.omniretro.folder.FileFolder
import dev.neolao.omniretro.folder.Folder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

private const val SAVE = "title-00040000-00123400"

class SaveTreeTest {
    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun `a write that fails at the second file names it and its save, and deletes nothing`() {
        val first = mapOf("a.bin" to byteArrayOf(1))
        val counted = FaultyFolder(FileFolder(tmp.newFolder()))
        writeTree(counted, SAVE, first)
        val target = tmp.newFolder()
        File(target, "old.bin").writeText("old")
        val faulty = FaultyFolder(FileFolder(target), failAt = counted.changes + 1)

        val failure =
            assertThrows(IOException::class.java) {
                writeTree(faulty, SAVE, first + ("b.bin" to byteArrayOf(2)))
            }

        assertEquals("Cannot write b.bin of the save $SAVE", failure.message)
        assertEquals("old", File(target, "old.bin").readText())
    }

    @Test
    fun `a folder that cannot be created fails the write and names its save`() {
        val real = FileFolder(tmp.newFolder())
        val refusing =
            object : Folder by real {
                override fun subfolder(
                    name: String,
                    create: Boolean,
                ): Folder? = null
            }

        val failure =
            assertThrows(IOException::class.java) {
                writeTree(refusing, SAVE, mapOf("00000001/save.bin" to byteArrayOf(1)))
            }

        assertEquals("Cannot create the folder 00000001 of the save $SAVE", failure.message)
    }
}
