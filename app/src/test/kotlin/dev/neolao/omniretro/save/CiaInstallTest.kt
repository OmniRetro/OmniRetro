package dev.neolao.omniretro.save

import dev.neolao.omniretro.folder.FileFolder
import dev.neolao.omniretro.rom.CiaKind
import dev.neolao.omniretro.rom.TEST_DLC_ID
import dev.neolao.omniretro.rom.TEST_GAME_ID
import dev.neolao.omniretro.rom.TEST_UPDATE_ID
import dev.neolao.omniretro.rom.TestContent
import dev.neolao.omniretro.rom.ciaBytes
import dev.neolao.omniretro.rom.ncchContent
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream

private const val ZEROS = "00000000000000000000000000000000"

class CiaInstallTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var core: File
    private val titles get() = File(core, "Azahar/sdmc/Nintendo 3DS/$ZEROS/$ZEROS/title")
    private val staging get() = File(core, "Azahar/installing")

    private val main = ncchContent(programId = TEST_UPDATE_ID)
    private val second = ncchContent(size = 0x200)

    @Before
    fun setUp() {
        core = tmp.newFolder("core-saves")
    }

    private fun install(
        bytes: ByteArray,
        game: Long = TEST_GAME_ID,
        progress: MutableList<Pair<Long, Long>> = ArrayList(),
        cancelled: () -> Boolean = { false },
        open: () -> InputStream = { ByteArrayInputStream(bytes) },
        size: Long = bytes.size.toLong(),
    ) = installCia(core, game, open, size, { done, total -> progress += done to total }, cancelled)

    private fun update(vararg contents: TestContent) = ciaBytes(TEST_UPDATE_ID, contents.toList())

    private fun contentOf(
        high: String,
        low: String = "00123400",
    ) = File(titles, "$high/$low/content")

    private fun treeOf(root: File): Map<String, Long> =
        root
            .walkTopDown()
            .filter { it.isFile }
            .associate { it.relativeTo(root).path to it.length() }

    @Test
    fun `installs an update as its TMD and each content as an app file`() {
        val bytes = update(TestContent(0, main), TestContent(0xAB, second))

        val result = install(bytes)

        assertEquals(CiaInstall.Installed(CiaKind.UPDATE), result)
        val content = contentOf("0004000e")
        assertEquals(setOf("00000000.tmd", "00000000.app", "000000ab.app"), content.list()!!.toSet())
        assertArrayEquals(bytes.copyOfRange(0x2100, 0x2100 + 0xB64), File(content, "00000000.tmd").readBytes())
        assertArrayEquals(main, File(content, "00000000.app").readBytes())
        assertArrayEquals(second, File(content, "000000ab.app").readBytes())
    }

    @Test
    fun `installs a DLC with an optional second content in the folder 00000000, without the contents it lacks`() {
        val bytes =
            ciaBytes(
                TEST_DLC_ID,
                listOf(
                    TestContent(0x10, main),
                    TestContent(0x11, second, optional = true),
                    TestContent(0x12, second, optional = true, present = false),
                ),
            )

        val result = install(bytes)

        assertEquals(CiaInstall.Installed(CiaKind.DLC), result)
        val content = contentOf("0004008c")
        assertEquals(setOf("00000000.tmd", "00000000/00000010.app", "00000000/00000011.app"), treeOf(content).keys)
    }

    @Test
    fun `replaces what was installed for the title and leaves the save alone`() {
        val old = File(contentOf("0004000e"), "000000aa.app").also { it.parentFile!!.mkdirs() }
        old.writeText("old")
        val saveFile = File(titles, "00040000/00123400/data/00000001/save.bin").also { it.parentFile!!.mkdirs() }
        saveFile.writeText("save")
        File(titles, "0004000e/00123400/data").mkdirs()
        File(titles, "0004000e/00123400/data/keep").writeText("kept")

        install(update(TestContent(0, main)))

        assertFalse(old.exists())
        assertTrue(File(contentOf("0004000e"), "00000000.app").exists())
        assertEquals("kept", File(titles, "0004000e/00123400/data/keep").readText())
        assertEquals("save", saveFile.readText())
        assertFalse(staging.exists() && staging.walkTopDown().any { it.isFile })
    }

    @Test
    fun `an installation is no save`() {
        install(update(TestContent(0, main)))

        val saves = ThreeDsSaveData.stored(FileFolder(File(core, "Azahar/sdmc/Nintendo 3DS/$ZEROS/$ZEROS")))

        assertTrue(saves.isEmpty())
    }

    @Test
    fun `refuses a cia that is not an update or a DLC of the game and installs nothing`() {
        val encrypted = update(TestContent(0, ByteArray(0x400) { it.toByte() }))
        val results =
            listOf(
                CiaInstall.Encrypted to install(encrypted),
                CiaInstall.AnotherGame to install(update(TestContent(0, main)), game = 0x0004000000999900L),
                CiaInstall.IsGame to install(ciaBytes(TEST_GAME_ID, listOf(TestContent(0, main)))),
                CiaInstall.OtherKind to install(ciaBytes(0x0004001000123400L, listOf(TestContent(0, main)))),
                CiaInstall.Damaged to install(update(TestContent(0, main)).copyOf(0x3000)),
            )

        for ((expected, actual) in results) {
            assertEquals(expected, actual)
        }
        assertFalse(titles.exists())
    }

    @Test
    fun `refuses a cia that needs more room than the device has`() {
        val bytes = update(TestContent(0, main))
        bytes[0x1F] = 0x01
        bytes[0x2100 + 0x140 + 0x9C4 + 8] = 0x01

        val result = install(bytes, size = Long.MAX_VALUE)

        assertTrue(result is CiaInstall.NotEnoughRoom)
        result as CiaInstall.NotEnoughRoom
        assertEquals(0x0100000000000400L + 0xB34L, result.needed)
        assertTrue(result.free < result.needed)
        assertFalse(titles.exists())
    }

    @Test
    fun `reports the bytes copied up to the total`() {
        val progress = ArrayList<Pair<Long, Long>>()

        install(update(TestContent(0, main), TestContent(1, second)), progress = progress)

        assertEquals(0x600L, progress.last().first)
        assertTrue(progress.all { it.second == 0x600L })
        assertEquals(progress.map { it.first }.sorted(), progress.map { it.first })
    }

    @Test
    fun `a cancelled installation leaves the previous content and no leftover`() {
        File(contentOf("0004000e"), "000000aa.app").also { it.parentFile!!.mkdirs() }.writeText("old")

        val result = install(update(TestContent(0, main)), cancelled = { true })

        assertEquals(CiaInstall.Cancelled, result)
        assertEquals(setOf("000000aa.app"), treeOf(contentOf("0004000e")).keys)
        assertFalse(staging.walkTopDown().any { it.isFile })
    }

    @Test
    fun `an installation that fails midway leaves the previous content and no leftover`() {
        File(contentOf("0004000e"), "000000aa.app").also { it.parentFile!!.mkdirs() }.writeText("old")
        val bytes = update(TestContent(0, main), TestContent(1, second))
        val result =
            install(bytes, open = {
                object : ByteArrayInputStream(bytes) {
                    override fun read(
                        b: ByteArray,
                        off: Int,
                        len: Int,
                    ): Int {
                        if (pos >= 0x2C80 + 0x400) {
                            throw IOException("broken")
                        }
                        return super.read(b, off, len)
                    }
                }
            })

        assertTrue(result is CiaInstall.Failed)
        assertEquals(setOf("000000aa.app"), treeOf(contentOf("0004000e")).keys)
        assertFalse(staging.walkTopDown().any { it.isFile })
    }

    @Test
    fun `lists the update and the DLC of the game with their size, and no other`() {
        install(update(TestContent(0, main)))
        install(ciaBytes(TEST_DLC_ID, listOf(TestContent(0, main), TestContent(1, second, optional = true))))
        File(
            contentOf("0004000e", "00999900"),
            "00000000.app",
        ).also { it.parentFile!!.mkdirs() }.writeText("other game")

        val listed = installedContentOf(core, TEST_GAME_ID)

        assertEquals(listOf(CiaKind.UPDATE, CiaKind.DLC), listed.map { it.kind })
        assertEquals(listOf(0xB34L + 0x400, 0xB64L + 0x600), listed.map { it.size })
    }

    @Test
    fun `lists nothing when nothing is installed`() {
        assertEquals(emptyList<InstalledContent>(), installedContentOf(core, TEST_GAME_ID))
    }

    @Test
    fun `removes only the kind asked and never the save`() {
        install(update(TestContent(0, main)))
        install(ciaBytes(TEST_DLC_ID, listOf(TestContent(0, main))))
        val saveFile = File(titles, "0004000e/00123400/data/save.bin").also { it.parentFile!!.mkdirs() }
        saveFile.writeText("save")

        removeInstalledContent(core, TEST_GAME_ID, CiaKind.UPDATE)

        assertEquals(listOf(CiaKind.DLC), installedContentOf(core, TEST_GAME_ID).map { it.kind })
        assertEquals("save", saveFile.readText())
        removeInstalledContent(core, TEST_GAME_ID, CiaKind.UPDATE)
        assertEquals(listOf(CiaKind.DLC), installedContentOf(core, TEST_GAME_ID).map { it.kind })
    }

    @Test
    fun `never removes the content of the game itself`() {
        val gameFile = File(titles, "00040000/00123400/content/00000000.tmd").also { it.parentFile!!.mkdirs() }
        gameFile.writeText("game")

        removeInstalledContent(core, TEST_GAME_ID, CiaKind.GAME)

        assertEquals("game", gameFile.readText())
    }

    @Test
    fun `puts back the previous content when an interruption came between the two renames`() {
        val title = File(staging, "0004000e-00123400")
        File(title, "old/000000aa.app").also { it.parentFile!!.mkdirs() }.writeText("old")
        File(title, "new/00000000.app").also { it.parentFile!!.mkdirs() }.writeText("new")

        val listed = installedContentOf(core, TEST_GAME_ID)

        assertEquals(setOf("000000aa.app"), treeOf(contentOf("0004000e")).keys)
        assertEquals(listOf(CiaKind.UPDATE), listed.map { it.kind })
        assertFalse(title.exists())
    }

    @Test
    fun `removes the leftovers of an interrupted installation the next time`() {
        File(contentOf("0004000e"), "00000000.app").also { it.parentFile!!.mkdirs() }.writeText("done")
        val title = File(staging, "0004000e-00123400")
        File(title, "old/000000aa.app").also { it.parentFile!!.mkdirs() }.writeText("old")
        File(title, "new/half.app").also { it.parentFile!!.mkdirs() }.writeText("half")
        File(title, "trash/x").also { it.parentFile!!.mkdirs() }.writeText("x")

        install(update(TestContent(0, main)))

        assertFalse(staging.walkTopDown().any { it.isFile })
        assertEquals(setOf("00000000.tmd", "00000000.app"), treeOf(contentOf("0004000e")).keys)
    }

    @Test
    fun `refuses an update that holds no content`() {
        val bytes = update(TestContent(0, main, present = false))

        assertEquals(CiaInstall.Damaged, install(bytes))
        assertFalse(titles.exists())
    }

    @Test
    fun `refuses empty contents, which would each become a file without reading anything`() {
        val empty = List(200) { TestContent(it + 1L, ByteArray(0)) }

        // Placed first, each one starts where the real content does: it looks decrypted.
        val result = install(update(*empty.toTypedArray(), TestContent(0, main)))

        assertEquals(CiaInstall.Damaged, result)
        assertFalse(titles.exists())
    }
}
