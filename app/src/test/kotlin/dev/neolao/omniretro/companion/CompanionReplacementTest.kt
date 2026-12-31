package dev.neolao.omniretro.companion

import dev.neolao.omniretro.folder.Crash
import dev.neolao.omniretro.folder.FaultyFolder
import dev.neolao.omniretro.folder.FileFolder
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

private const val NAME = "ucity.companion"

/** More than the changes one replacement makes. */
private const val STEPS = 8

class CompanionReplacementTest {
    @get:Rule
    val temporary = TemporaryFolder()

    private val old = byteArrayOf(1, 2, 3)
    private val new = byteArrayOf(4, 5, 6, 7)
    private var noted: String? = null

    private fun folderWithOld(): File {
        val root = temporary.newFolder()
        File(root, NAME).writeBytes(old)
        return root
    }

    @Test
    fun `the new companion takes the name of the old one and nothing else stays`() {
        val root = folderWithOld()
        replaceCompanion(FileFolder(root), NAME, new) { noted = it }
        assertArrayEquals(new, File(root, NAME).readBytes())
        assertEquals(listOf(NAME), root.list()?.toList())
        assertNull(noted)
    }

    @Test
    fun `a folder that refuses the file keeps the old companion`() {
        val root = folderWithOld()
        val refusing = FaultyFolder(FileFolder(root), failAt = 1)
        assertThrows(IOException::class.java) { replaceCompanion(refusing, NAME, new) { noted = it } }
        assertArrayEquals(old, File(root, NAME).readBytes())
        assertEquals(listOf(NAME), root.list()?.toList())
        assertNull(noted)
    }

    @Test
    fun `a replacement cut at any step is settled later with a whole companion`() {
        var cuts = 0
        for (step in 1..STEPS) {
            val root = folderWithOld()
            noted = null
            try {
                replaceCompanion(FaultyFolder(FileFolder(root), failAt = step, crash = true), NAME, new) { noted = it }
            } catch (_: Crash) {
                cuts++
                assertEquals(NAME, noted)
            }
            settleReplacement(FileFolder(root), NAME) { noted = it }
            val after = File(root, NAME).readBytes()
            assertTrue("step $step", after.contentEquals(old) || after.contentEquals(new))
            assertEquals(listOf(NAME), root.list()?.toList())
            assertNull(noted)
        }
        assertTrue(cuts in 1 until STEPS)
    }

    @Test
    fun `a folder that cannot be read leaves the replacement to settle`() {
        noted = NAME
        val unreadable = FaultyFolder(FileFolder(folderWithOld()), listingFails = true)
        assertThrows(IOException::class.java) { settleReplacement(unreadable, NAME) { noted = it } }
        assertEquals(NAME, noted)
    }
}
