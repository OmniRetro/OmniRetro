package dev.neolao.omniretro.rom

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CiaFileTest {
    private val main = ncchContent()
    private val manual = ncchContent(size = 0x200)

    private fun read(bytes: ByteArray) = ciaOf(bytes.size.toLong(), readerOf(bytes))

    @Test
    fun `reads the kind, title id and contents of a game`() {
        val cia = read(ciaBytes(TEST_GAME_ID, listOf(TestContent(0, main), TestContent(0xAB, manual))))!!

        assertEquals(CiaKind.GAME, cia.kind)
        assertEquals(TEST_GAME_ID, cia.titleId)
        assertEquals(listOf(0L, 0xABL), cia.contents.map { it.id })
        assertEquals(listOf(0x2C80L, 0x3080L), cia.contents.map { it.offset })
        assertEquals(listOf(0x400L, 0x200L), cia.contents.map { it.size })
        assertEquals(0x2100L, cia.tmdOffset)
        assertEquals(0xB64, cia.tmdSize)
        assertEquals(cia.contents[0], cia.mainContent)
    }

    @Test
    fun `tells game, demo, update, DLC and any other title apart`() {
        val kinds =
            mapOf(
                0x0004000000000001L to CiaKind.GAME,
                0x0004000200000001L to CiaKind.GAME,
                0x0004000E00000001L to CiaKind.UPDATE,
                0x0004008C00000001L to CiaKind.DLC,
                0x0004001000000001L to CiaKind.OTHER,
                0x0004000100000001L to CiaKind.OTHER,
            )
        for ((id, kind) in kinds) {
            assertEquals(id.toString(16), kind, read(ciaBytes(id, listOf(TestContent(0, main))))?.kind)
        }
    }

    @Test
    fun `places the contents after the ones the file lacks`() {
        val bytes =
            ciaBytes(
                TEST_DLC_ID,
                listOf(
                    TestContent(0, main),
                    TestContent(1, manual, optional = true, present = false),
                    TestContent(2, ncchContent(size = 0x300), optional = true),
                ),
            )

        val cia = read(bytes)!!

        assertEquals(listOf(0L, 2L), cia.contents.map { it.id })
        assertEquals(listOf(0x2CC0L, 0x30C0L), cia.contents.map { it.offset })
        assertEquals(listOf(0, 2), cia.contents.map { it.index })
        assertTrue(cia.secondContentIsOptional)
    }

    @Test
    fun `a second content that is not optional is said so`() {
        assertFalse(
            read(
                ciaBytes(TEST_GAME_ID, listOf(TestContent(0, main), TestContent(1, manual))),
            )!!.secondContentIsOptional,
        )
        assertFalse(read(ciaBytes(TEST_GAME_ID, listOf(TestContent(0, main))))!!.secondContentIsOptional)
    }

    @Test
    fun `gives the raw TMD where it is in the file`() {
        val bytes = ciaBytes(TEST_UPDATE_ID, listOf(TestContent(0, main)))
        val cia = read(bytes)!!

        val tmd = bytes.copyOfRange(cia.tmdOffset.toInt(), cia.tmdOffset.toInt() + cia.tmdSize)

        assertEquals(
            0x10004,
            java.nio.ByteBuffer
                .wrap(tmd)
                .int,
        )
        assertEquals(
            TEST_UPDATE_ID,
            java.nio.ByteBuffer
                .wrap(tmd)
                .getLong(0x140 + 0x4C),
        )
    }

    @Test
    fun `reads a TMD signed with an elliptic curve`() {
        val cia = read(ciaBytes(TEST_GAME_ID, listOf(TestContent(0, main)), signatureType = 0x10005))!!

        assertEquals(TEST_GAME_ID, cia.titleId)
        assertEquals(0x2B40L, cia.contents.single().offset)
    }

    @Test
    fun `does not read a file that is not a cia`() {
        assertNull(read(ByteArray(0x4000)))
        assertNull(read(ByteArray(10)))
    }

    @Test
    fun `does not read a truncated cia`() {
        val bytes = ciaBytes(TEST_GAME_ID, listOf(TestContent(0, main)))

        assertNull(read(bytes.copyOf(bytes.size - 1)))
        assertNull(read(bytes.copyOf(0x2200)))
        assertNull(read(bytes.copyOf(0x1000)))
    }

    @Test
    fun `does not read absurd sizes`() {
        val bytes = ciaBytes(TEST_GAME_ID, listOf(TestContent(0, main)))

        assertNull("tmd size", read(withInt(bytes, 0x10, 0xFFFFFFF0L)))
        assertNull("cert size", read(withInt(bytes, 8, 0x7FFFFFFFL)))
        assertNull("ticket size", read(withInt(bytes, 0xC, 0xFFFFFFFFL)))
        assertNull("content size", read(withInt(bytes, 0x18, 0xFFFFFFF0L).also { it[0x1C] = 0x7F }))
        assertNull("content size with the top bit set", read(bytes.copyOf().also { it[0x1F] = 0x80.toByte() }))
        assertNull("header size", read(withInt(bytes, 0, 0x2021)))
    }

    @Test
    fun `does not read a TMD with an absurd content count or content size`() {
        val bytes = ciaBytes(TEST_GAME_ID, listOf(TestContent(0, main)))
        val countAt = 0x2100 + 0x140 + 0x9E
        val manyContents = bytes.copyOf().also { it[countAt] = 0xFF.toByte() }
        val bigContent = bytes.copyOf().also { it[0x2100 + 0x140 + 0x9C4 + 8] = 0x7F }
        val unknownSignature = bytes.copyOf().also { it[0x2100 + 3] = 9 }

        assertNull(read(manyContents))
        assertNull(read(bigContent))
        assertNull(read(unknownSignature))
    }

    @Test
    fun `a cia of unknown size is read as far as its headers`() {
        val bytes = ciaBytes(TEST_GAME_ID, listOf(TestContent(0, main)))

        assertNotNull(ciaOf(Long.MAX_VALUE, readerOf(bytes)))
    }

    @Test
    fun `finds an encrypted content by its missing NCCH mark`() {
        val clear = ciaBytes(TEST_DLC_ID, listOf(TestContent(0, main), TestContent(1, manual)))
        val locked =
            ciaBytes(TEST_DLC_ID, listOf(TestContent(0, main), TestContent(1, ByteArray(0x200) { it.toByte() })))

        assertFalse(isEncryptedCia(read(clear)!!, readerOf(clear)))
        assertTrue(isEncryptedCia(read(locked)!!, readerOf(locked)))
    }

    @Test
    fun `finds an executable marked encrypted that is not`() {
        val decrypted =
            ciaBytes(TEST_UPDATE_ID, listOf(TestContent(0, ncchContent(flags = 0x00, programId = TEST_UPDATE_ID))))
        val encrypted = decrypted.copyOf().also { it[0x2C40 + 0x3CF] = 0x55 }

        assertFalse(isEncryptedCia(read(decrypted)!!, readerOf(decrypted)))
        assertTrue(isEncryptedCia(read(encrypted)!!, readerOf(encrypted)))
    }

    @Test
    fun `judges every content as the core does, whatever the kind`() {
        val encryptedMarked = ncchContent(flags = 0x00, programId = TEST_DLC_ID).also { it[0x3CF] = 0x55 }
        val dlc = ciaBytes(TEST_DLC_ID, listOf(TestContent(0, main), TestContent(1, encryptedMarked, optional = true)))

        assertTrue(isEncryptedCia(read(dlc)!!, readerOf(dlc)))
    }
}
