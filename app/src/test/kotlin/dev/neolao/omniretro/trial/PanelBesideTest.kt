package dev.neolao.omniretro.trial

import dev.neolao.omniretro.folder.TreeNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class PanelBesideTest {
    private fun pack(crc: String): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use {
            it.putNextEntry(ZipEntry("panel.json"))
            it.write("""{"api":1,"games":[{"console":"megadrive","crc":"$crc"}]}""".toByteArray())
            it.putNextEntry(ZipEntry("index.html"))
            it.write("<p>".toByteArray())
        }
        return out.toByteArray()
    }

    private fun search(files: Map<String, ByteArray>): PanelSearch {
        val nodes = files.map { (name, bytes) -> TreeNode(name, name, false, bytes.size.toLong(), 0) }
        return findPanelBeside(nodes, "Ecco (USA).md", "megadrive", "45547390") {
            ByteArrayInputStream(files.getValue(it.name))
        }
    }

    @Test
    fun `finds a pack of any name by the fingerprint of the game`() {
        val found =
            search(
                mapOf(
                    "a.panel" to pack("11111111"),
                    "Ecco (USA).md" to ByteArray(4),
                    "b.panel" to pack("45547390"),
                ),
            )
        assertEquals("b.panel", found.choice?.fileName)
        assertEquals(false, found.choice?.otherVersion)
    }

    @Test
    fun `prefers the pack with the name of the game, even made for another version`() {
        val found = search(mapOf("a.panel" to pack("45547390"), "ecco (usa).panel" to pack("11111111")))
        assertEquals("ecco (usa).panel", found.choice?.fileName)
        assertEquals(true, found.choice?.otherVersion)
    }

    @Test
    fun `names a broken pack and goes on`() {
        val found = search(mapOf("a.panel" to ByteArray(9), "b.panel" to pack("45547390")))
        assertEquals("b.panel", found.choice?.fileName)
        assertEquals(listOf("a.panel: no panel.json"), found.broken)
    }

    @Test
    fun `finds nothing without a pack for the game`() {
        assertNull(search(mapOf("a.panel" to pack("11111111"), "b.zip" to pack("45547390"))).choice)
    }
}
