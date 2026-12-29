package dev.neolao.omniretro.save

import dev.neolao.omniretro.folder.FileFolder
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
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

private const val GAME = "Some Game"
private const val ZEROS = "00000000000000000000000000000000"
private const val SDMC = "Azahar/sdmc/Nintendo 3DS/$ZEROS/$ZEROS"
private const val TITLE = "title-00040000-00123400"
private const val EXTDATA = "extdata-00000000-0000ABCD"
private const val START = 1_000_000_000_000L

class ThreeDsSaveDataTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var core: File
    private lateinit var system: File
    private lateinit var inApp: File
    private lateinit var inFolder: File
    private lateinit var app: AppSaveData

    @Before
    fun setUp() {
        core = tmp.newFolder("core-saves")
        system = tmp.newFolder("3ds")
        inApp = File(core, SDMC)
        inFolder = File(system, SDMC)
        app = AppSaveData(FileFolder(inApp.also { it.mkdirs() }), FileFolder(core), ThreeDsSaveData) { "first" }
    }

    private fun put(
        root: File,
        path: String,
        text: String = "x",
    ) {
        val file = File(root, path)
        file.parentFile!!.mkdirs()
        file.writeText(text)
    }

    private val titleData = "title/00040000/00123400/data"
    private val extdata = "extdata/00000000/0000ABCD"

    private fun sync() =
        syncSaveData(GAME, app, FileFolder(system), FileFolder(tmp.newFolder()), FileFolder(tmp.newFolder()), START)

    private fun sessionOfGame() =
        SaveDataSession(GAME, app, FileFolder(system), FileFolder(tmp.newFolder()), FileFolder(tmp.newFolder()), START)

    private fun digests(root: File) = stored(root).mapValues { digestOf(it.value.files) }

    private fun stored(root: File) = ThreeDsSaveData.stored(FileFolder(root))

    @Test
    fun `the layout of the system 3ds is found by its name`() {
        assertSame(ThreeDsSaveData, saveDataLayoutOf("3ds", GAME, MemoryCardChoice.PER_GAME))
        assertEquals("$GAME.zip", saveFileName(GAME, "3ds"))
    }

    @Test
    fun `the save folder and the app folder are the tree the core uses`() {
        ThreeDsSaveData.inSaveFolder(FileFolder(system))
        ThreeDsSaveData.inCoreSaves(FileFolder(tmp.newFolder("other")))
        assertTrue(File(system, SDMC).isDirectory)
        assertTrue(File(tmp.root, "other/$SDMC").isDirectory)
    }

    @Test
    fun `a title save is its data folder and an extra data is its folder, each under a name made of its ids`() {
        put(inApp, "$titleData/00000001/save.bin", "s")
        put(inApp, "$titleData/00000001.metadata", "m")
        put(inApp, "$extdata/user/a.bin", "e")
        val saves = stored(inApp)
        assertEquals(setOf(TITLE, EXTDATA), saves.keys)
        assertEquals(setOf("00000001/save.bin", "00000001.metadata"), saves.getValue(TITLE).files.keys)
        assertEquals(setOf("user/a.bin"), saves.getValue(EXTDATA).files.keys)
    }

    @Test
    fun `installed content, hidden files, conflict copies and scratch files are no part of a save`() {
        put(inApp, "title/00040000/00123400/content/00000000.app")
        put(inApp, "$titleData/00000001/save.bin")
        put(inApp, "$titleData/00000001/.hidden")
        put(inApp, "$titleData/00000001/.syncthing.save.bin.tmp")
        put(inApp, "$titleData/00000001/save.sync-conflict-20260101-000000-ABC.bin")
        put(inApp, "$titleData/.stfolder/x")
        put(inApp, "title/0004000e/00123400/content/00000000.app")
        assertEquals(setOf("00000001/save.bin"), stored(inApp).getValue(TITLE).files.keys)
        assertEquals(setOf(TITLE), stored(inApp).keys)
    }

    @Test
    fun `a folder that is not named by hex ids is no save`() {
        put(inApp, "title/00040000/notanid/data/00000001/save.bin")
        put(inApp, "title/xyz/00123400/data/00000001/save.bin")
        put(inApp, "extdata/0000/0000ABCD/a.bin")
        assertTrue(stored(inApp).isEmpty())
    }

    @Test
    fun `an empty folder of a save is kept, and a data folder holding nothing is no save`() {
        File(inApp, "$titleData/00000001/empty/deeper").mkdirs()
        put(inApp, "$titleData/00000001/save.bin")
        File(inApp, "title/00040000/00999900/data").mkdirs()
        val saves = stored(inApp)
        assertEquals(setOf(TITLE), saves.keys)
        assertEquals(
            setOf("00000001/save.bin", "00000001/empty/deeper/"),
            saves.getValue(TITLE).files.keys,
        )
    }

    @Test
    fun `a folder holding only hidden files is an empty folder of the save`() {
        put(inApp, "$titleData/00000001/save.bin")
        put(inApp, "$titleData/00000001/other/.hidden")
        assertEquals(
            setOf("00000001/save.bin", "00000001/other/"),
            stored(inApp).getValue(TITLE).files.keys,
        )
    }

    @Test
    fun `a folder holding a visible file or a visible folder is not an empty folder`() {
        put(inApp, "$titleData/00000001/a/b.bin")
        File(inApp, "$titleData/00000001/c/d").mkdirs()
        assertEquals(
            setOf("00000001/a/b.bin", "00000001/c/d/"),
            stored(inApp).getValue(TITLE).files.keys,
        )
    }

    @Test
    fun `the case of the ids found on disk is the one kept`() {
        put(inApp, "extdata/0000000a/0000abcd/a.bin")
        put(inApp, "extdata/0000000A/0000ABCD/b.bin")
        assertEquals(setOf("extdata-0000000a-0000abcd", "extdata-0000000A-0000ABCD"), stored(inApp).keys)
    }

    @Test
    fun `a save is written with its sub-folders and empty folders and read back the same`() {
        val save =
            mapOf(
                "00000001/deep/save.bin" to byteArrayOf(1, 2),
                "00000001/empty/" to ByteArray(0),
                "00000001.metadata" to byteArrayOf(3),
            )
        ThreeDsSaveData.write(FileFolder(inApp), TITLE, save)
        assertTrue(File(inApp, "$titleData/00000001/empty").isDirectory)
        assertArrayEquals(byteArrayOf(1, 2), File(inApp, "$titleData/00000001/deep/save.bin").readBytes())
        val back = ThreeDsSaveData.read(FileFolder(inApp), TITLE)!!
        assertEquals(save.keys, back.keys)
        assertEquals(digestOf(save), digestOf(back))
    }

    @Test
    fun `writing a save removes the files and the empty folders it no longer has`() {
        put(inApp, "$titleData/00000001/old/gone.bin")
        put(inApp, "$titleData/00000001/keep.bin", "old")
        File(inApp, "$titleData/00000001/oldempty").mkdirs()
        put(inApp, "$titleData/00000001/old/.hidden")
        put(inApp, "$titleData/00000001/kept.sync-conflict-20260101-000000-ABC.bin")
        ThreeDsSaveData.write(FileFolder(inApp), TITLE, mapOf("00000001/keep.bin" to "new".toByteArray()))
        assertEquals(setOf("00000001/keep.bin", "00000001/old/"), stored(inApp).getValue(TITLE).files.keys)
        assertEquals("new", File(inApp, "$titleData/00000001/keep.bin").readText())
        assertTrue(!File(inApp, "$titleData/00000001/oldempty").exists())
        assertTrue(!File(inApp, "$titleData/00000001/old/gone.bin").exists())
        assertTrue(File(inApp, "$titleData/00000001/kept.sync-conflict-20260101-000000-ABC.bin").exists())
    }

    @Test
    fun `writing nothing removes the whole save and leaves the others`() {
        put(inApp, "$titleData/00000001/save.bin")
        File(inApp, "$titleData/00000001/empty").mkdirs()
        put(inApp, "$extdata/a.bin")
        ThreeDsSaveData.write(FileFolder(inApp), TITLE, null)
        assertEquals(setOf(EXTDATA), stored(inApp).keys)
        assertNull(ThreeDsSaveData.read(FileFolder(inApp), TITLE))
    }

    @Test
    fun `a name the layout does not build is refused, never turned into a path`() {
        val names =
            listOf(
                "title-0004000-00123400",
                "title-00040000-0012340g",
                "title-00040000-00123400/../x",
                "../title-00040000-00123400",
                "content-00040000-00123400",
                "title-00040000-00123400-x",
                "",
            )
        for (name in names) {
            assertNull(name, ThreeDsSaveData.read(FileFolder(inApp), name))
            assertThrows(name, IOException::class.java) {
                ThreeDsSaveData.write(FileFolder(inApp), name, mapOf("a.bin" to byteArrayOf(1)))
            }
        }
        assertTrue(inApp.walk().none { it.isFile })
    }

    @Test
    fun `a file whose path leaves its save is refused`() {
        for (path in listOf("../a.bin", "a/../../b", "/abs", "a//b", "a\\b", "./a")) {
            assertThrows(path, IOException::class.java) {
                ThreeDsSaveData.write(FileFolder(inApp), TITLE, mapOf(path to byteArrayOf(1)))
            }
        }
        assertTrue(inApp.walk().none { it.isFile })
    }

    @Test
    fun `saves made by the trial app are copied to the save folder at the first start, empty folders too`() {
        put(inApp, "$titleData/00000001/save.bin", "trial")
        put(inApp, "$titleData/00000001.metadata", "m")
        File(inApp, "$titleData/00000001/empty").mkdirs()
        put(inApp, "$extdata/a.bin", "ext")
        val sync = sync()
        assertEquals(emptyList<String>(), sync.setAsideSaves)
        assertEquals("trial", File(inFolder, "$titleData/00000001/save.bin").readText())
        assertEquals("m", File(inFolder, "$titleData/00000001.metadata").readText())
        assertTrue(File(inFolder, "$titleData/00000001/empty").isDirectory)
        assertEquals("ext", File(inFolder, "$extdata/a.bin").readText())
    }

    @Test
    fun `after a start both sides compare equal and the next start changes nothing`() {
        put(inApp, "$titleData/00000001/save.bin")
        File(inApp, "$titleData/00000001/empty").mkdirs()
        sync()
        assertEquals(digests(inApp), digests(inFolder))
        val before = inFolder.walkTopDown().map { it.relativeTo(inFolder).path to it.lastModified() }.toList()
        assertEquals(emptyList<String>(), sync().setAsideSaves)
        assertEquals(before, inFolder.walkTopDown().map { it.relativeTo(inFolder).path to it.lastModified() }.toList())
    }

    @Test
    fun `a save of the folder that the app lacks comes to the app`() {
        put(inFolder, "$titleData/00000001/save.bin", "theirs")
        File(inFolder, "$titleData/00000001/empty").mkdirs()
        sync()
        assertEquals("theirs", File(inApp, "$titleData/00000001/save.bin").readText())
        assertTrue(File(inApp, "$titleData/00000001/empty").isDirectory)
    }

    @Test
    fun `a file the game deleted in a sub-folder is deleted in the folder, the empty folder staying`() {
        put(inApp, "$titleData/00000001/sub/a.bin")
        put(inApp, "$titleData/00000001/keep.bin")
        sync()
        val session =
            SaveDataSession(
                GAME,
                app,
                FileFolder(system),
                FileFolder(tmp.newFolder()),
                FileFolder(tmp.newFolder()),
                START,
            )
        File(inApp, "$titleData/00000001/sub/a.bin").delete()
        assertEquals(SaveWrite.Written, session.save(session.packSaves()))
        assertTrue(!File(inFolder, "$titleData/00000001/sub/a.bin").exists())
        assertTrue(File(inFolder, "$titleData/00000001/sub").isDirectory)
        assertEquals(
            stored(inApp).mapValues {
                digestOf(it.value.files)
            },
            stored(inFolder).mapValues { digestOf(it.value.files) },
        )
        assertEquals(emptyList<String>(), sync().setAsideSaves)
    }

    @Test
    fun `a folder the game removed is removed in the save folder`() {
        put(inApp, "$titleData/00000001/keep.bin")
        File(inApp, "$titleData/00000001/empty").mkdirs()
        sync()
        val session =
            SaveDataSession(
                GAME,
                app,
                FileFolder(system),
                FileFolder(tmp.newFolder()),
                FileFolder(tmp.newFolder()),
                START,
            )
        File(inApp, "$titleData/00000001/empty").delete()
        assertEquals(SaveWrite.Written, session.save(session.packSaves()))
        assertTrue(!File(inFolder, "$titleData/00000001/empty").exists())
    }

    @Test
    fun `a file where the save has a folder is replaced by that folder`() {
        put(inApp, "$titleData/00000001/sub", "in the way")
        put(inApp, "$titleData/00000001/other/deeper", "in the way too")
        val save = mapOf("00000001/sub/a.bin" to byteArrayOf(1), "00000001/other/deeper/b.bin" to byteArrayOf(2))
        ThreeDsSaveData.write(FileFolder(inApp), TITLE, save)
        assertArrayEquals(byteArrayOf(1), File(inApp, "$titleData/00000001/sub/a.bin").readBytes())
        assertArrayEquals(byteArrayOf(2), File(inApp, "$titleData/00000001/other/deeper/b.bin").readBytes())
    }

    @Test
    fun `a folder where the save has a file is replaced by that file, with what it held`() {
        put(inApp, "$titleData/00000001/save.bin/inner/old.bin", "old")
        put(inApp, "$titleData/00000001/save.bin/top.bin", "old")
        File(inApp, "$titleData/00000001/save.bin/emptydir").mkdirs()
        ThreeDsSaveData.write(FileFolder(inApp), TITLE, mapOf("00000001/save.bin" to byteArrayOf(7)))
        assertArrayEquals(byteArrayOf(7), File(inApp, "$titleData/00000001/save.bin").readBytes())
    }

    @Test
    fun `a folder where the save has a file is kept and the write fails when it holds a hidden file`() {
        put(inApp, "$titleData/00000001/save.bin/.hidden", "keep")
        val failure =
            assertThrows(IOException::class.java) {
                ThreeDsSaveData.write(FileFolder(inApp), TITLE, mapOf("00000001/save.bin" to byteArrayOf(7)))
            }
        assertTrue(
            failure.message!!,
            failure.message!!.contains(TITLE) && failure.message!!.contains("00000001/save.bin"),
        )
        assertEquals("keep", File(inApp, "$titleData/00000001/save.bin/.hidden").readText())
    }

    @Test
    fun `a hidden file where the save has a folder is kept and the write fails, naming the save and the path`() {
        put(inApp, "$titleData/00000001/.dot", "keep")
        val failure =
            assertThrows(IOException::class.java) {
                ThreeDsSaveData.write(FileFolder(inApp), TITLE, mapOf("00000001/.dot/x.bin" to byteArrayOf(1)))
            }
        assertTrue(
            failure.message!!,
            failure.message!!.contains(TITLE) && failure.message!!.contains("00000001/.dot"),
        )
        assertEquals("keep", File(inApp, "$titleData/00000001/.dot").readText())
    }

    @Test
    fun `a conflict copy where the save has a folder is kept and the write fails, naming the save`() {
        put(inApp, "$titleData/00000001/sub.sync-conflict-20260101-000000-ABC", "keep")
        val failure =
            assertThrows(IOException::class.java) {
                ThreeDsSaveData.write(
                    FileFolder(inApp),
                    TITLE,
                    mapOf("00000001/sub.sync-conflict-20260101-000000-ABC/x.bin" to byteArrayOf(1)),
                )
            }
        assertTrue(failure.message!!, failure.message!!.contains(TITLE))
    }
}
