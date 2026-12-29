package dev.neolao.omniretro.rom

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.FileInputStream

class ThreeDsExecutableTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val ncchSize = 0x200

    /** An NCCH header with its flags byte at 0x18F set to [flags]. */
    private fun ncch(flags: Int): ByteArray {
        val bytes = ByteArray(ncchSize)
        "NCCH".toByteArray().copyInto(bytes, 0x100)
        bytes[0x18F] = flags.toByte()
        return bytes
    }

    /** A cartridge image: an NCSD header whose first partition starts [units] media units (0x200 bytes) in, then the [ncch] there. */
    private fun cartridge(
        units: Long,
        ncch: ByteArray,
    ): ByteArray {
        val bytes = ByteArray(0x200 + ncch.size)
        "NCSD".toByteArray().copyInto(bytes, 0x100)
        for (i in 0 until 4) {
            bytes[0x120 + i] = (units shr (8 * i)).toByte()
        }
        ncch.copyInto(bytes, 0x200)
        return bytes
    }

    /** An NCCH header whose 16 bytes of product code at 0x150 are [code] padded with zeros. */
    private fun ncchWithCode(
        code: String,
        flags: Int = 0x04,
    ): ByteArray = ncch(flags).also { code.toByteArray().copyInto(it, 0x150) }

    private fun productCode(
        name: String,
        bytes: ByteArray,
    ) = threeDsExecutableOf(name, readerOf(bytes))?.productCode

    private fun isEncrypted(
        name: String,
        bytes: ByteArray,
    ) = isEncryptedThreeDsGame(name, readerOf(bytes))

    @Test
    fun `a cartridge image whose executable is not marked decrypted is encrypted`() {
        for (name in listOf("Game.3ds", "Game.cci", "GAME.3DS")) {
            assertEquals(name, true, isEncrypted(name, cartridge(1, ncch(0x00))))
        }
    }

    @Test
    fun `a cartridge image whose executable is marked decrypted is not`() {
        for (name in listOf("Game.3ds", "Game.cci")) {
            assertEquals(name, false, isEncrypted(name, cartridge(1, ncch(0x04))))
        }
    }

    @Test
    fun `only the no-crypto bit tells, whatever the other flags say`() {
        assertEquals(true, isEncrypted("Game.3ds", cartridge(1, ncch(0x01))))
        assertEquals(false, isEncrypted("Game.3ds", cartridge(1, ncch(0x05))))
        assertEquals(false, isEncrypted("Game.3ds", cartridge(1, ncch(0xFF))))
    }

    private fun markedEncrypted(repeated: ByteArray): ByteArray {
        val bytes = ncch(0x00).copyOf(0x400)
        PROGRAM_ID.copyInto(bytes, 0x118)
        repeated.copyInto(bytes, 0x3C8)
        return bytes
    }

    @Test
    fun `a game marked encrypted whose contents are in clear is not`() {
        val decrypted = markedEncrypted(repeated = PROGRAM_ID)
        assertEquals(false, isEncrypted("Game.3ds", cartridge(1, decrypted)))
        assertEquals(false, isEncrypted("Game.cxi", decrypted))
    }

    @Test
    fun `a game marked encrypted whose contents are unreadable, empty or cut is encrypted`() {
        val scrambled = markedEncrypted(repeated = ByteArray(8) { 0x5A })
        assertEquals(true, isEncrypted("Game.3ds", cartridge(1, scrambled)))
        assertEquals(true, isEncrypted("Game.cxi", ncch(0x00).copyOf(0x400)))
        assertEquals(true, isEncrypted("Game.cxi", markedEncrypted(repeated = PROGRAM_ID).copyOf(0x3CF)))
    }

    @Test
    fun `the executable is read where the first partition says it is`() {
        val file = ByteArray(0x200 + 2 * 0x200 + ncchSize)
        cartridge(3, ByteArray(0)).copyInto(file, 0, 0, 0x200)
        ncch(0x04).copyInto(file, 3 * 0x200)
        assertEquals(false, isEncrypted("Game.3ds", file))
        ncch(0x00).copyInto(file, 3 * 0x200)
        assertEquals(true, isEncrypted("Game.3ds", file))
    }

    @Test
    fun `an executable image starts with its header`() {
        assertEquals(true, isEncrypted("Game.cxi", ncch(0x00)))
        assertEquals(false, isEncrypted("Game.cxi", ncch(0x04)))
    }

    @Test
    fun `a truncated file is not called encrypted`() {
        val full = cartridge(1, ncch(0x00))
        for (size in listOf(0, 0x100, 0x104, 0x123, 0x124, 0x200, 0x2FF, 0x38F)) {
            assertEquals("$size", false, isEncrypted("Game.3ds", full.copyOf(size)))
        }
        assertEquals(false, isEncrypted("Game.cxi", ncch(0x00).copyOf(0x18F)))
    }

    @Test
    fun `a first partition beyond the end of the file is not called encrypted`() {
        assertEquals(false, isEncrypted("Game.3ds", cartridge(5, ncch(0x00))))
        assertEquals(false, isEncrypted("Game.3ds", cartridge(0xFFFFFFFFL, ncch(0x00))))
    }

    @Test
    fun `a file without the cartridge or executable magic is not called encrypted`() {
        val noCartridgeMagic = cartridge(1, ncch(0x00)).also { it[0x100] = 'X'.code.toByte() }
        assertEquals(false, isEncrypted("Game.3ds", noCartridgeMagic))
        val noExecutableMagic = cartridge(1, ncch(0x00)).also { it[0x300] = 'X'.code.toByte() }
        assertEquals(false, isEncrypted("Game.3ds", noExecutableMagic))
        assertEquals(false, isEncrypted("Game.cxi", ByteArray(0x200)))
    }

    @Test
    fun `a homebrew or compressed image is never called encrypted, whatever it holds`() {
        for (name in listOf("Game.3dsx", "Game.zcci", "Game.zcxi", "Game.cia", "Game.zip")) {
            assertEquals(name, false, isEncrypted(name, cartridge(1, ncch(0x00))))
            assertEquals(name, false, isEncrypted(name, ncch(0x00)))
        }
    }

    @Test
    fun `only the headers are read`() {
        val requests = mutableListOf<Pair<Long, Int>>()
        val source = readerOf(cartridge(1, ncch(0x00)))
        isEncryptedThreeDsGame("Game.3ds") { offset, length ->
            requests.add(offset to length)
            source(offset, length)
        }
        assertEquals(listOf(0L to 0x124, 0x200L to 0x190, 0x5C8L to 8), requests)
    }

    @Test
    fun `a file on disk is judged through the file reader`() {
        val file = tmp.newFile("Game.3ds")
        file.writeBytes(cartridge(1, ncch(0x00).copyOf(0x400)))
        val encrypted =
            isEncryptedThreeDsGame(file.name) { offset, length ->
                readAt({ FileInputStream(file) }, offset, length) ?: ByteArray(0)
            }
        assertEquals(true, encrypted)
    }

    @Test
    fun `reads the product code of a cartridge image and of an executable`() {
        assertEquals("CTR-P-BP4J", productCode("Game.3ds", cartridge(1, ncchWithCode("CTR-P-BP4J"))))
        assertEquals("CTR-N-JAQP", productCode("Game.cxi", ncchWithCode("CTR-N-JAQP")))
        assertEquals("KTR-P-CFME", productCode("Game.cci", cartridge(1, ncchWithCode("KTR-P-CFME"))))
    }

    @Test
    fun `reads the product code of an encrypted game`() {
        val executable =
            threeDsExecutableOf("Game.3ds", readerOf(cartridge(1, ncchWithCode("CTR-P-AMKE", flags = 0x00))))

        assertEquals("CTR-P-AMKE", executable?.productCode)
        assertEquals(true, executable?.saysEncrypted)
    }

    @Test
    fun `gives an empty product code for an empty, odd or lower case one`() {
        for (code in listOf(
            "",
            "CTR-P-",
            "CTR-P-BP4",
            "CTR-P-BP4J1",
            "ctr-p-bp4j",
            "CTR P BP4J",
            "garbage",
            "CTR-P-B\u0000P4J",
        )) {
            assertEquals(code, "", productCode("Game.cxi", ncchWithCode(code)))
        }
    }

    @Test
    fun `has no executable for a file whose headers are missing or that is not read`() {
        assertEquals(null, productCode("Game.3ds", cartridge(1, ncchWithCode("CTR-P-BP4J")).copyOf(0x2FF)))
        assertEquals(null, productCode("Game.cxi", ByteArray(0x200)))
        for (name in listOf("Game.3dsx", "Game.zcci", "Game.zcxi", "Game.cia")) {
            assertEquals(name, null, productCode(name, cartridge(1, ncchWithCode("CTR-P-BP4J"))))
        }
    }

    private companion object {
        val PROGRAM_ID = byteArrayOf(0x00, 0x10, 0x0B, 0x00, 0x00, 0x00, 0x04, 0x00)
    }

    @Test
    fun `reads the executable of a game cia from its first content`() {
        val executable = threeDsExecutableOf("Game.cia", readerOf(gameCia("CTR-P-AMKE")))

        assertEquals("CTR-P-AMKE", executable?.productCode)
        assertEquals(false, executable?.saysEncrypted)
        assertEquals(TEST_GAME_ID, executable?.titleId)
    }

    @Test
    fun `gives no executable for an update, a DLC or a damaged cia`() {
        val update = ciaBytes(TEST_UPDATE_ID, listOf(TestContent(0, ncchContent())))
        val dlc = ciaBytes(TEST_DLC_ID, listOf(TestContent(0, ncchContent())))
        val truncated = gameCia().copyOf(0x2C80 + 0x120)

        assertEquals(null, threeDsExecutableOf("Update.cia", readerOf(update)))
        assertEquals(null, threeDsExecutableOf("Dlc.cia", readerOf(dlc)))
        assertEquals(null, threeDsExecutableOf("Game.cia", readerOf(truncated)))
    }

    @Test
    fun `a game cia whose first content has no NCCH mark is encrypted`() {
        val locked = ciaBytes(TEST_GAME_ID, listOf(TestContent(0, ByteArray(0x400) { it.toByte() })))

        assertEquals(true, isEncrypted("Game.cia", locked))
    }

    @Test
    fun `a game cia is judged on its executable like a cartridge image`() {
        assertEquals(false, isEncrypted("Game.cia", gameCia(flags = 0x04)))
        assertEquals(true, isEncrypted("Game.cia", gameCia(flags = 0x00).also { it[0x2C80 + 0x3CF] = 0x55 }))
        assertEquals(false, isEncrypted("Game.cia", gameCia(flags = 0x00)))
    }

    @Test
    fun `a game cia without its first content is not said encrypted`() {
        val noMain =
            ciaBytes(
                TEST_GAME_ID,
                listOf(TestContent(0, ByteArray(0x400), present = false), TestContent(1, ncchContent())),
            )

        assertEquals(false, isEncrypted("Game.cia", noMain))
    }

    @Test
    fun `a damaged cia is not said encrypted`() {
        assertEquals(false, isEncrypted("Game.cia", ByteArray(100)))
    }
}
