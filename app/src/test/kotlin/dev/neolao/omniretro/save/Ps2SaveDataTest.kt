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

private const val GAME = "Gran Turismo 4"
private const val START = 1_000_000_000_000L
private const val MAGIC = "Sony PS2 Memory Card Format "
private const val SECTOR = 528
private const val CARD_SIZE = 8_650_752

class Ps2SaveDataTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var core: File
    private lateinit var system: File
    private lateinit var cardsInApp: File
    private lateinit var asideDir: File
    private lateinit var backupsDir: File
    private lateinit var app: AppSaveData
    private val layout = Ps2GameCard(GAME)

    @Before
    fun setUp() {
        core = tmp.newFolder("core-saves")
        system = tmp.newFolder("ps2")
        asideDir = tmp.newFolder("aside")
        backupsDir = tmp.newFolder("backups")
        app = AppSaveData(layout.inCoreSaves(FileFolder(core)), FileFolder(core), layout) { "first" }
        cardsInApp = File(core, "ps2")
    }

    /** A formatted card of 8 MB; [tag] tells one content from another. */
    private fun card(
        tag: Int,
        size: Int = CARD_SIZE,
    ): ByteArray {
        val bytes = ByteArray(size) { tag.toByte() }
        MAGIC.toByteArray().copyInto(bytes)
        return bytes
    }

    private fun tagOf(file: File): Int? =
        file
            .takeIf { it.exists() }
            ?.readBytes()
            ?.get(CARD_SIZE - 1)
            ?.toInt()

    private fun sync(game: String = GAME): SaveDataSync =
        syncSaveData(game, app, FileFolder(system), FileFolder(asideDir), FileFolder(backupsDir), START)

    private fun session() =
        SaveDataSession(GAME, app, FileFolder(system), FileFolder(asideDir), FileFolder(backupsDir), START)

    private fun SaveDataSession.leave(): SaveWrite = save(packSaves())

    private fun play(
        tag: Int,
        size: Int = CARD_SIZE,
    ): SaveWrite {
        val session = session()
        File(cardsInApp, "$GAME.ps2").writeBytes(card(tag, size))
        return session.leave()
    }

    @Test
    fun `a card made in the game goes to the PlayStation 2 folder of the save folder under the name of the game`() {
        sync()
        assertEquals(SaveWrite.Written, play(1))
        assertArrayEquals(card(1), File(system, "$GAME.ps2").readBytes())
    }

    @Test
    fun `an untouched card is not written again`() {
        sync()
        play(1)
        assertEquals(SaveWrite.Skipped, session().leave())
        assertEquals(0, backupsDir.list()!!.size)
    }

    @Test
    fun `a card another device synced is in the app when the game starts`() {
        File(system, "$GAME.ps2").writeBytes(card(7))

        sync()

        assertEquals(7, tagOf(File(cardsInApp, "$GAME.ps2")))
    }

    @Test
    fun `the card of the app goes to the folder at the start when the folder has none`() {
        File(cardsInApp, "$GAME.ps2").writeBytes(card(3))

        sync()

        assertEquals(3, tagOf(File(system, "$GAME.ps2")))
    }

    @Test
    fun `a card the game changed is backed up once then replaced`() {
        sync()
        play(1)
        assertEquals(SaveWrite.Written, play(2))
        assertEquals(2, tagOf(File(system, "$GAME.ps2")))
        assertEquals(1, backupsDir.list()!!.size)
    }

    @Test
    fun `a card changed on both sides is set aside and the one of the folder is used`() {
        sync()
        play(1)
        File(system, "$GAME.ps2").writeBytes(card(9))

        assertEquals(SaveWrite.Conflict, play(2))

        assertEquals(9, tagOf(File(system, "$GAME.ps2")))
        assertEquals(1, asideDir.list()!!.size)
    }

    @Test
    fun `a card that was never formatted is neither copied nor taken for a deletion`() {
        File(cardsInApp, "$GAME.ps2").writeBytes(ByteArray(CARD_SIZE) { -1 })

        sync()
        assertFalse(File(system, "$GAME.ps2").exists())

        File(system, "$GAME.ps2").writeBytes(card(5))
        File(cardsInApp, "$GAME.ps2").writeBytes(ByteArray(CARD_SIZE) { -1 })
        val session = session()
        assertEquals(SaveWrite.Skipped, session.leave())
        assertEquals(5, tagOf(File(system, "$GAME.ps2")))
    }

    @Test
    fun `a card cut short is not copied`() {
        sync()

        assertEquals(SaveWrite.Skipped, play(1, size = CARD_SIZE - SECTOR))
        assertFalse(File(system, "$GAME.ps2").exists())
    }

    @Test
    fun `only the card of the game is read, written and recorded`() {
        File(system, "Other Game.ps2").writeBytes(card(4))
        File(cardsInApp, "Other Game.ps2").writeBytes(card(6))

        sync()
        play(1)

        assertEquals(4, tagOf(File(system, "Other Game.ps2")))
        assertEquals(6, tagOf(File(cardsInApp, "Other Game.ps2")))
        assertEquals(setOf("$GAME.ps2"), layout.stored(FileFolder(system)).keys)
        assertEquals(setOf("$GAME.ps2"), layout.stored(FileFolder(cardsInApp)).keys)
        assertTrue(File(core, "ps2-$GAME.txt").readText().contains("$GAME.ps2"))
        assertFalse(File(core, "ps2-$GAME.txt").readText().contains("Other Game"))
    }

    @Test
    fun `each game has a record of its own`() {
        val other = Ps2GameCard("Other Game")

        assertEquals("ps2-$GAME.txt", layout.recordName)
        assertEquals("ps2-Other Game.txt", other.recordName)
        assertEquals("$GAME.ps2", Ps2GameCard(GAME).cardName)
        assertEquals("Game v1.2.ps2", Ps2GameCard("Game v1.2").cardName)
    }

    @Test
    fun `the card of the app is in the ps2 folder of the core saves and the one of the folder in the save folder`() {
        File(cardsInApp, "$GAME.ps2").writeBytes(card(1))
        File(system, "$GAME.ps2").writeBytes(card(2))

        assertEquals(setOf("$GAME.ps2"), layout.stored(layout.inCoreSaves(FileFolder(core))).keys)
        assertEquals(setOf("$GAME.ps2"), layout.stored(layout.inSaveFolder(FileFolder(system))).keys)
        assertEquals(1, tagOf(File(core, "ps2/$GAME.ps2")))
    }

    @Test
    fun `reads and writes only the card of its game and refuses another name or several files`() {
        val folder = FileFolder(system)
        layout.write(folder, "$GAME.ps2", mapOf("$GAME.ps2" to card(2)))

        assertArrayEquals(card(2), layout.read(folder, "$GAME.ps2")?.get("$GAME.ps2"))
        assertNull(layout.read(folder, "Other Game.ps2"))
        assertThrows(
            IOException::class.java,
        ) { layout.write(folder, "Other Game.ps2", mapOf("Other Game.ps2" to card(2))) }
        assertThrows(IOException::class.java) {
            layout.write(
                folder,
                "$GAME.ps2",
                mapOf(
                    "a" to card(2),
                    "$GAME.ps2" to card(2),
                ),
            )
        }
        assertThrows(IOException::class.java) { layout.write(folder, "$GAME.ps2", mapOf("other" to card(2))) }
        assertFalse(File(system, "Other Game.ps2").exists())
    }

    @Test
    fun `writing nothing removes the card`() {
        val folder = FileFolder(system)
        File(system, "$GAME.ps2").writeBytes(card(2))

        layout.write(folder, "$GAME.ps2", null)

        assertFalse(File(system, "$GAME.ps2").exists())
    }

    @Test
    fun `a card is whole when it has the format mark and a size of whole sectors of at least 8 MB`() {
        assertTrue(layout.isWhole(mapOf("c" to card(1))))
        assertTrue(layout.isWhole(mapOf("c" to card(1, size = CARD_SIZE + SECTOR))))
        assertFalse(layout.isWhole(mapOf("c" to card(1, size = CARD_SIZE - SECTOR))))
        assertFalse(layout.isWhole(mapOf("c" to card(1, size = CARD_SIZE + 1))))
        assertFalse(layout.isWhole(mapOf("c" to ByteArray(CARD_SIZE) { -1 })))
        assertFalse(layout.isWhole(mapOf("c" to ByteArray(CARD_SIZE))))
        assertFalse(layout.isWhole(emptyMap()))
        assertFalse(layout.isWhole(mapOf("a" to card(1), "b" to card(1))))
    }

    @Test
    fun `waits a second and a half for the buffered writes of the core`() {
        assertEquals(1_500L, layout.settleMillis)
        assertEquals("ps2", layout.system)
    }

    @Test
    fun `a backup is put back in the folder and reaches the app at the next start`() {
        sync()
        play(1)
        play(2)
        val backup = listBackups(FileFolder(backupsDir), "$GAME.zip").single().name

        val result =
            restoreSaveData(FileFolder(system), FileFolder(backupsDir), "$GAME.zip", backup, layout, START + 5000)

        assertEquals(SaveRestore.Restored, result)
        assertEquals(1, tagOf(File(system, "$GAME.ps2")))
        sync()
        assertEquals(1, tagOf(File(cardsInApp, "$GAME.ps2")))
    }

    @Test
    fun `the layout of a system is found by its name and the game, and a save RAM system has none`() {
        assertEquals(Ps2GameCard(GAME), saveDataLayoutOf("ps2", GAME, MemoryCardChoice.PER_GAME))
        assertSame(GameCubeSaveData, saveDataLayoutOf("gamecube", GAME, MemoryCardChoice.SHARED))
        assertSame(PspSaveData, saveDataLayoutOf("psp", GAME, MemoryCardChoice.SHARED))
        assertNull(saveDataLayoutOf("gba", GAME, MemoryCardChoice.SHARED))
    }

    @Test
    fun `a card found in the folder is the save of the game before the game writes to it`() {
        File(system, "$GAME.ps2").writeBytes(card(7))

        val synced = sync()

        val expected = packSaveData(mapOf("$GAME.ps2" to mapOf("$GAME.ps2" to card(7))))
        assertArrayEquals(expected, (synced.save as SaveRead.Loaded).bytes)
        assertArrayEquals(expected, session().packSaves())
    }
}
