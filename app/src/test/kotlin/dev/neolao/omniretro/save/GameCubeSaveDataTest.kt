package dev.neolao.omniretro.save

import dev.neolao.omniretro.folder.FileFolder
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

private const val GAME = "Luigi's Mansion"
private const val START = 1_000_000_000_000L
private const val HEADER = 64
private const val BLOCK = 8192

class GameCubeSaveDataTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var core: File
    private lateinit var system: File
    private lateinit var cardInApp: File
    private lateinit var cardInFolder: File
    private lateinit var asideDir: File
    private lateinit var backupsDir: File
    private lateinit var app: AppSaveData
    private val layout = GameCubeSaveData

    @Before
    fun setUp() {
        core = tmp.newFolder("core-saves")
        system = tmp.newFolder("gamecube")
        asideDir = tmp.newFolder("aside")
        backupsDir = tmp.newFolder("backups")
        app = AppSaveData(layout.inCoreSaves(FileFolder(core)), FileFolder(core), layout) { "first" }
        cardInApp = File(core, "User/GC/USA/Card A").apply { mkdirs() }
        cardInFolder = File(system, "GC/USA/Card A")
    }

    /** A `.gci` of [blocks] blocks, whole as Dolphin writes it; [tag] tells one version from another. */
    private fun gci(
        tag: Int,
        blocks: Int = 1,
    ): ByteArray {
        val bytes = ByteArray(HEADER + blocks * BLOCK) { tag.toByte() }
        bytes[56] = (blocks ushr 8).toByte()
        bytes[57] = blocks.toByte()
        return bytes
    }

    private fun put(
        card: File,
        name: String,
        tag: Int,
    ) {
        card.mkdirs()
        File(card, name).writeBytes(gci(tag))
    }

    private fun tagOf(
        card: File,
        name: String,
    ): Int? =
        File(card, name)
            .takeIf { it.exists() }
            ?.readBytes()
            ?.get(HEADER)
            ?.toInt()

    private fun sync(game: String = GAME): SaveDataSync =
        syncSaveData(
            game,
            app,
            FileFolder(system),
            FileFolder(asideDir),
            FileFolder(backupsDir),
            START,
        )

    private fun session(game: String = GAME) =
        SaveDataSession(game, app, FileFolder(system), FileFolder(asideDir), FileFolder(backupsDir), START)

    private fun SaveDataSession.leave(): SaveWrite = save(packSaves())

    private fun play(
        name: String,
        tag: Int,
        game: String = GAME,
    ): SaveWrite {
        val session = session(game)
        put(cardInApp, name, tag)
        return session.leave()
    }

    private fun savedNames(game: String = GAME): Set<String> = unpackSaveData(session(game).packSaves()).keys

    @Test
    fun `a save made in the game goes to the region and card folder of the save folder`() {
        sync()
        assertEquals(SaveWrite.Written, play("01-GLME-save.gci", 1))
        assertArrayEquals(gci(1), File(cardInFolder, "01-GLME-save.gci").readBytes())
    }

    @Test
    fun `an untouched save is not written again`() {
        sync()
        play("01-GLME-save.gci", 1)
        assertEquals(SaveWrite.Skipped, session().leave())
        assertEquals(0, backupsDir.list()!!.size)
    }

    @Test
    fun `a save another device synced is there when the game starts, in its region`() {
        put(File(system, "GC/EUR/Card A"), "01-GLME-save.gci", 7)
        sync()
        assertEquals(7, tagOf(File(core, "User/GC/EUR/Card A"), "01-GLME-save.gci"))
        assertEquals(null, tagOf(cardInApp, "01-GLME-save.gci"))
    }

    @Test
    fun `saves the app already had are copied to the folder at the first start`() {
        put(cardInApp, "01-GLME-a.gci", 1)
        put(File(core, "User/GC/JAP/Card A"), "01-GLME-b.gci", 2)
        sync()
        assertEquals(1, tagOf(cardInFolder, "01-GLME-a.gci"))
        assertEquals(2, tagOf(File(system, "GC/JAP/Card A"), "01-GLME-b.gci"))
    }

    @Test
    fun `a newer save of the folder replaces the one of the app`() {
        sync()
        play("01-GLME-save.gci", 1)
        put(cardInFolder, "01-GLME-save.gci", 2)
        assertEquals(emptyList<String>(), sync().setAsideSaves)
        assertEquals(2, tagOf(cardInApp, "01-GLME-save.gci"))
    }

    @Test
    fun `when both changed the one of the folder is used and the one of the app is set aside`() {
        sync()
        play("01-GLME-save.gci", 1)
        put(cardInApp, "01-GLME-save.gci", 2)
        put(cardInFolder, "01-GLME-save.gci", 3)
        val synced = sync()
        assertEquals(listOf("USA_01-GLME-save.gci"), synced.setAsideSaves)
        assertEquals(3, tagOf(cardInApp, "01-GLME-save.gci"))
        assertEquals(1, asideDir.list()!!.size)
        val aside = asideDir.list()!!.single()
        assertTrue(aside, aside.startsWith("USA_01-GLME-save.gci.") && aside.endsWith(".zip"))
        assertArrayEquals(
            gci(2),
            unpackSaveData(
                File(asideDir, aside).readBytes(),
            ).getValue("USA_01-GLME-save.gci").getValue("01-GLME-save.gci"),
        )
    }

    @Test
    fun `a save of the folder is backed up before the game replaces it`() {
        sync()
        play("01-GLME-save.gci", 1)
        play("01-GLME-save.gci", 2)
        val backups = backupsDir.listFiles()!!
        assertEquals(1, backups.size)
        val backed = unpackSaveData(backups.single().readBytes()).getValue("USA_01-GLME-save.gci")
        assertArrayEquals(gci(1), backed.getValue("01-GLME-save.gci"))
    }

    @Test
    fun `a save changed on another device during the game is not overwritten`() {
        sync()
        play("01-GLME-save.gci", 1)
        val session = session()
        put(cardInApp, "01-GLME-save.gci", 2)
        val packed = session.packSaves()
        put(cardInFolder, "01-GLME-save.gci", 9)
        assertEquals(SaveWrite.Conflict, session.save(packed))
        assertEquals(9, tagOf(cardInFolder, "01-GLME-save.gci"))
        assertEquals(1, asideDir.list()!!.size)
    }

    @Test
    fun `a save the game deleted leaves the folder and is backed up`() {
        sync()
        play("01-GLME-save.gci", 1)
        // Dolphin renames a deleted save aside.
        File(cardInApp, "01-GLME-save.gci").renameTo(File(cardInApp, "01-GLME-save.gci.deleted"))
        assertEquals(SaveWrite.Written, session().leave())
        assertFalse(File(cardInFolder, "01-GLME-save.gci").exists())
        assertEquals(1, backupsDir.list()!!.size)
    }

    @Test
    fun `the save of a game is the one it wrote, not those of other games`() {
        sync()
        play("01-GLME-mine.gci", 1)
        put(cardInApp, "01-GAFE-other.gci", 2)
        play("01-GAFE-other.gci", 3, game = "Other")
        assertEquals(setOf("USA_01-GLME-mine.gci"), savedNames())
        assertEquals(setOf("USA_01-GAFE-other.gci"), savedNames("Other"))
    }

    @Test
    fun `only gci files of a region's card A are saves`() {
        put(cardInApp, "01-GLME-save.gci", 1)
        put(cardInApp, "01-GLME-save.gci.deleted", 2)
        put(cardInApp, "01-GLME-save.sync-conflict-20261222-101010-ABC.gci", 3)
        put(cardInApp, ".syncthing.omniretro-1234.tmp", 4)
        put(File(core, "User/GC/USA/Card B"), "01-GLME-b.gci", 5)
        put(File(core, "User/GC/XXX/Card A"), "01-GLME-x.gci", 6)
        File(core, "User/GC/USA/Card A/notes.txt").writeText("x")
        assertEquals(setOf("USA_01-GLME-save.gci"), layout.stored(FileFolder(File(core, "User/GC"))).keys)
    }

    @Test
    fun `a file still being written is neither copied nor taken for a change`() {
        sync()
        play("01-GLME-save.gci", 1)
        val session = session()
        File(cardInApp, "01-GLME-save.gci").writeBytes(gci(2).copyOf(HEADER + 100))
        assertEquals(SaveWrite.Skipped, session.leave())
        assertEquals(1, tagOf(cardInFolder, "01-GLME-save.gci"))
        File(cardInApp, "01-GLME-save.gci").writeBytes(gci(2))
        assertEquals(SaveWrite.Written, session().leave())
        assertEquals(2, tagOf(cardInFolder, "01-GLME-save.gci"))
    }

    @Test
    fun `a file cut by a killed game is replaced by the one of the folder at the next start`() {
        sync()
        play("01-GLME-save.gci", 1)
        File(cardInApp, "01-GLME-save.gci").writeBytes(gci(2).copyOf(HEADER + 100))
        sync()
        assertEquals(1, tagOf(cardInFolder, "01-GLME-save.gci"))
        assertArrayEquals(gci(1), File(cardInApp, "01-GLME-save.gci").readBytes())
    }

    @Test
    fun `a whole save has the size its header says`() {
        assertTrue(layout.isWhole(mapOf("a.gci" to gci(1, blocks = 3))))
        assertFalse(layout.isWhole(mapOf("a.gci" to gci(1, blocks = 3).copyOf(HEADER + 2 * BLOCK))))
        assertFalse(layout.isWhole(mapOf("a.gci" to gci(1, blocks = 3) + byteArrayOf(0))))
        assertFalse(layout.isWhole(mapOf("a.gci" to ByteArray(10))))
        assertFalse(layout.isWhole(mapOf("a.gci" to ByteArray(0))))
        assertFalse(layout.isWhole(emptyMap()))
        assertFalse(layout.isWhole(mapOf("a.gci" to gci(1), "b.gci" to gci(1))))
    }

    @Test
    fun `a name that is not a region and a file of the card is refused, and nothing is written`() {
        val root = layout.inSaveFolder(FileFolder(system))
        for (name in listOf(
            "XXX_a.gci",
            "USA_",
            "USA_a.txt",
            "USA_../a.gci",
            "USA_x/a.gci",
            "a.gci",
            "USA_.gci.deleted",
            "USA_a.sync-conflict-1.gci",
        )) {
            assertThrows(name, IOException::class.java) { layout.write(root, name, mapOf("a.gci" to gci(1))) }
        }
        assertThrows(IOException::class.java) { layout.write(root, "USA_a.gci", mapOf("b.gci" to gci(1))) }
        assertThrows(IOException::class.java) {
            layout.write(
                root,
                "USA_a.gci",
                mapOf(
                    "a.gci" to gci(1),
                    "b.gci" to gci(1),
                ),
            )
        }
        assertEquals(
            emptyList<String>(),
            tmp.root
                .walkTopDown()
                .filter { it.name.endsWith(".gci") }
                .map { it.name }
                .toList(),
        )
    }

    @Test
    fun `a backup naming something else than a card file changes nothing`() {
        sync()
        play("01-GLME-save.gci", 1)
        val bad = packSaveData(mapOf("USA_notes.txt" to mapOf("notes.txt" to byteArrayOf(1))))
        val backups = FileFolder(backupsDir)
        File(backupsDir, "$GAME.20010909-014640.zip").writeBytes(bad)
        val result =
            restoreSaveData(
                FileFolder(system),
                backups,
                "$GAME.zip",
                "$GAME.20010909-014640.zip",
                layout,
                START,
            )
        assertTrue(result is SaveRestore.Failed)
        assertEquals(1, tagOf(cardInFolder, "01-GLME-save.gci"))
        assertFalse(File(cardInFolder, "notes.txt").exists())
    }

    @Test
    fun `a backup is put back in the folder and reaches the app at the next start`() {
        sync()
        play("01-GLME-save.gci", 1)
        play("01-GLME-save.gci", 2)
        val backup = listBackups(FileFolder(backupsDir), "$GAME.zip").single().name
        val result =
            restoreSaveData(
                FileFolder(system),
                FileFolder(backupsDir),
                "$GAME.zip",
                backup,
                layout,
                START + 5000,
            )
        assertEquals(SaveRestore.Restored, result)
        assertEquals(1, tagOf(cardInFolder, "01-GLME-save.gci"))
        sync()
        assertEquals(1, tagOf(cardInApp, "01-GLME-save.gci"))
    }

    @Test
    fun `the record of the GameCube saves is apart from the one of the PSP saves`() {
        sync()
        assertTrue(File(core, "gamecube-saves.txt").exists())
        assertFalse(File(core, "psp-saves.txt").exists())
    }

    @Test
    fun `the layout of a system is found by its name, and a save RAM system has none`() {
        assertEquals(GameCubeSaveData, saveDataLayoutOf("gamecube", GAME, MemoryCardChoice.PER_GAME))
        assertEquals(PspSaveData, saveDataLayoutOf("psp", GAME, MemoryCardChoice.PER_GAME))
        assertEquals(null, saveDataLayoutOf("gba", GAME, MemoryCardChoice.PER_GAME))
    }
}
