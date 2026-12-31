package dev.neolao.omniretro.state

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream
import java.util.zip.InflaterInputStream

class StateFileTest {
    private val start = ByteArray(32) { 1 }
    private val write = ByteArray(32) { 2 }
    private val file =
        StateFile(
            coreId = "mgba",
            takenAt = 1_700_000_000_123L,
            srmAtStart = start,
            srmAtWrite = write,
            png = byteArrayOf(9, 8, 7),
            state = byteArrayOf(5, 6, 7, 8),
        )

    private fun invalid(bytes: ByteArray) = decodeStateFile(bytes) is StateDecode.Invalid

    /** A container built by hand, independently of the encoder, then closed with its footer. */
    private fun withFooter(body: ByteArray): ByteArray = body + MessageDigest.getInstance("SHA-256").digest(body)

    @Test
    fun `encodes the pinned layout`() {
        val minimal = StateFile("c", 1L, null, null, ByteArray(0), byteArrayOf(0x7F))
        val body =
            "OMNISTATE".toByteArray() +
                byteArrayOf(0, 2) + // version
                byteArrayOf(0, 1, 'c'.code.toByte()) + // core id
                byteArrayOf(0, 0, 0, 0, 0, 0, 0, 1) + // takenAt
                byteArrayOf(0, 0) + // no hashes
                byteArrayOf(0, 0, 0, 0) + // png length
                byteArrayOf(0, 0, 0, 1, 0x7F) + // state
                byteArrayOf(0, 0) // no disc
        assertArrayEquals(withFooter(body), encodeStateFile(minimal, compress = false))
    }

    @Test
    fun `encodes the disc in the drive as its index plus one`() {
        val second = StateFile("c", 1L, null, null, ByteArray(0), byteArrayOf(0x7F), disc = 1)
        val body = encodeStateFile(second, compress = false).let { it.copyOf(it.size - 32) }
        assertArrayEquals(byteArrayOf(0, 2), body.copyOfRange(body.size - 2, body.size))
    }

    @Test
    fun `round trips the disc, the first one included, and no disc`() {
        for (disc in listOf(null, 0, 1, 3)) {
            val withDisc = StateFile("c", 1L, null, null, ByteArray(0), byteArrayOf(1), disc)
            val decoded = (decodeStateFile(encodeStateFile(withDisc, compress = false)) as StateDecode.Valid).file
            assertEquals(disc, decoded.disc)
        }
    }

    @Test
    fun `reads a file written before the disc field existed as holding no disc`() {
        val body =
            "OMNISTATE".toByteArray() +
                byteArrayOf(0, 1) + // version 1
                byteArrayOf(0, 1, 'c'.code.toByte()) +
                byteArrayOf(0, 0, 0, 0, 0, 0, 0, 1) +
                byteArrayOf(0, 0) +
                byteArrayOf(0, 0, 0, 0) +
                byteArrayOf(0, 0, 0, 1, 0x7F)

        val decoded = (decodeStateFile(withFooter(body)) as StateDecode.Valid).file

        assertNull(decoded.disc)
        assertArrayEquals(byteArrayOf(0x7F), decoded.state)
    }

    @Test
    fun `round trips every field`() {
        val decoded = (decodeStateFile(encodeStateFile(file, compress = false)) as StateDecode.Valid).file
        assertEquals("mgba", decoded.coreId)
        assertEquals(1_700_000_000_123L, decoded.takenAt)
        assertArrayEquals(start, decoded.srmAtStart)
        assertArrayEquals(write, decoded.srmAtWrite)
        assertArrayEquals(byteArrayOf(9, 8, 7), decoded.png)
        assertArrayEquals(byteArrayOf(5, 6, 7, 8), decoded.state)
    }

    @Test
    fun `round trips absent hashes, an empty picture and a non-ascii core id`() {
        val bare = StateFile("côre", 0L, null, null, ByteArray(0), byteArrayOf(1))
        val decoded = (decodeStateFile(encodeStateFile(bare, compress = false)) as StateDecode.Valid).file
        assertEquals("côre", decoded.coreId)
        assertNull(decoded.srmAtStart)
        assertNull(decoded.srmAtWrite)
        assertEquals(0, decoded.png.size)
    }

    @Test
    fun `rejects an empty file`() {
        assertTrue(invalid(ByteArray(0)))
    }

    @Test
    fun `rejects a file cut at any length`() {
        val bytes = encodeStateFile(file, compress = false)
        for (length in 0 until bytes.size) {
            assertTrue("length $length", invalid(bytes.copyOf(length)))
        }
    }

    @Test
    fun `rejects a flipped byte at any position`() {
        val bytes = encodeStateFile(file, compress = false)
        for (index in bytes.indices) {
            val flipped = bytes.copyOf()
            flipped[index] = (flipped[index].toInt() xor 0x01).toByte()
            assertTrue("index $index", invalid(flipped))
        }
    }

    @Test
    fun `summarizes core, time and picture of a whole container`() {
        val summary = (decodeStateSummary(encodeStateFile(file, compress = false)) as StateSummaryDecode.Valid).summary
        assertEquals("mgba", summary.coreId)
        assertEquals(1_700_000_000_123L, summary.takenAt)
        assertArrayEquals(byteArrayOf(9, 8, 7), summary.png)
    }

    @Test
    fun `rejects for a summary what a decode rejects`() {
        val bytes = encodeStateFile(file, compress = false)
        for (index in bytes.indices) {
            val flipped = bytes.copyOf()
            flipped[index] = (flipped[index].toInt() xor 0x01).toByte()
            assertTrue("index $index", decodeStateSummary(flipped) is StateSummaryDecode.Invalid)
        }
        assertTrue(decodeStateSummary(bytes.copyOf(bytes.size - 1)) is StateSummaryDecode.Invalid)
        assertTrue(decodeStateSummary(ByteArray(0)) is StateSummaryDecode.Invalid)
    }

    @Test
    fun `rejects a wrong magic even with a valid footer`() {
        val body = encodeStateFile(file, compress = false).copyOf(encodeStateFile(file, compress = false).size - 32)
        body[0] = 'X'.code.toByte()
        assertTrue(invalid(withFooter(body)))
    }

    @Test
    fun `rejects an unknown version even with a valid footer`() {
        val body = encodeStateFile(file, compress = false).copyOf(encodeStateFile(file, compress = false).size - 32)
        body[10] = 4
        assertTrue(invalid(withFooter(body)))
    }

    @Test
    fun `rejects a length larger than the file even with a valid footer`() {
        val body = encodeStateFile(file, compress = false).copyOf(encodeStateFile(file, compress = false).size - 32)
        // png length field: 9 magic + 2 version + 2 + 4 core + 8 time + 1 + 32 + 1 + 32 = 91
        body[91] = 0x7F
        assertTrue(invalid(withFooter(body)))
    }

    @Test
    fun `rejects a negative length even with a valid footer`() {
        val body = encodeStateFile(file, compress = false).copyOf(encodeStateFile(file, compress = false).size - 32)
        body[91] = 0xFF.toByte()
        assertTrue(invalid(withFooter(body)))
    }

    @Test
    fun `rejects bytes left after the state even with a valid footer`() {
        val body = encodeStateFile(file, compress = false).copyOf(encodeStateFile(file, compress = false).size - 32)
        assertTrue(invalid(withFooter(body + byteArrayOf(0))))
    }

    @Test
    fun `hashes save RAM with SHA-256`() {
        // SHA-256 of the three bytes "abc"
        val expected = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
        assertEquals(expected, saveRamHash("abc".toByteArray()).joinToString("") { "%02x".format(it) })
    }

    private val stateSize = 8_000_000

    /** Bytes the current thread allocates in [action]; the JVM management API is not in the Android stubs, so by reflection. */
    private fun allocatedBy(action: () -> Unit): Long {
        val factory = Class.forName("java.lang.management.ManagementFactory")
        val threads = factory.getMethod("getThreadMXBean").invoke(null)
        val allocated =
            Class
                .forName(
                    "com.sun.management.ThreadMXBean",
                ).getMethod("getThreadAllocatedBytes", Long::class.java)
        val id = Thread.currentThread().id
        val before = allocated.invoke(threads, id) as Long
        action()
        return (allocated.invoke(threads, id) as Long) - before
    }

    @Test
    fun `round-trips a state of several megabytes`() {
        val big = StateFile("ppsspp", 5L, null, write, byteArrayOf(1, 2), ByteArray(stateSize) { (it * 31).toByte() })
        val decoded = decodeStateFile(encodeStateFile(big, compress = false)) as StateDecode.Valid
        assertArrayEquals(big.state, decoded.file.state)
        assertArrayEquals(big.png, decoded.file.png)
        assertArrayEquals(write, decoded.file.srmAtWrite)
    }

    @Test
    fun `encodes a large state with one copy of it`() {
        val big = StateFile("ppsspp", 5L, null, null, ByteArray(0), ByteArray(stateSize))
        assertTrue(allocatedBy { encodeStateFile(big, compress = false) } < stateSize * 1.2)
    }

    @Test
    fun `decodes a large state with one copy of it`() {
        val bytes =
            encodeStateFile(StateFile("ppsspp", 5L, null, null, ByteArray(0), ByteArray(stateSize)), compress = false)
        assertTrue(allocatedBy { decodeStateFile(bytes) } < stateSize * 1.2)
    }

    private fun deflated(raw: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        DeflaterOutputStream(out, Deflater(Deflater.BEST_SPEED)).use { it.write(raw) }
        return out.toByteArray()
    }

    private fun int(value: Int) =
        byteArrayOf((value ushr 24).toByte(), (value ushr 16).toByte(), (value ushr 8).toByte(), value.toByte())

    /** A compressed container built by hand: [rawSize] is what the state field claims, [stored] the deflate stream. */
    private fun compressedBody(
        rawSize: Int,
        stored: ByteArray,
    ): ByteArray =
        "OMNISTATE".toByteArray() +
            byteArrayOf(0, 3) + // version
            byteArrayOf(0, 1, 'c'.code.toByte()) +
            byteArrayOf(0, 0, 0, 0, 0, 0, 0, 1) +
            byteArrayOf(0, 0) +
            byteArrayOf(0, 0, 0, 0) + // png length
            int(rawSize) + int(stored.size) + stored +
            byteArrayOf(0, 0) // no disc

    private val compressible = ByteArray(5_000) { (it / 100).toByte() }
    private val compressedFile = StateFile("dolphin", 7L, start, write, byteArrayOf(1), compressible, disc = 1)

    @Test
    fun `encodes a compressed state as version 3 with its size and its deflate stream`() {
        val bytes = encodeStateFile(StateFile("c", 1L, null, null, ByteArray(0), compressible), compress = true)
        val body = bytes.copyOf(bytes.size - 32)
        val stateField = 9 + 2 + 3 + 8 + 2 + 4
        assertArrayEquals(byteArrayOf(0, 3), body.copyOfRange(9, 11))
        assertArrayEquals(int(compressible.size), body.copyOfRange(stateField, stateField + 4))
        val storedSize =
            body.copyOfRange(stateField + 4, stateField + 8).let {
                (it[2].toInt() and 0xFF) * 256 +
                    (it[3].toInt() and 0xFF)
            }
        val stored = body.copyOfRange(stateField + 8, stateField + 8 + storedSize)
        assertArrayEquals(compressible, InflaterInputStream(ByteArrayInputStream(stored)).readBytes())
        assertEquals(stateField + 8 + storedSize + 2, body.size)
    }

    @Test
    fun `round trips every field of a compressed state`() {
        val decoded = (decodeStateFile(encodeStateFile(compressedFile, compress = true)) as StateDecode.Valid).file
        assertEquals("dolphin", decoded.coreId)
        assertEquals(7L, decoded.takenAt)
        assertArrayEquals(start, decoded.srmAtStart)
        assertArrayEquals(write, decoded.srmAtWrite)
        assertArrayEquals(byteArrayOf(1), decoded.png)
        assertArrayEquals(compressible, decoded.state)
        assertEquals(1, decoded.disc)
    }

    @Test
    fun `round trips an empty state and one that does not compress`() {
        val random = java.util.Random(1)
        val noise = ByteArray(3_000).also { random.nextBytes(it) }
        for (state in listOf(ByteArray(0), noise)) {
            val file = StateFile("c", 1L, null, null, ByteArray(0), state)
            val decoded = (decodeStateFile(encodeStateFile(file, compress = true)) as StateDecode.Valid).file
            assertArrayEquals(state, decoded.state)
        }
    }

    @Test
    fun `a compressed state is smaller than the plain one`() {
        assertTrue(
            encodeStateFile(compressedFile, compress = true).size <
                encodeStateFile(compressedFile, compress = false).size / 4,
        )
    }

    @Test
    fun `summarizes a compressed state without reading its stream`() {
        val body = compressedBody(1_000, byteArrayOf(1, 2, 3))
        val summary = decodeStateSummary(withFooter(body))
        assertTrue(summary is StateSummaryDecode.Valid)
        assertEquals("c", (summary as StateSummaryDecode.Valid).summary.coreId)
        assertTrue(invalid(withFooter(body)))
    }

    @Test
    fun `rejects a compressed file cut at any length`() {
        val bytes = encodeStateFile(compressedFile, compress = true)
        for (length in 0 until bytes.size) {
            assertTrue("length $length", invalid(bytes.copyOf(length)))
        }
    }

    @Test
    fun `rejects a compressed file with a flipped byte at any position`() {
        val bytes = encodeStateFile(compressedFile, compress = true)
        for (index in bytes.indices) {
            val flipped = bytes.copyOf()
            flipped[index] = (flipped[index].toInt() xor 0x01).toByte()
            assertTrue("index $index", invalid(flipped))
        }
    }

    @Test
    fun `rejects a stream that is not deflate even with a valid footer`() {
        assertTrue(invalid(withFooter(compressedBody(100, ByteArray(40) { 0x55 }))))
    }

    @Test
    fun `rejects a stream cut short even with a valid footer`() {
        val stored = deflated(compressible)
        assertTrue(invalid(withFooter(compressedBody(compressible.size, stored.copyOf(stored.size / 2)))))
    }

    @Test
    fun `rejects a stream longer than its declared size even with a valid footer`() {
        assertTrue(invalid(withFooter(compressedBody(compressible.size - 1, deflated(compressible)))))
    }

    @Test
    fun `rejects a stream shorter than its declared size even with a valid footer`() {
        assertTrue(invalid(withFooter(compressedBody(compressible.size + 1, deflated(compressible)))))
    }

    @Test
    fun `rejects a declared size no deflate stream of that length can give`() {
        val stored = deflated(ByteArray(10))
        assertTrue(invalid(withFooter(compressedBody(100_000_000, stored))))
    }

    @Test
    fun `rejects a declared size above the largest state and a negative one`() {
        val stored = deflated(ByteArray(10))
        assertTrue(invalid(withFooter(compressedBody(Int.MAX_VALUE, stored))))
        assertTrue(invalid(withFooter(compressedBody(-1, stored))))
    }

    @Test
    fun `allocates only what a small file really inflates to when it claims a huge size`() {
        val claimed = 100_000_000
        val stored = deflated(ByteArray(10)) + ByteArray(100_000)
        val bytes = withFooter(compressedBody(claimed, stored))

        val allocated = allocatedBy { assertTrue(invalid(bytes)) }

        assertTrue(allocated < claimed / 10)
    }

    @Test
    fun `encodes a large compressible state without a second full-size array`() {
        val big = StateFile("dolphin", 5L, null, null, ByteArray(0), ByteArray(stateSize))
        assertTrue(allocatedBy { encodeStateFile(big, compress = true) } < stateSize * 0.2)
    }

    @Test
    fun `decodes a large compressed state with one full-size array`() {
        val bytes =
            encodeStateFile(StateFile("dolphin", 5L, null, null, ByteArray(0), ByteArray(stateSize)), compress = true)
        assertTrue(allocatedBy { decodeStateFile(bytes) } < stateSize * 1.2)
    }

    @Test
    fun `a state that does not fit in memory is invalid, not a crash`() {
        val size = 512 * 1024 * 1024
        val out = ByteArrayOutputStream()
        DeflaterOutputStream(out, Deflater(Deflater.BEST_SPEED)).use { stream ->
            val piece = ByteArray(1024 * 1024)
            repeat(512) { stream.write(piece) }
        }

        assertTrue(invalid(withFooter(compressedBody(size, out.toByteArray()))))
    }
}
