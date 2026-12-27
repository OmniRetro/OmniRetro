package dev.neolao.omniretro.save

import dev.neolao.omniretro.folder.FileFolder
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

private const val START = 1_000_000_000_000L
private const val CARD_SIZE = 8_650_752

class Ps2SharedCardTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var core: File
    private lateinit var root: File
    private lateinit var system: File
    private lateinit var asideDir: File
    private lateinit var backupsDir: File
    private lateinit var app: AppSaveData
    private val inBatoceraFolder get() = File(system, "pcsx2/Mcd001.ps2")
    private val atRoot get() = File(system, "Mcd001.ps2")
    private val inApp get() = File(core, "ps2_shared/Mcd001.ps2")

    @Before
    fun setUp() {
        core = tmp.newFolder("core-saves")
        root = tmp.newFolder("saves")
        system = File(root, "ps2").apply { mkdirs() }
        asideDir = tmp.newFolder("aside")
        backupsDir = tmp.newFolder("backups")
        app = AppSaveData(Ps2SharedCard.inCoreSaves(FileFolder(core)), FileFolder(core), Ps2SharedCard) { "first" }
    }

    private fun card(tag: Int): ByteArray {
        val bytes = ByteArray(CARD_SIZE) { tag.toByte() }
        "Sony PS2 Memory Card Format ".toByteArray().copyInto(bytes)
        return bytes
    }

    private fun File.put(tag: Int) {
        parentFile!!.mkdirs()
        writeBytes(card(tag))
    }

    private fun tagOf(file: File): Int = file.readBytes().last().toInt()

    private fun sync(game: String): SaveDataSync =
        syncSaveData(game, app, FileFolder(system), FileFolder(asideDir), FileFolder(backupsDir), START)

    /** Starts [game], which leaves the card as [tag], and leaves it. */
    private fun play(
        game: String,
        tag: Int,
    ): SaveWrite {
        sync(game)
        val session =
            SaveDataSession(game, app, FileFolder(system), FileFolder(asideDir), FileFolder(backupsDir), START)
        inApp.put(tag)
        return session.save(session.packSaves())
    }

    @Test
    fun `a card made in a game is created where Batocera looks for it`() {
        assertEquals(SaveWrite.Written, play("Ico", 1))

        assertArrayEquals(card(1), inBatoceraFolder.readBytes())
        assertFalse(atRoot.exists())
    }

    @Test
    fun `the card of Batocera is the save of a game that never wrote to it`() {
        inBatoceraFolder.put(7)

        val synced = sync("Ico")

        assertEquals(7, tagOf(inApp))
        assertTrue(synced.save is SaveRead.Loaded)
    }

    @Test
    fun `a card at the root of the system is used and written there when the folder of Batocera has none`() {
        atRoot.put(3)
        File(system, "pcsx2").mkdirs()

        assertEquals(SaveWrite.Written, play("Ico", 4))

        assertEquals(4, tagOf(atRoot))
        assertFalse(inBatoceraFolder.exists())
    }

    @Test
    fun `with a card at both places the one of the folder of Batocera is used and the other left alone`() {
        atRoot.put(3)
        inBatoceraFolder.put(5)

        play("Ico", 6)

        assertEquals(6, tagOf(inBatoceraFolder))
        assertEquals(3, tagOf(atRoot))
    }

    @Test
    fun `a second game plays with what the first one saved`() {
        play("Ico", 1)
        inApp.delete()

        sync("Okami")

        assertEquals(1, tagOf(inApp))
    }

    @Test
    fun `what a killed game saved reaches the folder when another game starts`() {
        play("Ico", 1)
        inApp.put(2)

        sync("Okami")

        assertEquals(2, tagOf(inBatoceraFolder))
    }

    @Test
    fun `a card changed on both sides is set aside and the one of the folder used`() {
        play("Ico", 1)
        inApp.put(2)
        inBatoceraFolder.put(9)

        val synced = sync("Okami")

        assertEquals(listOf("Mcd001.ps2"), synced.setAsideSaves)
        assertEquals(9, tagOf(inApp))
        assertEquals(9, tagOf(inBatoceraFolder))
        assertEquals(1, asideDir.list()!!.size)
    }

    @Test
    fun `the backups of every game are those of the card`() {
        play("Ico", 1)
        play("Okami", 2)

        assertEquals(1, listBackups(FileFolder(backupsDir), "Mcd001.zip").size)
        assertEquals("Mcd001", Ps2SharedCard.ownerOf("Okami"))
        assertEquals("Okami", Ps2GameCard("Okami").ownerOf("Okami"))
    }

    @Test
    fun `the cards of the games are neither read nor changed`() {
        File(system, "Ico.ps2").put(8)
        File(core, "ps2/Ico.ps2").put(8)

        play("Ico", 1)

        assertEquals(8, tagOf(File(system, "Ico.ps2")))
        assertEquals(8, tagOf(File(core, "ps2/Ico.ps2")))
        assertEquals(File(core, "ps2_shared/Mcd001.ps2"), Ps2SharedCard.cardIn(core))
    }

    @Test
    fun `a card kept as a folder by PCSX2 is refused and nothing is created`() {
        File(system, "pcsx2/Mcd001.ps2").mkdirs()
        atRoot.put(3)

        assertThrows(IOException::class.java) { sync("Ico") }
        assertThrows(IOException::class.java) { sharedCardPath("ps2", SaveRoot.AppStorage(FileFolder(root))) }
        assertFalse(inApp.exists())
    }

    @Test
    fun `the path of the card is where it is, else where it will be created, and looking creates nothing`() {
        val saves = SaveRoot.AppStorage(FileFolder(root))

        assertEquals("ps2/pcsx2/Mcd001.ps2", sharedCardPath("ps2", saves))
        assertFalse(File(system, "pcsx2").exists())
        system.delete()
        assertEquals("ps2/pcsx2/Mcd001.ps2", sharedCardPath("ps2", saves))
        assertFalse(system.exists())
        atRoot.put(1)
        assertEquals("ps2/Mcd001.ps2", sharedCardPath("ps2", saves))
        inBatoceraFolder.put(1)
        assertEquals("ps2/pcsx2/Mcd001.ps2", sharedCardPath("ps2", saves))
        assertNull(sharedCardPath("ps2", SaveRoot.Unavailable))
    }

    @Test
    fun `the choice gives the card, one per game unless shared was stored`() {
        assertSame(Ps2SharedCard, saveDataLayoutOf("ps2", "Ico", memoryCardChoiceOf("shared")))
        assertEquals(Ps2GameCard("Ico"), saveDataLayoutOf("ps2", "Ico", memoryCardChoiceOf("per_game")))
        assertEquals(Ps2GameCard("Ico"), saveDataLayoutOf("ps2", "Ico", memoryCardChoiceOf(null)))
        assertEquals(Ps2GameCard("Ico"), saveDataLayoutOf("ps2", "Ico", memoryCardChoiceOf("unknown")))
    }

    private fun restoreFirstBackup(): SaveRestore {
        val backups = FileFolder(backupsDir)
        val backup = listBackups(backups, "Mcd001.zip").single().name
        return restoreSaveData(FileFolder(system), backups, "Mcd001.zip", backup, Ps2SharedCard, START + 5000)
    }

    @Test
    fun `a backup goes back to the card of the folder of Batocera and to every game`() {
        play("Ico", 1)
        play("Okami", 2)

        assertEquals(SaveRestore.Restored, restoreFirstBackup())

        assertEquals(1, tagOf(inBatoceraFolder))
        assertFalse(atRoot.exists())
        sync("Ico")
        assertEquals(1, tagOf(inApp))
    }

    @Test
    fun `a backup goes back to the card at the root when it is the one in use`() {
        atRoot.put(1)
        play("Ico", 2)

        assertEquals(SaveRestore.Restored, restoreFirstBackup())

        assertEquals(1, tagOf(atRoot))
        assertFalse(inBatoceraFolder.exists())
    }
}
