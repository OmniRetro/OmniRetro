package dev.neolao.omniretro.save

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

private const val BLOCK = 512

class VmuCardImageTest {
    private fun image(vararg saves: TestVmuSave) = VmuCardImage(vmuTestCard(*saves))

    private fun saveOf(save: TestVmuSave): VmuSave = image(save).saves().single()

    private fun block(
        card: ByteArray,
        number: Int,
    ): ByteArray = card.copyOfRange(number * BLOCK, (number + 1) * BLOCK)

    private fun shortAt(
        card: ByteArray,
        offset: Int,
    ): Int = (card[offset].toInt() and 0xFF) or ((card[offset + 1].toInt() and 0xFF) shl 8)

    private fun fatOf(
        card: ByteArray,
        block: Int,
    ): Int = shortAt(card, 254 * BLOCK + 2 * block)

    @Test
    fun `the test card follows the layout of KallistiOS`() {
        val card = vmuTestCard(TestVmuSave("ONE", blocks = 3), TestVmuSave("GAME", blocks = 2, miniGame = true))

        assertEquals(131_072, card.size)
        // vmu_root_t: magic at 0, fat_loc 0x46, fat_size 0x48, dir_loc 0x4A, dir_size 0x4C, blk_cnt 0x50, in block 255.
        assertEquals(16, (0 until 16).count { card[255 * BLOCK + it] == 0x55.toByte() })
        assertEquals(
            listOf(254, 1, 253, 13, 200),
            listOf(0x46, 0x48, 0x4A, 0x4C, 0x50).map {
                shortAt(
                    card,
                    255 * BLOCK + it,
                )
            },
        )
        // vmu_dir_t is 32 bytes: the second entry starts at byte 32 of block 253, its type at 0 and its first block at 2.
        assertEquals(0xCC.toByte(), card[253 * BLOCK + 32])
        assertEquals(0, card[253 * BLOCK + 32 + 2].toInt())
        assertEquals(199, card[253 * BLOCK + 2].toInt() and 0xFF)
        assertEquals(0xFFFA, fatOf(card, 197))
        assertEquals(0xFFFC, fatOf(card, 196))
    }

    @Test
    fun `reads the name, the description, the date and the blocks of each save`() {
        val image =
            image(TestVmuSave("SONIC_ADV_01", day = 5, blocks = 3, description = "ソニック", longDescription = "SAVE DATA"))

        val save = image.saves().single()

        assertEquals("SONIC_ADV_01", save.name)
        assertEquals("ソニック SAVE DATA", save.description)
        assertEquals("ソニック SAVE DATA (SONIC_ADV_01)", save.label)
        assertEquals(vmuDate(5), save.modified)
        assertEquals(3 * BLOCK, save.blocks.size)
    }

    @Test
    fun `cuts the name at its padding and says nothing of a header that does not fit`() {
        val card = vmuTestCard(TestVmuSave("AB", blocks = 1))
        card[253 * BLOCK + 4 + 2] = 0

        val save = VmuCardImage(card).saves().single()

        assertEquals("AB", save.name)
        assertEquals("", save.description)
    }

    @Test
    fun `puts a save on the highest free blocks and keeps the fields of its entry`() {
        val source =
            saveOf(TestVmuSave("NEW", day = 7, blocks = 2, description = "HELLO", copyFlag = 0xFF, headerBlock = 1))
        val image = image(TestVmuSave("OLD", blocks = 3))

        assertTrue(image.put(source))

        val card = image.toBytes()
        assertEquals(listOf("OLD", "NEW"), VmuCardImage(card).saves().map { it.name })
        val written = VmuCardImage(card).saves().last()
        assertEquals(vmuDate(7), written.modified)
        assertEquals(1, written.entry.headerBlock)
        assertEquals(0xFF.toByte(), written.entry.bytes[1])
        assertArrayEquals(source.blocks, written.blocks)
        assertEquals(196, written.entry.firstBlock)
        assertEquals(195, fatOf(card, 196))
        assertEquals(0xFFFA, fatOf(card, 195))
        assertEquals(source.blocks.copyOfRange(0, BLOCK).toList(), block(card, 196).toList())
    }

    @Test
    fun `replaces the save of the same name and frees its blocks`() {
        val bigger = saveOf(TestVmuSave("ONE", day = 9, blocks = 5))
        val image = image(TestVmuSave("ONE", blocks = 2), TestVmuSave("TWO", blocks = 1))

        assertTrue(image.put(bigger))

        val saves = VmuCardImage(image.toBytes()).saves()
        assertEquals(listOf("ONE", "TWO"), saves.map { it.name })
        assertEquals(5 * BLOCK, saves[0].blocks.size)
        assertEquals(vmuDate(9), saves[0].modified)
        assertEquals(199, saves[0].entry.firstBlock)
        assertEquals(
            listOf(198, 196, 195, 194, 0xFFFA),
            listOf(199, 198, 196, 195, 194).map { fatOf(image.toBytes(), it) },
        )
        assertEquals(197, saves[1].entry.firstBlock)
    }

    @Test
    fun `clears every save and frees their blocks`() {
        val image = image(TestVmuSave("ONE"), TestVmuSave("GAME", miniGame = true), TestVmuSave("TWO"))

        image.clear()

        val card = image.toBytes()
        assertEquals(emptyList<VmuSave>(), VmuCardImage(card).saves())
        assertTrue((0 until 200).all { fatOf(card, it) == 0xFFFC })
        assertTrue(image.put(saveOf(TestVmuSave("ONE", blocks = 200))))
    }

    @Test
    fun `refuses a save when the card has no room in blocks and changes nothing`() {
        val card = vmuTestCard(TestVmuSave("BIG", blocks = 199))
        val image = VmuCardImage(card)

        assertFalse(image.put(saveOf(TestVmuSave("TWO", blocks = 2))))
        assertTrue(image.put(saveOf(TestVmuSave("ONE", blocks = 1))))
        assertFalse(VmuCardImage(card).put(saveOf(TestVmuSave("TWO", blocks = 2))))
        assertArrayEquals(card, VmuCardImage(card).toBytes())
    }

    @Test
    fun `refuses a save when the directory is full`() {
        val saves = (1..16).map { TestVmuSave("S$it", blocks = 1) }.toTypedArray()
        val card = vmuTestCard(*saves, directoryBlocks = 1)
        val image = VmuCardImage(card)

        assertFalse(image.put(saveOf(TestVmuSave("EXTRA", blocks = 1))))
        assertTrue(image.put(saveOf(TestVmuSave("S3", day = 2, blocks = 1))))
        assertEquals(16, VmuCardImage(image.toBytes()).saves().size)
    }

    @Test
    fun `puts a mini-game at the start of the card`() {
        val game = saveOf(TestVmuSave("GAME", blocks = 4, miniGame = true))
        val image = image(TestVmuSave("DATA", blocks = 2))

        assertTrue(image.put(game))

        val card = image.toBytes()
        val written = VmuCardImage(card).saves().single { it.name == "GAME" }
        assertEquals(0, written.entry.firstBlock)
        assertTrue(written.entry.isMiniGame)
        assertEquals(listOf(1, 2, 3, 0xFFFA), (0..3).map { fatOf(card, it) })
    }

    @Test
    fun `leaves a mini-game out when the start of the card is taken`() {
        val image = image(TestVmuSave("DATA", blocks = 1, at = listOf(2)))

        assertFalse(image.put(saveOf(TestVmuSave("GAME", blocks = 4, miniGame = true))))
        assertTrue(image.put(saveOf(TestVmuSave("GAME", blocks = 2, miniGame = true))))
    }

    @Test
    fun `puts a data file in the holes of a fragmented card`() {
        val image =
            image(TestVmuSave("A", blocks = 2, at = listOf(199, 5)), TestVmuSave("B", blocks = 1, at = listOf(198)))

        assertTrue(image.put(saveOf(TestVmuSave("C", day = 3, blocks = 3))))

        val written = VmuCardImage(image.toBytes()).saves().single { it.name == "C" }
        assertEquals(197, written.entry.firstBlock)
        assertEquals(3 * BLOCK, written.blocks.size)
        assertEquals(3, VmuCardImage(image.toBytes()).saves().size)
    }

    @Test
    fun `reads no date as 0 when it is not one`() {
        val card = vmuTestCard(TestVmuSave("ONE"))
        card.fill(0xFF.toByte(), 253 * BLOCK + 16, 253 * BLOCK + 24)

        assertEquals(0L, VmuCardImage(card).saves().single().modified)
    }

    @Test
    fun `refuses a card that is damaged`() {
        val looping = vmuTestCard(TestVmuSave("ONE", blocks = 3)).also { setFat(it, 197, 199) }
        val shared = vmuTestCard(TestVmuSave("ONE", blocks = 2), TestVmuSave("TWO", blocks = 2, at = listOf(198, 190)))
        val outside = vmuTestCard(TestVmuSave("ONE", blocks = 2)).also { setFat(it, 199, 230) }
        val short = vmuTestCard(TestVmuSave("ONE", blocks = 2)).also { setFat(it, 199, 0xFFFA) }
        val long = vmuTestCard(TestVmuSave("ONE", blocks = 2)).also { setFat(it, 198, 100) }
        val unformatted = vmuTestCard(TestVmuSave("ONE")).also { it[255 * BLOCK] = 0 }
        val geometry = vmuTestCard(TestVmuSave("ONE")).also { it[255 * BLOCK + 0x50] = 250.toByte() }
        val unknownType = vmuTestCard(TestVmuSave("ONE")).also { it[253 * BLOCK] = 0x44 }

        for (card in listOf(
            looping,
            shared,
            outside,
            short,
            long,
            unformatted,
            geometry,
            unknownType,
            ByteArray(1000),
        )) {
            assertThrows(MemoryCardDamagedException::class.java) { VmuCardImage(card).saves() }
        }
    }
}
