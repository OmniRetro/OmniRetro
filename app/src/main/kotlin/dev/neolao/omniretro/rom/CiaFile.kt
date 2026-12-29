package dev.neolao.omniretro.rom

private const val HEADER_SIZE = 0x2020
private const val SECTION_ALIGNMENT = 0x40L
private const val MAX_SECTION_SIZE = 1L shl 20
private const val CONTENT_PRESENT_OFFSET = 0x20

private const val TMD_BODY_SIZE = 0x9C4
private const val TMD_TITLE_ID_OFFSET = 0x4C
private const val TMD_CONTENT_COUNT_OFFSET = 0x9E
private const val CHUNK_SIZE = 0x30
private const val OPTIONAL_CONTENT = 0x4000

private const val NCCH_MAGIC = "NCCH"
private const val NCCH_MAGIC_OFFSET = 0x100

/** The file size to give [ciaOf] when it is not known: the contents are then trusted to be where the headers put them. */
internal const val UNKNOWN_SIZE = Long.MAX_VALUE

/** What a `.cia` installs, from the high word of its title id. */
enum class CiaKind(
    val titleHigh: Long,
) {
    GAME(0x00040000L),
    UPDATE(0x0004000EL),
    DLC(0x0004008CL),
    OTHER(0L),
}

/** A content the `.cia` holds: its [id], its position [index] in the TMD, and where it lies in the file ([offset], [size]). */
class CiaContent(
    val id: Long,
    val index: Int,
    val offset: Long,
    val size: Long,
)

/**
 * A `.cia` read from its headers. [contents] are the ones the file holds, in the order of the TMD, which is a section at
 * [tmdOffset] of [tmdSize] bytes. [secondContentIsOptional] is the flag of the second content of the TMD, held or not.
 */
class Cia(
    val kind: CiaKind,
    val titleId: Long,
    val contents: List<CiaContent>,
    val tmdOffset: Long,
    val tmdSize: Int,
    val secondContentIsOptional: Boolean,
) {
    /** The first content of the TMD, where a game has its executable; null when the file does not hold it. */
    val mainContent: CiaContent? get() = contents.firstOrNull { it.index == 0 }

    /** A game that can be played: it holds its first content. */
    val isGame: Boolean get() = kind == CiaKind.GAME && mainContent != null
}

fun isCia(fileName: String): Boolean = extensionOf(fileName) == "cia"

/** The `.cia` read as [ciaOf] does when it is a playable game, null for any other. */
fun ciaGameOf(
    fileSize: Long,
    readAt: (offset: Long, length: Int) -> ByteArray,
): Cia? = ciaOf(fileSize, readAt)?.takeIf { it.isGame }

/**
 * The `.cia` whose first bytes [readAt] gives (up to `length` bytes from `offset`, fewer at the end of the file) and which is
 * [fileSize] bytes long; null when it is damaged: truncated, sections or sizes that do not fit the file, a TMD that cannot be read.
 * Nothing is trusted that would make a read or an addition overflow. The hashes of the TMD are not checked.
 */
fun ciaOf(
    fileSize: Long,
    readAt: (offset: Long, length: Int) -> ByteArray,
): Cia? {
    val header = readAt(0L, HEADER_SIZE)
    if (header.size < HEADER_SIZE || littleEndian(header, 0, 4) != HEADER_SIZE.toLong()) {
        return null
    }
    val certSize = littleEndian(header, 8, 4)
    val ticketSize = littleEndian(header, 0xC, 4)
    val tmdSize = littleEndian(header, 0x10, 4)
    val contentSize = littleEndian(header, 0x18, 8)
    if (certSize > MAX_SECTION_SIZE || ticketSize > MAX_SECTION_SIZE || tmdSize > MAX_SECTION_SIZE || contentSize < 0) {
        return null
    }
    val certOffset = aligned(HEADER_SIZE.toLong())
    val ticketOffset = aligned(certOffset + certSize)
    val tmdOffset = aligned(ticketOffset + ticketSize)
    val contentOffset = aligned(tmdOffset + tmdSize)
    if (contentOffset > fileSize || contentSize > fileSize - contentOffset) {
        return null
    }
    val tmd = readAt(tmdOffset, tmdSize.toInt())
    if (tmd.size.toLong() != tmdSize) {
        return null
    }
    return ciaOfParts(header, tmd, tmdOffset, contentOffset, contentSize)
}

private fun ciaOfParts(
    header: ByteArray,
    tmd: ByteArray,
    tmdOffset: Long,
    contentOffset: Long,
    contentSize: Long,
): Cia? {
    val signatureSize = signatureSizeOf(tmd)
    if (signatureSize == null) {
        return null
    }
    val bodyStart = aligned(signatureSize + 4L).toInt()
    val chunksStart = bodyStart + TMD_BODY_SIZE
    if (tmd.size < chunksStart) {
        return null
    }
    val count = bigEndian(tmd, bodyStart + TMD_CONTENT_COUNT_OFFSET, 2).toInt()
    if (tmd.size < chunksStart + count * CHUNK_SIZE) {
        return null
    }
    val titleId = bigEndian(tmd, bodyStart + TMD_TITLE_ID_OFFSET, 8)
    val contents = ArrayList<CiaContent>()
    var offset = contentOffset
    var left = contentSize
    for (index in 0 until count) {
        if (!isPresent(header, index)) {
            continue
        }
        val chunk = chunksStart + index * CHUNK_SIZE
        val size = bigEndian(tmd, chunk + 8, 8)
        if (size < 0 || size > left) {
            return null
        }
        contents += CiaContent(bigEndian(tmd, chunk, 4), index, offset, size)
        offset += size
        left -= size
    }
    val secondIsOptional =
        count > 1 && bigEndian(tmd, chunksStart + CHUNK_SIZE + 6, 2).toInt() and OPTIONAL_CONTENT != 0
    return Cia(kindOf(titleId), titleId, contents, tmdOffset, tmd.size, secondIsOptional)
}

private fun kindOf(titleId: Long): CiaKind =
    when (titleId ushr 32) {
        0x00040000L, 0x00040002L -> CiaKind.GAME
        CiaKind.UPDATE.titleHigh -> CiaKind.UPDATE
        CiaKind.DLC.titleHigh -> CiaKind.DLC
        else -> CiaKind.OTHER
    }

/** The size of the signature that opens a TMD, from its type; null for a type that is none. */
private fun signatureSizeOf(tmd: ByteArray): Int? {
    if (tmd.size < 4) {
        return null
    }
    return when (bigEndian(tmd, 0, 4)) {
        0x10000L, 0x10003L -> 0x200
        0x10001L, 0x10004L -> 0x100
        0x10002L, 0x10005L -> 0x3C
        else -> null
    }
}

/** The bits of the header say which contents of the TMD the file holds, the first content being the most significant bit of the first byte. */
private fun isPresent(
    header: ByteArray,
    index: Int,
): Boolean = header[CONTENT_PRESENT_OFFSET + index / 8].toInt() and (0x80 shr (index % 8)) != 0

private fun aligned(value: Long): Long = (value + SECTION_ALIGNMENT - 1) / SECTION_ALIGNMENT * SECTION_ALIGNMENT

private fun littleEndian(
    bytes: ByteArray,
    at: Int,
    size: Int,
): Long {
    var value = 0L
    for (i in size - 1 downTo 0) {
        value = value * 256 + (bytes[at + i].toLong() and 0xFF)
    }
    return value
}

/**
 * True when a content of [cia] is encrypted, which the core cannot read. The core judges every content alike: one with no `NCCH`
 * mark is encrypted with the title key, and one with it is judged as [isEncryptedThreeDsGame] does.
 */
fun isEncryptedCia(
    cia: Cia,
    readAt: (offset: Long, length: Int) -> ByteArray,
): Boolean = cia.contents.any { isEncryptedContent(it, readAt) }

private fun isEncryptedContent(
    content: CiaContent,
    readAt: (Long, Int) -> ByteArray,
): Boolean {
    if (!hasNcchMark(content, readAt)) {
        return true
    }
    val executable = executableAt(content.offset, readAt)
    return executable != null && isEncryptedExecutable(executable, readAt)
}

private fun hasNcchMark(
    content: CiaContent,
    readAt: (Long, Int) -> ByteArray,
): Boolean {
    val mark = readAt(content.offset + NCCH_MAGIC_OFFSET, NCCH_MAGIC.length)
    return String(mark, Charsets.ISO_8859_1) == NCCH_MAGIC
}
