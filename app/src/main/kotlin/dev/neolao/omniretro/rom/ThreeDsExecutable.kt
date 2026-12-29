package dev.neolao.omniretro.rom

private const val MAGIC_OFFSET = 0x100
private const val CARTRIDGE_MAGIC = "NCSD"
private const val CARTRIDGE_HEADER_SIZE = 0x124
private const val FIRST_PARTITION_OFFSET = 0x120
private const val MEDIA_UNIT = 0x200L
private const val EXECUTABLE_MAGIC = "NCCH"
private const val EXECUTABLE_HEADER_SIZE = 0x190
private const val EXECUTABLE_FLAGS = 0x18F
private const val PROGRAM_ID_OFFSET = 0x118

// In the extended header that follows the header: the first contents an encrypted game encrypts.
private const val JUMP_ID_OFFSET = 0x3C8
private const val ID_SIZE = 8
private const val NO_CRYPTO = 0x04
private const val PRODUCT_CODE_OFFSET = 0x150
private const val PRODUCT_CODE_SIZE = 16
private val PRODUCT_CODE = Regex("[A-Z]{3}-[A-Z]-[0-9A-Z]{4}")

/** What the first executable header of a 3DS game says: its [productCode] (`CTR-P-BP4J`, empty when it holds none that looks like one) and whether it [saysEncrypted]: it may be wrong, see [isEncryptedThreeDsGame]. */
class ThreeDsExecutable(
    val productCode: String,
    val saysEncrypted: Boolean,
    internal val programId: ByteArray,
    internal val headerOffset: Long,
) {
    /** The title id of the game: the program id of its executable. */
    val titleId: Long
        get() = programId.foldRight(0L) { byte, id -> id * 256 + (byte.toLong() and 0xFF) }
}

/**
 * The executable of the 3DS game called [fileName]: a cartridge image (`.3ds`, `.cci`), an executable (`.cxi`) or the first content of a
 * game `.cia`, which is encrypted when it has no `NCCH` mark (see [isEncryptedCia]). [readAt] gives up to
 * `length` bytes of the file from `offset`, fewer at its end. Null for any other file, a truncated or odd one included: the core decides.
 */
fun threeDsExecutableOf(
    fileName: String,
    readAt: (offset: Long, length: Int) -> ByteArray,
): ThreeDsExecutable? {
    val executableStart = executableStartOf(fileName, readAt)
    if (executableStart == null) {
        return null
    }
    return executableAt(executableStart, readAt)
}

/** The executable whose header is at [start], or null when there is no `NCCH` header. */
internal fun executableAt(
    start: Long,
    readAt: (offset: Long, length: Int) -> ByteArray,
): ThreeDsExecutable? {
    val header = readAt(start, EXECUTABLE_HEADER_SIZE)
    if (header.size < EXECUTABLE_HEADER_SIZE || !hasMagic(header, EXECUTABLE_MAGIC)) {
        return null
    }
    val code = String(header, PRODUCT_CODE_OFFSET, PRODUCT_CODE_SIZE, Charsets.ISO_8859_1).trimEnd('\u0000')
    val saysEncrypted = header[EXECUTABLE_FLAGS].toInt() and NO_CRYPTO == 0
    val programId = header.copyOfRange(PROGRAM_ID_OFFSET, PROGRAM_ID_OFFSET + ID_SIZE)
    val productCode = if (PRODUCT_CODE.matches(code)) code else ""
    return ThreeDsExecutable(productCode, saysEncrypted, programId, start)
}

/**
 * True when the executable of the game is encrypted, which the core cannot read; false for a game [threeDsExecutableOf]
 * does not read. For a `.cia` it is true when any of its contents is encrypted, and false when it holds no game. Its header is not trusted alone: some tools decrypt a game and leave it marked as encrypted.
 */
fun isEncryptedThreeDsGame(
    fileName: String,
    readAt: (offset: Long, length: Int) -> ByteArray,
): Boolean {
    if (isCia(fileName)) {
        return isEncryptedGameCia(readAt)
    }
    val executable = threeDsExecutableOf(fileName, readAt)
    if (executable == null) {
        return false
    }
    return isEncryptedExecutable(executable, readAt)
}

private fun isEncryptedGameCia(readAt: (Long, Int) -> ByteArray): Boolean {
    val cia = ciaGameOf(UNKNOWN_SIZE, readAt)
    if (cia == null) {
        return false
    }
    return isEncryptedCia(cia, readAt)
}

internal fun isEncryptedExecutable(
    executable: ThreeDsExecutable,
    readAt: (offset: Long, length: Int) -> ByteArray,
): Boolean {
    if (!executable.saysEncrypted) {
        return false
    }
    // In clear, the extended header repeats the program id of the header, which it cannot do once encrypted.
    val repeatedId = readAt(executable.headerOffset + JUMP_ID_OFFSET, ID_SIZE)
    val hasProgramId = executable.programId.any { it != 0.toByte() }
    return !hasProgramId || !executable.programId.contentEquals(repeatedId)
}

/** Where the executable the image holds starts; null for a file that is neither a cartridge image nor an executable. */
private fun executableStartOf(
    fileName: String,
    readAt: (Long, Int) -> ByteArray,
): Long? {
    val extension = extensionOf(fileName)
    if (extension == "cxi") {
        return 0L
    }
    if (extension == "cia") {
        return ciaGameOf(UNKNOWN_SIZE, readAt)?.mainContent?.offset
    }
    if (extension != "3ds" && extension != "cci") {
        return null
    }
    val header = readAt(0L, CARTRIDGE_HEADER_SIZE)
    if (header.size < CARTRIDGE_HEADER_SIZE || !hasMagic(header, CARTRIDGE_MAGIC)) {
        return null
    }
    var units = 0L
    for (i in 3 downTo 0) {
        units = units * 256 + (header[FIRST_PARTITION_OFFSET + i].toLong() and 0xFF)
    }
    return units * MEDIA_UNIT
}

private fun hasMagic(
    header: ByteArray,
    magic: String,
): Boolean = String(header, MAGIC_OFFSET, magic.length, Charsets.ISO_8859_1) == magic
