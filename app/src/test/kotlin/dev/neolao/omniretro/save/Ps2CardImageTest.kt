package dev.neolao.omniretro.save

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import kotlin.random.Random

private const val FF12 = "BESLES-54355-00"
private const val OKAMI = "BESLES-54439OKAMI"
private const val CLUSTER_RAW_BYTES = 1056

class Ps2CardImageTest {
    private val big = ByteArray(300 * 1024 + 7) { (it * 31).toByte() }

    private fun saveOf(save: TestSave): Ps2CardSave = Ps2CardImage(ps2TestCard(save)).saves().single()

    private fun namesIn(card: ByteArray): List<String> = Ps2CardImage(card).saves().map { it.name }

    @Test
    fun `lists the saves with their serial, date and files`() {
        val files = mapOf("icon.sys" to ByteArray(964) { 3 }, "game" to big, "empty" to ByteArray(0))

        val save = Ps2CardImage(ps2TestCard(TestSave(OKAMI), TestSave(FF12, 24, files))).saves()[1]

        assertEquals(FF12, save.name)
        assertEquals("SLES-54355", save.serial)
        assertEquals(Instant.parse("2026-12-24T03:00:00Z").toEpochMilli(), save.modified)
        assertEquals(files.keys, save.files.keys)
        assertArrayEquals(big, save.files.getValue("game"))
        assertEquals(0, save.files.getValue("empty").size)
    }

    @Test
    fun `gives no serial to a save named otherwise and leaves out the settings of the console`() {
        val saves = Ps2CardImage(ps2TestCard(TestSave("BEDATA-SYSTEM"), TestSave("BWNETCNF"))).saves()

        assertEquals(listOf("BWNETCNF"), saves.map { it.name })
        assertNull(saves.single().serial)
    }

    @Test
    fun `adds a save to a card, which keeps the others`() {
        val card = Ps2CardImage(ps2TestCard(TestSave(OKAMI), TestSave("BWNETCNF")))
        val added = saveOf(TestSave(FF12, 5, mapOf("game" to big, "icon" to ByteArray(10))))

        assertTrue(card.put(added))

        val saves = Ps2CardImage(card.toBytes()).saves()
        assertEquals(listOf(OKAMI, "BWNETCNF", FF12), saves.map { it.name })
        assertTrue(saves[0].hasSameFilesAs(saveOf(TestSave(OKAMI))))
        assertTrue(saves[2].hasSameFilesAs(added))
        assertEquals(added.modified, saves[2].modified)
    }

    @Test
    fun `replaces a save of the same name and gives its room back`() {
        val card = Ps2CardImage(ps2TestCard(TestSave(OKAMI), TestSave(FF12, 1, mapOf("game" to ByteArray(5_000_000)))))
        val newer = saveOf(TestSave(FF12, 2, mapOf("game" to ByteArray(5_000_001) { 9 })))

        assertTrue(card.put(newer))

        val saves = Ps2CardImage(card.toBytes()).saves()
        assertEquals(listOf(OKAMI, FF12), saves.map { it.name })
        assertTrue(saves[1].hasSameFilesAs(newer))
    }

    @Test
    fun `refuses a save the card has no room for and changes nothing`() {
        val before = ps2TestCard(TestSave(OKAMI, 1, mapOf("game" to ByteArray(5_000_000))))
        val card = Ps2CardImage(before)

        assertFalse(card.put(saveOf(TestSave(FF12, 1, mapOf("game" to ByteArray(4_000_000))))))

        assertArrayEquals(before, card.toBytes())
    }

    @Test
    fun `fills a card to its last cluster`() {
        // 8135 clusters: 2 for the root, which grows for its third entry, 2 for the folder of the save, for the same reason.
        val card = Ps2CardImage(ps2TestCard())
        val whole = saveOf(TestSave(FF12, 1, mapOf("game" to ByteArray((8135 - 4) * 1024) { 1 })))

        assertTrue(card.put(whole))

        assertTrue(
            Ps2CardImage(card.toBytes())
                .saves()
                .single()
                .hasSameFilesAs(whole),
        )
        assertFalse(card.put(saveOf(TestSave(OKAMI))))
    }

    @Test
    fun `clears the saves but not the settings of the console, and reuses their entries`() {
        val card = Ps2CardImage(ps2TestCard(TestSave("BEDATA-SYSTEM"), TestSave(OKAMI), TestSave(FF12)))

        card.clear()
        assertEquals(emptyList<String>(), namesIn(card.toBytes()))
        card.put(saveOf(TestSave(FF12)))
        card.put(saveOf(TestSave(OKAMI)))

        assertEquals(listOf(FF12, OKAMI), namesIn(card.toBytes()))
        assertEquals(
            ps2TestCard(TestSave("BEDATA-SYSTEM"), TestSave(OKAMI), TestSave(FF12)).freeEntries(),
            card.toBytes().freeEntries(),
        )
    }

    @Test
    fun `writes the codes the format describes`() {
        val file = ByteArray(CLUSTER_RAW_BYTES)
        val cluster = ByteArray(1024)
        cluster[0] = 1
        cluster[128 + 5] = 0x80.toByte()

        Ps2CardPages(file).writeCluster(0, cluster)

        val codes = file.copyOfRange(512, 528).map { it.toInt() and 0xFF }
        assertEquals(listOf(0x70, 0x00, 0x7F, 0x07, 0x05, 0x7A, 0x77, 0x7F, 0x7F, 0x77, 0x7F, 0x7F, 0, 0, 0, 0), codes)
    }

    @Test
    fun `refuses a card with a damaged cluster`() {
        val card = ps2TestCard(TestSave(FF12))
        val lastUsed = 41 + 1 + 2 + 2
        card[lastUsed * CLUSTER_RAW_BYTES + 100] = 77

        assertThrows(MemoryCardDamagedException::class.java) { Ps2CardImage(card).saves() }
    }

    @Test
    fun `refuses a card that is not formatted or was being written`() {
        val interrupted = ps2TestCard()
        Ps2CardPages(interrupted).writeCluster(1022 * 8, ByteArray(1024).also { it[0] = 3 })

        assertThrows(MemoryCardDamagedException::class.java) { Ps2CardImage(ByteArray(8_650_752) { -1 }) }
        assertThrows(MemoryCardDamagedException::class.java) { Ps2CardImage(ByteArray(10)) }
        assertThrows(MemoryCardDamagedException::class.java) { Ps2CardImage(interrupted) }
    }

    @Test
    fun `refuses a card with two saves on the same clusters`() {
        val card = ps2TestCard(TestSave(FF12), TestSave(OKAMI))
        val pages = Ps2CardPages(card)
        // The second half of the root: its entries 2 and 3, whose first cluster is at byte 16.
        val saves = pages.readCluster(42)
        saves.copyInto(saves, 512 + 16, 16, 20)
        pages.writeCluster(42, saves)

        assertThrows(MemoryCardDamagedException::class.java) { Ps2CardImage(card) }
    }

    @Test
    fun `reads or refuses a card with any content under valid codes`() {
        val random = Random(1)
        val added = saveOf(TestSave("BWNETCNF"))
        var refused = 0
        repeat(300) {
            val card = ps2TestCard(TestSave(FF12), TestSave(OKAMI))
            val pages = Ps2CardPages(card)
            val cluster = listOf(0, 8, 9, 41, 42, 43, 44).random(random)
            val bytes = pages.readCluster(cluster)
            repeat(4) { bytes[random.nextInt(0x28, 600)] = random.nextInt().toByte() }
            pages.writeCluster(cluster, bytes)
            try {
                val image = Ps2CardImage(card)
                image.saves().forEach { it.files }
                image.put(added)
                image.clear()
            } catch (e: MemoryCardDamagedException) {
                refused++
            }
        }
        assertTrue(refused > 0)
    }

    @Test
    fun `refuses a card whose clusters loop`() {
        val card = ps2TestCard()
        val pages = Ps2CardPages(card)
        val table = pages.readCluster(9)
        byteArrayOf(0, 0, 0, 0x80.toByte()).copyInto(table)
        pages.writeCluster(9, table)

        assertThrows(MemoryCardDamagedException::class.java) { Ps2CardImage(card).saves() }
    }

    private fun ByteArray.freeEntries(): Int =
        (0 until 32).sumOf { index ->
            val cluster = Ps2CardPages(this).readCluster(9 + index)
            (0 until 256).count { cluster[it * 4 + 3].toInt() == 0x7F }
        }
}
