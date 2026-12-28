package dev.neolao.omniretro.companion

import dev.neolao.omniretro.folder.TreeNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.IOException

class FindCompanionFileTest {
    private val contents = mutableMapOf<String, ByteArray>()
    private val opened = mutableListOf<String>()

    private fun file(
        name: String,
        content: ByteArray = companionZip(),
    ): TreeNode {
        contents[name] = content
        return TreeNode(name, id = name, isFolder = false, size = 1, lastModified = 0)
    }

    private fun find(
        vararg siblings: TreeNode,
        crc: Long = ZELDA_CRC,
    ): String? =
        findCompanionFile(siblings.toList(), "Zelda (Europe).sfc", "supernintendo", crc) {
            opened += it.name
            contents[it.name]?.inputStream() ?: throw IOException("gone")
        }?.name

    @Test
    fun `prefers the companion with the name of the game, whatever it says`() {
        val named = file("zelda (europe).COMPANION", byteArrayOf(1))

        assertEquals("zelda (europe).COMPANION", find(file("A.companion"), named))
        assertEquals(emptyList<String>(), opened)
    }

    @Test
    fun `finds a companion of another name by the game it names`() {
        val other = file("A.companion", companionZip("""{ "api": 1, "games": [] }"""))

        assertEquals("B.companion", find(file("Zelda (Europe).sfc"), other, file("B.companion")))
    }

    @Test
    fun `finds nothing for another game`() {
        assertNull(find(file("A.companion"), file("A.zip"), crc = 1))
        assertNull(find())
    }

    @Test
    fun `leaves aside what cannot be read, folders and the copies of a sync conflict`() {
        val folder = TreeNode("Zelda (Europe).companion", "f", isFolder = true, size = 0, lastModified = 0)
        val gone = TreeNode("0.companion", "0", isFolder = false, size = 1, lastModified = 0)
        val conflict = file("1.sync-conflict-20260101-000000-ABCDEFG.companion")

        assertEquals(
            "Z.companion",
            find(folder, gone, conflict, file("2.companion", byteArrayOf(1)), file("Z.companion")),
        )
    }
}
