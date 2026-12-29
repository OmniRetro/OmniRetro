package dev.neolao.omniretro.rom

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** A content of a made-up `.cia`: [present] false puts it in the TMD only. */
class TestContent(
    val id: Long,
    val bytes: ByteArray,
    val optional: Boolean = false,
    val present: Boolean = true,
)

const val TEST_GAME_ID = 0x0004000000123400L
const val TEST_UPDATE_ID = 0x0004000E00123400L
const val TEST_DLC_ID = 0x0004008C00123400L

/** An NCCH of [size] bytes: its header says [flags] at 0x18F, its program id and the same id repeated where the extended header has it. */
fun ncchContent(
    code: String = "CTR-P-TEST",
    flags: Int = 0x04,
    programId: Long = TEST_GAME_ID,
    size: Int = 0x400,
): ByteArray {
    val bytes = ByteArray(size)
    "NCCH".toByteArray().copyInto(bytes, 0x100)
    code.toByteArray().copyInto(bytes, 0x150)
    bytes[0x18F] = flags.toByte()
    val id =
        ByteBuffer
            .allocate(8)
            .order(ByteOrder.LITTLE_ENDIAN)
            .putLong(programId)
            .array()
    id.copyInto(bytes, 0x118)
    if (size >= 0x3D0) {
        id.copyInto(bytes, 0x3C8)
    }
    return bytes
}

private fun align(value: Int): Int = (value + 0x3F) and 0x3F.inv()

private fun ByteArrayOutputStream.padTo(size: Int) {
    while (size() < size) {
        write(0)
    }
}

/**
 * A `.cia` laid out as the format says: a header of 0x2020 bytes, then the certificates (0x70 bytes), the ticket (0x35 bytes), the
 * TMD signed with [signatureType] and the present contents, each section starting on a multiple of 0x40.
 */
fun ciaBytes(
    titleId: Long,
    contents: List<TestContent>,
    signatureType: Int = 0x10004,
): ByteArray {
    val certSize = 0x70
    val ticketSize = 0x35
    val signatureSize = if (signatureType == 0x10004) 0x100 else 0x3C
    val bodyStart = align(signatureSize + 4)
    val tmd = ByteBuffer.allocate(bodyStart + 0x9C4 + contents.size * 0x30).order(ByteOrder.BIG_ENDIAN)
    tmd.putInt(0, signatureType)
    tmd.putLong(bodyStart + 0x4C, titleId)
    tmd.putShort(bodyStart + 0x9E, contents.size.toShort())
    for ((position, content) in contents.withIndex()) {
        val chunk = bodyStart + 0x9C4 + position * 0x30
        tmd.putInt(chunk, content.id.toInt())
        tmd.putShort(chunk + 4, position.toShort())
        tmd.putShort(chunk + 6, (if (content.optional) 0x4000 else 0).toShort())
        tmd.putLong(chunk + 8, content.bytes.size.toLong())
    }
    val present = contents.filter { it.present }
    val header = ByteBuffer.allocate(0x2020).order(ByteOrder.LITTLE_ENDIAN)
    header.putInt(0, 0x2020)
    header.putInt(8, certSize)
    header.putInt(0xC, ticketSize)
    header.putInt(0x10, tmd.capacity())
    header.putLong(0x18, present.sumOf { it.bytes.size.toLong() })
    for ((position, content) in contents.withIndex()) {
        if (content.present) {
            val at = 0x20 + position / 8
            header.put(at, (header.get(at).toInt() or (0x80 shr (position % 8))).toByte())
        }
    }
    val out = ByteArrayOutputStream()
    out.write(header.array())
    out.padTo(align(0x2020))
    out.write(ByteArray(certSize) { 1 })
    out.padTo(align(out.size()))
    out.write(ByteArray(ticketSize) { 2 })
    out.padTo(align(out.size()))
    out.write(tmd.array())
    out.padTo(align(out.size()))
    for (content in present) {
        out.write(content.bytes)
    }
    return out.toByteArray()
}

/** A game `.cia` with an executable of product code [code]. */
fun gameCia(
    code: String = "CTR-P-TEST",
    flags: Int = 0x04,
): ByteArray =
    ciaBytes(TEST_GAME_ID, listOf(TestContent(0, ncchContent(code, flags)), TestContent(1, ncchContent(size = 0x200))))

fun readerOf(bytes: ByteArray): (Long, Int) -> ByteArray =
    { offset, length ->
        if (offset >= bytes.size) {
            ByteArray(0)
        } else {
            bytes.copyOfRange(offset.toInt(), minOf(bytes.size.toLong(), offset + length).toInt())
        }
    }

/** [bytes] with the little-endian 32-bit [value] written at [at]. */
fun withInt(
    bytes: ByteArray,
    at: Int,
    value: Long,
): ByteArray = bytes.copyOf().also { ByteBuffer.wrap(it).order(ByteOrder.LITTLE_ENDIAN).putInt(at, value.toInt()) }
