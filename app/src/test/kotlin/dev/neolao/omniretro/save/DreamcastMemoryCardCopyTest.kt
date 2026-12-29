package dev.neolao.omniretro.save

import dev.neolao.omniretro.folder.FaultyFolder
import dev.neolao.omniretro.folder.FileFolder
import dev.neolao.omniretro.folder.Folder
import dev.neolao.omniretro.rom.DREAMCAST_SYSTEM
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

private val SONIC = MemoryCardGame("Sonic Adventure", "Sonic Adventure (USA)", "")
private val TAXI = MemoryCardGame("Crazy Taxi", "Crazy Taxi (USA)", "")
private val SONIC_EUROPE = MemoryCardGame("Sonic Adventure Europe", "Sonic Adventure (Europe)", "")
private val SONIC_SAVE = TestVmuSave("SONICDATA", day = 3, description = "SONIC ADVENTURE", longDescription = "SAVE")
private val TAXI_SAVE = TestVmuSave("TAXI_01", day = 4)
private val OTHER_SAVE = TestVmuSave("OTHER", day = 5, description = "ZZZ")

class DreamcastMemoryCardCopyTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var system: File
    private lateinit var backups: File
    private lateinit var core: File
    private lateinit var aside: File
    private val shared get() = File(system, "flycast/vmu_save_A1.bin")
    private val sonicCard get() = File(system, "Sonic Adventure.A1.bin")
    private val taxiCard get() = File(system, "Crazy Taxi.A1.bin")
    private val appCards by lazy { AppMemoryCards(FileFolder(core), FileFolder(aside)) { "folder" } }

    @Before
    fun setUp() {
        system = tmp.newFolder("dreamcast")
        backups = tmp.newFolder("backups")
        core = tmp.newFolder("core-saves")
        aside = tmp.newFolder("aside")
        shared.parentFile!!.mkdirs()
    }

    private fun copy(
        to: MemoryCardChoice,
        answers: Map<MemoryCardConflict, Boolean> = emptyMap(),
        owners: Map<ListedSave, String?> = emptyMap(),
        games: List<MemoryCardGame> = listOf(SONIC, TAXI),
        backupsFolder: Folder = FileFolder(backups),
    ): MemoryCardCopyResult =
        MemoryCardCopy(DREAMCAST_SYSTEM, FileFolder(system), appCards, backupsFolder, games).copy(to, answers, owners)

    private fun report(result: MemoryCardCopyResult): MemoryCardCopyReport =
        (result as MemoryCardCopyResult.Done).report

    private fun listed(save: TestVmuSave): ListedSave =
        ListedSave(
            save.name,
            listOf(save.description, save.longDescription).joinToString(" ").trim(),
            vmuDate(save.day),
        )

    private fun savesIn(card: File): Map<String, Long> =
        VmuCardImage(card.readBytes()).saves().associate {
            it.name to
                it.modified
        }

    private fun everyoneChosen(): Map<ListedSave, String?> =
        mapOf(listed(SONIC_SAVE) to "Sonic Adventure", listed(TAXI_SAVE) to "Crazy Taxi", listed(OTHER_SAVE) to null)

    @Test
    fun `proposes a game for each save of the shared card and writes nothing`() {
        shared.writeBytes(vmuTestCard(SONIC_SAVE, TAXI_SAVE, OTHER_SAVE))
        taxiCard.writeBytes(vmuTestCard(TestVmuSave("TAXI_01", day = 1)))
        val before = shared.readBytes()

        val result = copy(MemoryCardChoice.PER_GAME)

        val expected =
            listOf(
                OwnerProposal(listed(SONIC_SAVE), "Sonic Adventure"),
                OwnerProposal(listed(TAXI_SAVE), "Crazy Taxi"),
                OwnerProposal(listed(OTHER_SAVE), null),
            )
        assertEquals(MemoryCardCopyResult.Owners(expected), result)
        assertFalse(sonicCard.exists())
        assertArrayEquals(before, shared.readBytes())
    }

    @Test
    fun `proposes no game when two resemble the description`() {
        shared.writeBytes(vmuTestCard(SONIC_SAVE))

        val result = copy(MemoryCardChoice.PER_GAME, games = listOf(SONIC, SONIC_EUROPE))

        assertEquals(MemoryCardCopyResult.Owners(listOf(OwnerProposal(listed(SONIC_SAVE), null))), result)
    }

    @Test
    fun `proposes no game when the cards of two have a save of that name`() {
        shared.writeBytes(vmuTestCard(TAXI_SAVE))
        sonicCard.writeBytes(vmuTestCard(TestVmuSave("TAXI_01", day = 1)))
        taxiCard.writeBytes(vmuTestCard(TestVmuSave("TAXI_01", day = 2)))

        val result = copy(MemoryCardChoice.PER_GAME)

        assertEquals(MemoryCardCopyResult.Owners(listOf(OwnerProposal(listed(TAXI_SAVE), null))), result)
    }

    @Test
    fun `proposes the game with the longest title found in the description`() {
        shared.writeBytes(vmuTestCard(SONIC_SAVE))
        val shorter = MemoryCardGame("Sonic", "Sonic", "")

        val result = copy(MemoryCardChoice.PER_GAME, games = listOf(shorter, SONIC))

        assertEquals(MemoryCardCopyResult.Owners(listOf(OwnerProposal(listed(SONIC_SAVE), "Sonic Adventure"))), result)
    }

    @Test
    fun `proposes a game whatever the accents and small words of its title`() {
        shared.writeBytes(vmuTestCard(TestVmuSave("DATA", description = "POKEMON LEGEND")))
        val game = MemoryCardGame("Legend", "The Legend of Pokémon", "")

        val result = copy(MemoryCardChoice.PER_GAME, games = listOf(game))

        assertEquals("Legend", (result as MemoryCardCopyResult.Owners).saves.single().proposedGame)
    }

    @Test
    fun `proposes no game for a title too short to be a clue`() {
        shared.writeBytes(vmuTestCard(TestVmuSave("DATA", description = "SF1 RACE")))

        val result = copy(MemoryCardChoice.PER_GAME, games = listOf(MemoryCardGame("F1", "F1", "")))

        assertEquals(null, (result as MemoryCardCopyResult.Owners).saves.single().proposedGame)
    }

    @Test
    fun `gives each save to the game the player chose and leaves the one given to none`() {
        val card = vmuTestCard(SONIC_SAVE, TAXI_SAVE, OTHER_SAVE)
        shared.writeBytes(card)

        val result = report(copy(MemoryCardChoice.PER_GAME, owners = everyoneChosen()))

        assertEquals(2, result.copied)
        assertEquals(emptyList<String>(), result.withoutGame)
        assertEquals(mapOf("SONICDATA" to vmuDate(3)), savesIn(sonicCard))
        assertEquals(mapOf("TAXI_01" to vmuDate(4)), savesIn(taxiCard))
        assertArrayEquals(card, shared.readBytes())
    }

    @Test
    fun `asks again for the saves without an answer and writes nothing before`() {
        shared.writeBytes(vmuTestCard(SONIC_SAVE, TAXI_SAVE))
        val answered = mapOf(listed(SONIC_SAVE) to "Sonic Adventure")

        val result = copy(MemoryCardChoice.PER_GAME, owners = answered)

        assertEquals(listOf(listed(TAXI_SAVE)), (result as MemoryCardCopyResult.Owners).saves.map { it.save })
        assertFalse(sonicCard.exists())
    }

    @Test
    fun `asks again when a save changed since the answer`() {
        shared.writeBytes(vmuTestCard(SONIC_SAVE))
        val owners = mapOf(listed(SONIC_SAVE) to "Sonic Adventure")
        val newer = TestVmuSave("SONICDATA", day = 9, description = "SONIC ADVENTURE", longDescription = "SAVE")
        shared.writeBytes(vmuTestCard(newer))

        val result = copy(MemoryCardChoice.PER_GAME, owners = owners)

        assertEquals(listOf(listed(newer)), (result as MemoryCardCopyResult.Owners).saves.map { it.save })
        assertFalse(sonicCard.exists())
    }

    @Test
    fun `asks nothing and names every save when the library has no Dreamcast game`() {
        shared.writeBytes(vmuTestCard(SONIC_SAVE, TAXI_SAVE))

        val result = report(copy(MemoryCardChoice.PER_GAME, games = emptyList()))

        assertEquals(0, result.copied)
        assertEquals(listOf("SONIC ADVENTURE SAVE (SONICDATA)", "TAXI_01"), result.withoutGame)
    }

    @Test
    fun `asks about a save that differs after the owners, then keeps or replaces it`() {
        shared.writeBytes(vmuTestCard(TestVmuSave("SONICDATA", day = 8, fill = 8)))
        sonicCard.writeBytes(vmuTestCard(TestVmuSave("SONICDATA", day = 4, fill = 4)))
        val owners = mapOf(ListedSave("SONICDATA", "", vmuDate(8)) to "Sonic Adventure")
        val conflict =
            MemoryCardConflict("Sonic Adventure.A1.bin", "SONICDATA", "Sonic Adventure (USA)", vmuDate(8), vmuDate(4))

        assertEquals(MemoryCardCopyResult.Ask(listOf(conflict)), copy(MemoryCardChoice.PER_GAME, owners = owners))

        val kept = report(copy(MemoryCardChoice.PER_GAME, mapOf(conflict to false), owners))
        assertEquals(1, kept.kept)
        assertEquals(mapOf("SONICDATA" to vmuDate(4)), savesIn(sonicCard))
        assertTrue(backups.listFiles()!!.isEmpty())

        val replaced = report(copy(MemoryCardChoice.PER_GAME, mapOf(conflict to true), owners))
        assertEquals(1, replaced.copied)
        assertEquals(mapOf("SONICDATA" to vmuDate(8)), savesIn(sonicCard))
        assertEquals(1, backups.listFiles()!!.size)
    }

    @Test
    fun `asks again about a conflict when the card changed since the answer`() {
        shared.writeBytes(vmuTestCard(TestVmuSave("SONICDATA", day = 8, fill = 8)))
        sonicCard.writeBytes(vmuTestCard(TestVmuSave("SONICDATA", day = 4, fill = 4)))
        val owners = mapOf(ListedSave("SONICDATA", "", vmuDate(8)) to "Sonic Adventure")
        val asked = (copy(MemoryCardChoice.PER_GAME, owners = owners) as MemoryCardCopyResult.Ask).conflicts.single()
        sonicCard.writeBytes(vmuTestCard(TestVmuSave("SONICDATA", day = 9, fill = 9)))

        val result = copy(MemoryCardChoice.PER_GAME, mapOf(asked to true), owners)

        assertEquals(MemoryCardCopyResult.Ask(listOf(asked.copy(targetModified = vmuDate(9)))), result)
        assertEquals(mapOf("SONICDATA" to vmuDate(9)), savesIn(sonicCard))
    }

    @Test
    fun `gathers the saves of the cards per game on the shared card and backs it up`() {
        shared.writeBytes(vmuTestCard(TestVmuSave("KEPT", day = 1)))
        val before = shared.readBytes()
        sonicCard.writeBytes(vmuTestCard(SONIC_SAVE))
        taxiCard.writeBytes(vmuTestCard(TAXI_SAVE))
        val sources = listOf(sonicCard.readBytes(), taxiCard.readBytes())

        val result = report(copy(MemoryCardChoice.SHARED))

        assertEquals(2, result.copied)
        assertEquals(setOf("KEPT", "SONICDATA", "TAXI_01"), savesIn(shared).keys)
        assertArrayEquals(sources[0], sonicCard.readBytes())
        assertArrayEquals(sources[1], taxiCard.readBytes())
        val backup = unpackSaveData(backups.listFiles()!!.single().readBytes())
        assertArrayEquals(before, backup.getValue("vmu_save_A1.bin").getValue("vmu_save_A1.bin"))
    }

    @Test
    fun `creates the shared card, also over one that is all zeros`() {
        shared.writeBytes(ByteArray(131_072))
        sonicCard.writeBytes(vmuTestCard(SONIC_SAVE))

        report(copy(MemoryCardChoice.SHARED))

        assertEquals(setOf("SONICDATA"), savesIn(shared).keys)
        assertTrue(backups.listFiles()!!.isEmpty())
    }

    @Test
    fun `creates the shared card without the save of the source card that is not copied`() {
        sonicCard.writeBytes(vmuTestCard(TestVmuSave("SAME", day = 6, fill = 6, blocks = 3)))
        taxiCard.writeBytes(
            vmuTestCard(TestVmuSave("SAME", day = 2, fill = 2), TestVmuSave("BIG", day = 1, blocks = 198)),
        )

        val result = report(copy(MemoryCardChoice.SHARED))

        assertEquals(listOf("BIG"), result.withoutRoom)
        assertEquals(mapOf("SAME" to vmuDate(6)), savesIn(shared))
    }

    @Test
    fun `writes and backs up nothing when no save finds room`() {
        val full = vmuTestCard(TestVmuSave("KEPT", blocks = 198))
        shared.writeBytes(full)
        sonicCard.writeBytes(vmuTestCard(TestVmuSave("BIG", blocks = 150)))

        val result = report(copy(MemoryCardChoice.SHARED))

        assertEquals(0, result.copied)
        assertArrayEquals(full, shared.readBytes())
        assertTrue(backups.listFiles()!!.isEmpty())
    }

    @Test
    fun `still says which card had changed on both sides after a question`() {
        File(core, "dreamcast_shared").mkdirs()
        File(core, "dreamcast_shared/vmu_save_A1.bin").writeBytes(vmuTestCard(TAXI_SAVE))
        shared.writeBytes(vmuTestCard(SONIC_SAVE))

        assertTrue(copy(MemoryCardChoice.PER_GAME) is MemoryCardCopyResult.Owners)
        val result = report(copy(MemoryCardChoice.PER_GAME, owners = everyoneChosen()))

        assertEquals(listOf("vmu_save_A1.bin"), result.setAsideCards)
    }

    @Test
    fun `takes the newest of two saves of the same name and names the other when it differs`() {
        sonicCard.writeBytes(vmuTestCard(TestVmuSave("SAME", day = 2, fill = 2, description = "OLD")))
        taxiCard.writeBytes(vmuTestCard(TestVmuSave("SAME", day = 6, fill = 6, description = "NEW")))

        val result = report(copy(MemoryCardChoice.SHARED))

        assertEquals(1, result.copied)
        assertEquals(mapOf("SAME" to vmuDate(6)), savesIn(shared))
        assertEquals(listOf("OLD (SAME)"), result.olderVersions)
    }

    @Test
    fun `does not name an older save that has the same contents`() {
        sonicCard.writeBytes(vmuTestCard(TestVmuSave("SAME", day = 2, fill = 7)))
        taxiCard.writeBytes(vmuTestCard(TestVmuSave("SAME", day = 6, fill = 7)))

        val result = report(copy(MemoryCardChoice.SHARED))

        assertEquals(emptyList<String>(), result.olderVersions)
    }

    @Test
    fun `names the game of the card a conflicting save comes from`() {
        shared.writeBytes(vmuTestCard(TestVmuSave("SONICDATA", day = 8, fill = 8)))
        sonicCard.writeBytes(vmuTestCard(TestVmuSave("SONICDATA", day = 4, fill = 4)))

        val asked = (copy(MemoryCardChoice.SHARED) as MemoryCardCopyResult.Ask).conflicts.single()

        assertEquals("Sonic Adventure (USA)", asked.gameTitle)
        assertEquals("vmu_save_A1.bin", asked.card)
    }

    @Test
    fun `takes the newest saves first and names those the shared card has no room for`() {
        sonicCard.writeBytes(vmuTestCard(TestVmuSave("OLDER", day = 1, blocks = 150, description = "OLD")))
        taxiCard.writeBytes(vmuTestCard(TestVmuSave("NEWER", day = 2, blocks = 150)))

        val result = report(copy(MemoryCardChoice.SHARED))

        assertEquals(1, result.copied)
        assertEquals(listOf("OLD (OLDER)"), result.withoutRoom)
        assertEquals(setOf("NEWER"), savesIn(shared).keys)
    }

    @Test
    fun `names a mini-game that cannot sit at the start of the shared card`() {
        shared.writeBytes(vmuTestCard(TestVmuSave("DATA", blocks = 1, at = listOf(0))))
        sonicCard.writeBytes(
            vmuTestCard(TestVmuSave("GAME", blocks = 3, miniGame = true), TestVmuSave("OTHER", day = 2)),
        )

        val result = report(copy(MemoryCardChoice.SHARED))

        assertEquals(listOf("GAME"), result.withoutRoom)
        assertEquals(1, result.copied)
        assertEquals(setOf("DATA", "OTHER"), savesIn(shared).keys)
    }

    @Test
    fun `leaves a damaged card as it is and copies the others`() {
        val damaged = vmuTestCard(SONIC_SAVE).also { setFat(it, 198, 100) }
        sonicCard.writeBytes(damaged)
        taxiCard.writeBytes(vmuTestCard(TAXI_SAVE))

        val result = report(copy(MemoryCardChoice.SHARED))

        assertEquals(listOf("Sonic Adventure.A1.bin"), result.unusableCards.map { it.name })
        assertEquals(setOf("TAXI_01"), savesIn(shared).keys)
        assertArrayEquals(damaged, sonicCard.readBytes())
    }

    @Test
    fun `leaves a damaged shared card as it is`() {
        val damaged = vmuTestCard(SONIC_SAVE).also { setFat(it, 198, 100) }
        shared.writeBytes(damaged)

        val result = report(copy(MemoryCardChoice.PER_GAME))

        assertEquals(listOf("vmu_save_A1.bin"), result.unusableCards.map { it.name })
        assertArrayEquals(damaged, shared.readBytes())
        assertFalse(sonicCard.exists())
    }

    @Test
    fun `writes nothing when the card cannot be backed up`() {
        val card = vmuTestCard(TestVmuSave("KEPT"))
        shared.writeBytes(card)
        sonicCard.writeBytes(vmuTestCard(SONIC_SAVE))

        assertThrows(IOException::class.java) {
            copy(MemoryCardChoice.SHARED, backupsFolder = FaultyFolder(FileFolder(backups), failAt = 1))
        }

        assertArrayEquals(card, shared.readBytes())
    }

    @Test
    fun `takes the card the app has not copied to the save folder yet`() {
        File(core, "dreamcast").mkdirs()
        File(core, "dreamcast/Sonic Adventure.A1.bin").writeBytes(vmuTestCard(SONIC_SAVE))

        assertEquals(1, report(copy(MemoryCardChoice.SHARED)).copied)

        assertEquals(setOf("SONICDATA"), savesIn(shared).keys)
        assertEquals(setOf("SONICDATA"), savesIn(sonicCard).keys)
    }

    @Test
    fun `leaves out the card of the emulator, scratch files and copies of a conflict`() {
        for (name in listOf(
            "vmu_save_A1.bin",
            ".syncthing.Sonic Adventure.A1.bin",
            "Sonic Adventure.sync-conflict-20261227-1.A1.bin",
            "Sonic Adventure.txt",
        )) {
            File(system, name).writeText("x")
        }
        sonicCard.writeText("x")

        assertEquals(listOf("Sonic Adventure"), gameCardNamesIn(DreamcastMemoryCards, FileFolder(system)))
    }
}
