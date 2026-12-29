package dev.neolao.omniretro.save

import dev.neolao.omniretro.folder.FaultyFolder
import dev.neolao.omniretro.folder.FileFolder
import dev.neolao.omniretro.folder.Folder
import dev.neolao.omniretro.rom.PS2_SYSTEM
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

private const val FF12 = "BESLES-54355-00"
private const val OKAMI = "BESLES-54439OKAMI"
private val FF12_GAME = MemoryCardGame("Final Fantasy XII", "FF XII (France)", "SLES-54355")
private val OKAMI_GAME = MemoryCardGame("Okami", "Okami (Europe)", "SLES-54439")

class Ps2MemoryCardCopyTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var system: File
    private lateinit var backups: File
    private lateinit var core: File
    private lateinit var aside: File
    private val shared get() = File(system, "pcsx2/Mcd001.ps2")
    private val ff12Card get() = File(system, "Final Fantasy XII.ps2")
    private val okamiCard get() = File(system, "Okami.ps2")

    @Before
    fun setUp() {
        system = tmp.newFolder("ps2")
        backups = tmp.newFolder("backups")
        core = tmp.newFolder("core-saves")
        aside = tmp.newFolder("aside")
        shared.parentFile!!.mkdirs()
    }

    private fun copy(
        to: MemoryCardChoice,
        answers: Map<MemoryCardConflict, Boolean> = emptyMap(),
        backupsFolder: Folder = FileFolder(backups),
    ): MemoryCardCopyResult {
        val appCards = AppMemoryCards(FileFolder(core), FileFolder(aside)) { "folder" }
        return MemoryCardCopy(
            PS2_SYSTEM,
            FileFolder(system),
            appCards,
            backupsFolder,
            listOf(FF12_GAME, OKAMI_GAME),
        ).copy(to, answers, emptyMap())
    }

    private fun report(result: MemoryCardCopyResult): MemoryCardCopyReport =
        (result as MemoryCardCopyResult.Done).report

    private fun copyAll(to: MemoryCardChoice): MemoryCardCopyReport = report(copy(to))

    private fun damaged(card: ByteArray): ByteArray = card.also { it[42 * 1056 + 80] = 99 }

    private fun savesIn(card: File): Map<String, Long> =
        Ps2CardImage(card.readBytes()).saves().associate {
            it.name to
                it.modified
        }

    private fun modified(day: Int): Long = Ps2CardImage(ps2TestCard(TestSave(FF12, day))).saves().single().modified

    @Test
    fun `gives each save of the shared card to the card of its game`() {
        val card = ps2TestCard(TestSave(FF12, 1), TestSave(OKAMI, 2), TestSave("BESLES-54355-01", 3))
        shared.writeBytes(card)

        val report = copyAll(MemoryCardChoice.PER_GAME)

        assertEquals(
            MemoryCardCopyReport(3, 0, emptyList(), emptyList(), emptyList(), emptyList(), emptyList()),
            report,
        )
        assertEquals(mapOf(FF12 to modified(1), "BESLES-54355-01" to modified(3)), savesIn(ff12Card))
        assertEquals(setOf(OKAMI), savesIn(okamiCard).keys)
        assertArrayEquals(card, shared.readBytes())
    }

    @Test
    fun `names the saves of the shared card whose game is not in the library`() {
        shared.writeBytes(ps2TestCard(TestSave(FF12), TestSave("BASLUS-20312FFX"), TestSave("BWNETCNF")))

        val report = copyAll(MemoryCardChoice.PER_GAME)

        assertEquals(listOf("BASLUS-20312FFX", "BWNETCNF"), report.withoutGame)
        assertEquals(1, report.copied)
    }

    @Test
    fun `gathers the saves of the cards per game on the shared card, which keeps its own`() {
        shared.writeBytes(ps2TestCard(TestSave("BASLUS-20312FFX")))
        val before = shared.readBytes()
        ff12Card.writeBytes(ps2TestCard(TestSave(FF12)))
        File(system, "Unknown game.ps2").writeBytes(ps2TestCard(TestSave(OKAMI)))

        val report = copyAll(MemoryCardChoice.SHARED)

        assertEquals(2, report.copied)
        assertEquals(setOf("BASLUS-20312FFX", FF12, OKAMI), savesIn(shared).keys)
        val backup = unpackSaveData(backups.listFiles()!!.single().readBytes())
        assertArrayEquals(before, backup.getValue("Mcd001.ps2").getValue("Mcd001.ps2"))
    }

    @Test
    fun `creates the shared card, also over one never formatted`() {
        ff12Card.writeBytes(ps2TestCard(TestSave(FF12)))
        shared.writeBytes(ByteArray(8_650_752) { -1 })

        copyAll(MemoryCardChoice.SHARED)

        assertEquals(setOf(FF12), savesIn(shared).keys)
    }

    @Test
    fun `takes a save found on two cards from the one of its game, else the newest`() {
        ff12Card.writeBytes(ps2TestCard(TestSave(FF12, 1), TestSave("BWNETCNF", 9), TestSave(OKAMI, 9)))
        okamiCard.writeBytes(ps2TestCard(TestSave(FF12, 5), TestSave("BWNETCNF", 3), TestSave(OKAMI, 2)))

        copyAll(MemoryCardChoice.SHARED)

        assertEquals(mapOf(FF12 to modified(1), "BWNETCNF" to modified(9), OKAMI to modified(2)), savesIn(shared))
    }

    @Test
    fun `asks about a save that differs, then keeps or replaces it as answered`() {
        shared.writeBytes(ps2TestCard(TestSave(FF12, 8), TestSave(OKAMI)))
        ff12Card.writeBytes(ps2TestCard(TestSave(FF12, 4)))
        val conflict = MemoryCardConflict("Final Fantasy XII.ps2", FF12, "FF XII (France)", modified(8), modified(4))

        assertEquals(MemoryCardCopyResult.Ask(listOf(conflict)), copy(MemoryCardChoice.PER_GAME))
        assertFalse(okamiCard.exists())

        val kept = report(copy(MemoryCardChoice.PER_GAME, mapOf(conflict to false)))
        assertEquals(1, kept.kept)
        assertEquals(1, kept.copied)
        assertEquals(mapOf(FF12 to modified(4)), savesIn(ff12Card))
        assertTrue(backups.listFiles()!!.isEmpty())

        val replaced = report(copy(MemoryCardChoice.PER_GAME, mapOf(conflict to true)))
        assertEquals(1, replaced.copied)
        assertEquals(mapOf(FF12 to modified(8)), savesIn(ff12Card))
        assertEquals(1, backups.listFiles()!!.size)
    }

    @Test
    fun `asks again when the save changed since the answer`() {
        shared.writeBytes(ps2TestCard(TestSave(FF12, 8)))
        ff12Card.writeBytes(ps2TestCard(TestSave(FF12, 4)))
        val asked = (copy(MemoryCardChoice.PER_GAME) as MemoryCardCopyResult.Ask).conflicts.single()
        ff12Card.writeBytes(ps2TestCard(TestSave(FF12, 9)))

        val result = copy(MemoryCardChoice.PER_GAME, mapOf(asked to true))

        assertEquals(MemoryCardCopyResult.Ask(listOf(asked.copy(targetModified = modified(9)))), result)
        assertEquals(mapOf(FF12 to modified(9)), savesIn(ff12Card))
    }

    @Test
    fun `takes the save the app has not copied to the save folder yet`() {
        File(core, "ps2").mkdirs()
        File(core, "ps2/Okami.ps2").writeBytes(ps2TestCard(TestSave(OKAMI, 6)))

        assertEquals(1, copyAll(MemoryCardChoice.SHARED).copied)

        assertEquals(mapOf(OKAMI to modified(6)), savesIn(shared))
        assertEquals(mapOf(OKAMI to modified(6)), savesIn(okamiCard))
    }

    @Test
    fun `says which card had changed on both sides`() {
        File(core, "ps2_shared").mkdirs()
        File(core, "ps2_shared/Mcd001.ps2").writeBytes(ps2TestCard(TestSave(OKAMI, 6)))
        shared.writeBytes(ps2TestCard(TestSave(OKAMI, 7)))

        val report = copyAll(MemoryCardChoice.PER_GAME)

        assertEquals(listOf("Mcd001.ps2"), report.setAsideCards)
        assertEquals(mapOf(OKAMI to modified(7)), savesIn(okamiCard))
        assertEquals(1, aside.listFiles()!!.size)
    }

    @Test
    fun `writes nothing when the card cannot be backed up`() {
        val card = ps2TestCard(TestSave(OKAMI))
        shared.writeBytes(card)
        ff12Card.writeBytes(ps2TestCard(TestSave(FF12)))

        assertThrows(IOException::class.java) {
            copy(MemoryCardChoice.SHARED, backupsFolder = FaultyFolder(FileFolder(backups), failAt = 1))
        }

        assertArrayEquals(card, shared.readBytes())
    }

    @Test
    fun `leaves a damaged shared card as it is, whichever the way`() {
        val card = damaged(ps2TestCard(TestSave(OKAMI)))
        shared.writeBytes(card)
        ff12Card.writeBytes(ps2TestCard(TestSave(FF12)))

        for (choice in MemoryCardChoice.entries) {
            val report = copyAll(choice)

            assertEquals(listOf("Mcd001.ps2"), report.unusableCards.map { it.name })
            assertEquals(0, report.copied)
            assertArrayEquals(card, shared.readBytes())
        }
        assertFalse(okamiCard.exists())
    }

    @Test
    fun `does nothing the second time`() {
        shared.writeBytes(ps2TestCard(TestSave(FF12)))
        copyAll(MemoryCardChoice.PER_GAME)
        val card = ff12Card.readBytes()

        val report = copyAll(MemoryCardChoice.PER_GAME)

        assertEquals(
            MemoryCardCopyReport(0, 0, emptyList(), emptyList(), emptyList(), emptyList(), emptyList()),
            report,
        )
        assertArrayEquals(card, ff12Card.readBytes())
    }

    @Test
    fun `names the saves a full card has no room for and copies the others`() {
        shared.writeBytes(ps2TestCard(TestSave("BASLUS-20312FFX", 1, mapOf("game" to ByteArray(6_000_000)))))
        ff12Card.writeBytes(ps2TestCard(TestSave(FF12, 1, mapOf("game" to ByteArray(4_000_000)))))
        okamiCard.writeBytes(ps2TestCard(TestSave(OKAMI)))

        val report = copyAll(MemoryCardChoice.SHARED)

        assertEquals(listOf(FF12), report.withoutRoom)
        assertEquals(1, report.copied)
        assertEquals(setOf("BASLUS-20312FFX", OKAMI), savesIn(shared).keys)
    }

    @Test
    fun `names a damaged card and leaves it as it is`() {
        val damaged = damaged(ps2TestCard(TestSave(OKAMI)))
        okamiCard.writeBytes(damaged)
        shared.writeBytes(ps2TestCard(TestSave(FF12), TestSave(OKAMI, 2)))

        val toGames = copyAll(MemoryCardChoice.PER_GAME)
        val toShared = copyAll(MemoryCardChoice.SHARED)

        assertEquals(listOf("Okami.ps2"), toGames.unusableCards.map { it.name })
        assertEquals(1, toGames.copied)
        assertEquals(listOf("Okami.ps2"), toShared.unusableCards.map { it.name })
        assertArrayEquals(damaged, okamiCard.readBytes())
    }

    @Test
    fun `leaves out the cards of PCSX2, scratch files and copies of a conflict`() {
        for (name in listOf(
            "Mcd001.ps2",
            "Mcd002.ps2",
            ".syncthing.Okami.ps2",
            "Okami.sync-conflict-20261227-1.ps2",
            "Okami.txt",
        )) {
            File(system, name).writeText("x")
        }
        okamiCard.writeText("x")

        assertEquals(listOf("Okami"), gameCardNamesIn(Ps2MemoryCards, FileFolder(system)))
    }
}
