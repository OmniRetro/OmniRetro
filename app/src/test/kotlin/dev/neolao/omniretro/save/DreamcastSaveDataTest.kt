package dev.neolao.omniretro.save

import dev.neolao.omniretro.folder.FileFolder
import dev.neolao.omniretro.rom.KNOWN_SYSTEMS
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class DreamcastSaveDataTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val core get() = File(tmp.root, "core-saves")
    private val system get() = File(tmp.root, "saves/dreamcast")

    /** 128 KB whose last block has the mark of a formatted card. */
    private fun card(tag: Int): ByteArray {
        val bytes = ByteArray(131_072) { tag.toByte() }
        bytes.fill(0x55, 130_560, 130_576)
        return bytes
    }

    private fun sync(
        layout: SaveDataLayout,
        game: String,
    ): SaveDataSync {
        listOf(core, system, File(tmp.root, "aside"), File(tmp.root, "backups")).forEach { it.mkdirs() }
        val app = appSaveDataOf(FileFolder(core), layout) { "folder" }
        val aside = FileFolder(File(tmp.root, "aside"))
        return syncSaveData(game, app, FileFolder(system), aside, FileFolder(File(tmp.root, "backups")))
    }

    private fun File.put(bytes: ByteArray) {
        parentFile!!.mkdirs()
        writeBytes(bytes)
    }

    @Test
    fun `keeps one card per game, named after it, by default`() {
        val layout = checkNotNull(saveDataLayoutOf("dreamcast", "Ikaruga", MemoryCardChoice.PER_GAME))
        File(core, "dreamcast/Ikaruga.A1.bin").put(card(1))

        sync(layout, "Ikaruga")

        assertArrayEquals(card(1), File(system, "Ikaruga.A1.bin").readBytes())
    }

    @Test
    fun `brings the card Batocera shares between the games to the app`() {
        val layout = checkNotNull(saveDataLayoutOf("dreamcast", "Ikaruga", MemoryCardChoice.SHARED))
        File(system, "flycast/vmu_save_A1.bin").put(card(2))

        val synced = sync(layout, "Ikaruga")

        assertTrue(synced.save is SaveRead.Loaded)
        assertArrayEquals(card(2), File(core, "dreamcast_shared/vmu_save_A1.bin").readBytes())
        assertEquals("vmu_save_A1", layout.ownerOf("Ikaruga"))
    }

    @Test
    fun `creates the folder of Batocera for the first shared card`() {
        File(core, "dreamcast_shared/vmu_save_A1.bin").put(card(3))

        sync(DreamcastSharedCard, "Ikaruga")

        assertArrayEquals(card(3), File(system, "flycast/vmu_save_A1.bin").readBytes())
    }

    @Test
    fun `fails when a file has the name of the folder of Batocera`() {
        File(core, "dreamcast_shared/vmu_save_A1.bin").put(card(3))
        File(system, "flycast").put(ByteArray(1))

        assertThrows(IOException::class.java) { sync(DreamcastSharedCard, "Ikaruga") }
    }

    @Test
    fun `says that a folder has the name of the shared card`() {
        File(system, "flycast/vmu_save_A1.bin").mkdirs()
        val root = SaveRoot.AppStorage(FileFolder(system.parentFile!!))

        assertThrows(IOException::class.java) { sharedCardPath("dreamcast", root) }
    }

    @Test
    fun `stores the choice of the PlayStation 2 where the versions before the Dreamcast did`() {
        assertEquals("ps2_memory_card", memoryCardKeyOf("ps2"))
        assertEquals("dreamcast_memory_card", memoryCardKeyOf("dreamcast"))
    }

    @Test
    fun `every console with memory cards has a shared one, and no other console`() {
        assertEquals(setOf("ps2", "dreamcast"), KNOWN_SYSTEMS.filter { hasSharedCard(it) }.toSet())
        assertEquals(MEMORY_CARD_SYSTEMS, KNOWN_SYSTEMS.filter { hasSharedCard(it) }.toSet())
    }

    private fun hasSharedCard(system: String): Boolean =
        saveDataLayoutOf(system, "Game", MemoryCardChoice.SHARED) is SharedMemoryCard

    @Test
    fun `takes neither a card cut short nor one never formatted for a save`() {
        val layout = DreamcastGameCard("Ikaruga")

        assertTrue(layout.isWhole(mapOf("Ikaruga.A1.bin" to card(1))))
        assertFalse(layout.isWhole(mapOf("Ikaruga.A1.bin" to card(1).copyOf(131_071))))
        assertFalse(layout.isWhole(mapOf("Ikaruga.A1.bin" to ByteArray(131_072))))
    }

    @Test
    fun `gives the path of the shared card of each console, none without a save folder`() {
        val root = SaveRoot.AppStorage(FileFolder(tmp.root))

        assertEquals("dreamcast/flycast/vmu_save_A1.bin", sharedCardPath("dreamcast", root))
        assertEquals("ps2/pcsx2/Mcd001.ps2", sharedCardPath("ps2", root))
        assertNull(sharedCardPath("dreamcast", SaveRoot.Unavailable))
        assertEquals("vmu_save_A1.bin", sharedCardName("dreamcast"))
        assertEquals("Mcd001.ps2", sharedCardName("ps2"))
    }
}
