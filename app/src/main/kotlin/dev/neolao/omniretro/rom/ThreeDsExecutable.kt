package dev.neolao.omniretro.rom

private const val MAGIC_OFFSET = 0x100
private const val CARTRIDGE_MAGIC = "NCSD"
private const val CARTRIDGE_HEADER_SIZE = 0x124
private const val FIRST_PARTITION_OFFSET = 0x120
private const val MEDIA_UNIT = 0x200L
private const val EXECUTABLE_MAGIC = "NCCH"
private const val EXECUTABLE_HEADER_SIZE = 0x190
private const val EXECUTABLE_FLAGS = 0x18F
private const val NO_CRYPTO = 0x04
private const val PRODUCT_CODE_OFFSET = 0x150
private const val PRODUCT_CODE_SIZE = 16
private val PRODUCT_CODE = Regex("[A-Z]{3}-[A-Z]-[0-9A-Z]{4}")

/** What the first executable header of a 3DS game says: its [productCode] (`CTR-P-BP4J`, empty when it holds none that looks like one) and whether the console's keys still encrypt it. */
class ThreeDsExecutable(
    val productCode: String,
    val isEncrypted: Boolean,
)

/**
 * The executable of the 3DS game called [fileName]: a cartridge image (`.3ds`, `.cci`) or an executable (`.cxi`). [readAt] gives up to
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
    val header = readAt(executableStart, EXECUTABLE_HEADER_SIZE)
    if (header.size < EXECUTABLE_HEADER_SIZE || !hasMagic(header, EXECUTABLE_MAGIC)) {
        return null
    }
    val code = String(header, PRODUCT_CODE_OFFSET, PRODUCT_CODE_SIZE, Charsets.ISO_8859_1).trimEnd('\u0000')
    val isEncrypted = header[EXECUTABLE_FLAGS].toInt() and NO_CRYPTO == 0
    if (PRODUCT_CODE.matches(code)) {
        return ThreeDsExecutable(code, isEncrypted)
    }
    return ThreeDsExecutable("", isEncrypted)
}

/** True when the executable of the game is encrypted, which the core cannot read; false for a game [threeDsExecutableOf] does not read. */
fun isEncryptedThreeDsGame(
    fileName: String,
    readAt: (offset: Long, length: Int) -> ByteArray,
): Boolean = threeDsExecutableOf(fileName, readAt)?.isEncrypted == true

/** Where the executable the image holds starts; null for a file that is neither a cartridge image nor an executable. */
private fun executableStartOf(
    fileName: String,
    readAt: (Long, Int) -> ByteArray,
): Long? {
    val extension = extensionOf(fileName)
    if (extension == "cxi") {
        return 0L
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
