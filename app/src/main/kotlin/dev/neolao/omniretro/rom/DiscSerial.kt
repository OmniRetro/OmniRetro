package dev.neolao.omniretro.rom

import java.nio.ByteBuffer

private const val MAX_TEXT_FILE = 8 * 1024
private const val DREAMCAST_SIGNATURE = "SEGA SEGAKATANA"
private const val DREAMCAST_PRODUCT_OFFSET = 0x40
private const val DREAMCAST_PRODUCT_SIZE = 10

private const val SEGA_CD_PRODUCT_OFFSET = 0x180
private const val SEGA_CD_PRODUCT_SIZE = 16
private const val SEGA_CD_SIGNATURE_OFFSET = 0x100
private const val SEGA_CD_SIGNATURE = "SEGA"
private val BOOT_LINE = Regex("""^\s*BOOT\s*=\s*cdrom\d*:(.*)$""", RegexOption.IGNORE_CASE)
private val BOOT2_LINE = Regex("""^\s*BOOT2\s*=\s*cdrom\d*:(.*)$""", RegexOption.IGNORE_CASE)
private val SERIAL_FILE = Regex("""([A-Za-z]{4})_(\d{3})\.(\d{2})""")
private val UMD_SERIAL = Regex("""^([A-Za-z]{4})-?(\d{5})""")
private val SEGA_CD_PRODUCT = Regex("""^[A-Z]{2}\s+(\S.*)$""")

private val SERIAL_READERS: Map<String, (DiscImage) -> String> =
    mapOf(
        PSX_SYSTEM to ::playStationSerial,
        PS2_SYSTEM to ::playStation2Serial,
        SEGA_CD_SYSTEM to ::segaCdProduct,
        PSP_SYSTEM to ::pspSerial,
        GAMECUBE_SYSTEM to ::gameCubeCode,
        DREAMCAST_SYSTEM to ::dreamcastProduct,
    )

/**
 * The systems whose games are titled by serial: each has `gamedb/serial-<system>.tsv`. The Nintendo 3DS one is the product code of
 * its executable, read by [threeDsExecutableOf], not from a disc image.
 */
val SERIAL_SYSTEMS: Set<String> = SERIAL_READERS.keys + THREE_DS_SYSTEM

/**
 * The serial of the disc in [image] of a system of [SERIAL_SYSTEMS] but the Nintendo 3DS, as the disc carries it (a list may spell it otherwise); empty when the
 * disc holds none the app can find. Fails with an end of file when the image ends before the bytes it needs.
 */
fun discSerial(
    system: String,
    image: DiscImage,
): String = SERIAL_READERS.getValue(system)(image)

/** `SLUS-01234` from the BOOT line of SYSTEM.CNF, else from the first root file named like `SLUS_012.34`. */
private fun playStationSerial(image: DiscImage): String = serialOfBootFile(image, listOf(BOOT_LINE))

/** As [playStationSerial], from the BOOT2 line of a PlayStation 2 disc; a dual-format disc has a BOOT line too, which comes second. */
private fun playStation2Serial(image: DiscImage): String = serialOfBootFile(image, listOf(BOOT2_LINE, BOOT_LINE))

private fun serialOfBootFile(
    image: DiscImage,
    bootLines: List<Regex>,
): String {
    val entries = isoRootEntries(image) ?: return ""
    val config = entries.firstOrNull { it.name.equals("SYSTEM.CNF", ignoreCase = true) && !it.isFolder }
    if (config != null) {
        val text = readIsoFile(image, config, MAX_TEXT_FILE)?.toString(Charsets.ISO_8859_1).orEmpty()
        val booted = bootLines.firstNotNullOfOrNull { bootSerial(text, it) }
        if (booted != null) {
            return booted
        }
    }
    for (entry in entries) {
        val fromName = serialOfFileName(entry.name)
        if (!entry.isFolder && fromName != null) {
            return fromName
        }
    }
    return ""
}

private fun bootSerial(
    configText: String,
    bootLine: Regex,
): String? {
    for (line in configText.lines()) {
        val path = bootLine.find(line.trim())?.groupValues?.get(1)
        if (path != null) {
            return serialOfFileName(path)
        }
    }
    return null
}

/** The one spelling of a Sony serial in the app, `SLES-54355`. */
internal fun serialOf(
    letters: String,
    digits: String,
): String = letters.uppercase() + "-" + digits

private fun serialOfFileName(text: String): String? {
    val match = SERIAL_FILE.find(text) ?: return null
    val (letters, first, second) = match.destructured
    return serialOf(letters, first + second)
}

/** `ULUS-10041` from the start of UMD_DATA.BIN, which reads `ULUS-10041|...`, the hyphen being optional. */
private fun pspSerial(image: DiscImage): String {
    val entries = isoRootEntries(image) ?: return ""
    val data = entries.firstOrNull { it.name.equals("UMD_DATA.BIN", ignoreCase = true) && !it.isFolder } ?: return ""
    val text = readIsoFile(image, data, MAX_TEXT_FILE)?.toString(Charsets.ISO_8859_1).orEmpty()
    val match = UMD_SERIAL.find(text.trim()) ?: return ""
    return serialOf(match.groupValues[1], match.groupValues[2])
}

/** GameCube disc header: 6-character id at offset 0, then the magic. */
private const val GAMECUBE_MAGIC_OFFSET = 0x1C
private const val GAMECUBE_MAGIC = 0xC2339F3D.toInt()
private const val GAMECUBE_CODE_SIZE = 4

/**
 * The 4-character game code of a GameCube disc, `GALE` for `GALE01`: the first four characters of its id, whose last one tells the
 * region. The two others, the maker, do not tell games apart. Empty without the disc magic or with a code of other characters.
 */
private fun gameCubeCode(image: DiscImage): String {
    val header = image.userData(0) ?: return ""
    if (ByteBuffer.wrap(header, GAMECUBE_MAGIC_OFFSET, Int.SIZE_BYTES).int != GAMECUBE_MAGIC) {
        return ""
    }
    val code = String(header, 0, GAMECUBE_CODE_SIZE, Charsets.ISO_8859_1)
    if (!code.all { it in '0'..'9' || it in 'A'..'Z' }) {
        return ""
    }
    return code
}

/** Which of the [trackCount] tracks a sheet of [system] lists, from 0, starts with the header of the disc. */
internal fun headerTrackOf(
    system: String,
    trackCount: Int,
): Int {
    if (system == DREAMCAST_SYSTEM) {
        return gdRomHeaderTrackOf(trackCount)
    }
    return 0
}

/**
 * The product number of a Dreamcast disc, letters and digits only: discs write the same number with or without its last hyphen
 * (`MK-5105950` for the `MK-51059-50` of the lists). Empty without the SEGA signature.
 */
private fun dreamcastProduct(image: DiscImage): String {
    val header = image.userData(0) ?: return ""
    if (String(header, 0, DREAMCAST_SIGNATURE.length, Charsets.ISO_8859_1) != DREAMCAST_SIGNATURE) {
        return ""
    }
    val product = String(header, DREAMCAST_PRODUCT_OFFSET, DREAMCAST_PRODUCT_SIZE, Charsets.ISO_8859_1)
    return product.uppercase().filter { it in 'A'..'Z' || it in '0'..'9' }
}

/** The product number of the Mega Drive header of sector 0 (`GM MK-4407 -00` gives `MK-4407-00`); empty without the SEGA signature. */
private fun segaCdProduct(image: DiscImage): String {
    val sector = image.userData(0) ?: return ""
    val signature = String(sector, SEGA_CD_SIGNATURE_OFFSET, SEGA_CD_SIGNATURE.length, Charsets.ISO_8859_1)
    if (signature != SEGA_CD_SIGNATURE) {
        return ""
    }
    val field = String(sector, SEGA_CD_PRODUCT_OFFSET, SEGA_CD_PRODUCT_SIZE, Charsets.ISO_8859_1)
    val start = field.trimStart(::isPadding)
    val product = SEGA_CD_PRODUCT.find(start)?.groupValues?.get(1) ?: return ""
    return product.filterNot(::isPadding)
}

private fun isPadding(char: Char): Boolean = char.isWhitespace() || char == '\u0000'
