package dev.neolao.omniretro.bios

import dev.neolao.omniretro.folder.ReadTree
import dev.neolao.omniretro.folder.SCRATCH_PREFIX
import dev.neolao.omniretro.folder.TreeNode
import dev.neolao.omniretro.rom.Ps2BiosProblem
import dev.neolao.omniretro.rom.Ps2BiosRefusal
import java.io.File
import java.io.IOException
import java.io.InputStream

private const val MIB = 1024 * 1024
private const val ROM_ENTRY_BYTES = 16
private const val ROM_NAME_BYTES = 10
private const val PS1_SIZE = 512 * 1024
private const val VERSION_LENGTH = 14
private const val ZONE_AT = 4

/** A BIOS of the PlayStation 2 is 4 to 8 MiB; the small files the core writes beside it (`.nvm`, `.mec`) are not BIOS files. */
const val PS2_BIOS_MIN_BYTES = 4 * MIB
const val PS2_BIOS_MAX_BYTES = 8 * MIB

/** The build stamp of a PlayStation 1 ROM laid out like a PlayStation 2 BIOS, which the cores refuse too. */
private const val PS1_STAMP = "20111012-094243"

/** Where a BIOS was made for, by the letter of its version. */
enum class Ps2Zone(
    val letter: Char?,
) {
    Japan('J'),
    Usa('A'),
    Europe('E'),
    Asia('H'),
    China('C'),

    /** An arcade board or a development console, whose BIOS the cores refuse. */
    Arcade('T'),
    Other(null),
}

/** What a file is: a BIOS of [version] (`02.50`), [zone] and build [date] (`2004-06-14`), or refused. */
sealed interface Ps2BiosCheck {
    data class Good(
        val version: String,
        val zone: Ps2Zone,
        val date: String,
    ) : Ps2BiosCheck

    data class Refused(
        val reason: Ps2BiosRefusal,
    ) : Ps2BiosCheck
}

/** Reads [bytes] as PCSX2 does (LoadBiosVersion): the ROM directory, then the ROMVER file it lists. */
fun checkPs2Bios(bytes: ByteArray): Ps2BiosCheck {
    val sizeRefusal = refusalBySize(bytes.size)
    if (sizeRefusal != null) {
        return Ps2BiosCheck.Refused(sizeRefusal)
    }
    val first = resetEntryOf(bytes)
    if (first == null) {
        return Ps2BiosCheck.Refused(Ps2BiosRefusal.NotBios)
    }
    var entry: Int = first
    var offset = 0L
    var version: String? = null
    var stamp = ""
    while (entry + ROM_ENTRY_BYTES <= bytes.size) {
        val name = nameAt(bytes, entry)
        if (name.isEmpty() || name.length == ROM_NAME_BYTES) {
            break
        }
        if (name == "EXTINFO") {
            stamp = textAt(bytes, offset + ROM_ENTRY_BYTES, 15)
        }
        if (name == "ROMVER") {
            version = textAt(bytes, offset, VERSION_LENGTH)
        }
        offset += (sizeAt(bytes, entry) + ROM_ENTRY_BYTES - 1) / ROM_ENTRY_BYTES * ROM_ENTRY_BYTES
        entry += ROM_ENTRY_BYTES
    }
    return checkRomFields(version, stamp, offset, bytes.size)
}

/** Where the ROM directory starts: its first entry is named RESET. */
private fun resetEntryOf(bytes: ByteArray): Int? {
    var entry = 0
    while (entry + ROM_ENTRY_BYTES <= bytes.size) {
        if (nameAt(bytes, entry) == "RESET") {
            return entry
        }
        entry += ROM_ENTRY_BYTES
    }
    return null
}

private fun refusalBySize(size: Int): Ps2BiosRefusal? {
    if (size == PS1_SIZE) {
        return Ps2BiosRefusal.Ps1Bios
    }
    if (size < PS2_BIOS_MIN_BYTES) {
        return Ps2BiosRefusal.TooSmall
    }
    if (size > PS2_BIOS_MAX_BYTES) {
        return Ps2BiosRefusal.TooBig
    }
    return null
}

private fun checkRomFields(
    version: String?,
    stamp: String,
    end: Long,
    size: Int,
): Ps2BiosCheck {
    if (version == null || version.length < VERSION_LENGTH) {
        return Ps2BiosCheck.Refused(Ps2BiosRefusal.Damaged)
    }
    if (stamp == PS1_STAMP) {
        return Ps2BiosCheck.Refused(Ps2BiosRefusal.Ps1Bios)
    }
    if (end > size) {
        return Ps2BiosCheck.Refused(Ps2BiosRefusal.Incomplete)
    }
    val zone = Ps2Zone.entries.firstOrNull { it.letter == version[ZONE_AT] } ?: Ps2Zone.Other
    if (zone == Ps2Zone.Arcade) {
        return Ps2BiosCheck.Refused(Ps2BiosRefusal.ArcadeBoard)
    }
    val date = "${version.substring(6, 10)}-${version.substring(10, 12)}-${version.substring(12, 14)}"
    return Ps2BiosCheck.Good("${version.substring(0, 2)}.${version.substring(2, 4)}", zone, date)
}

private fun nameAt(
    bytes: ByteArray,
    at: Int,
): String {
    var end = at
    while (end < at + ROM_NAME_BYTES && bytes[end] != 0.toByte()) {
        end++
    }
    return String(bytes, at, end - at, Charsets.ISO_8859_1)
}

private fun textAt(
    bytes: ByteArray,
    at: Long,
    length: Int,
): String {
    if (at + length > bytes.size) {
        return ""
    }
    return String(bytes, at.toInt(), length, Charsets.ISO_8859_1)
}

private fun sizeAt(
    bytes: ByteArray,
    entry: Int,
): Long {
    var size = 0L
    for (i in 3 downTo 0) {
        size = (size shl 8) or (bytes[entry + 12 + i].toLong() and 0xFF)
    }
    return size
}

enum class Ps2Region(
    val zones: Set<Ps2Zone>,
) {
    Europe(setOf(Ps2Zone.Europe)),
    Usa(setOf(Ps2Zone.Usa)),
    JapanAsia(setOf(Ps2Zone.Japan, Ps2Zone.Asia, Ps2Zone.China)),
}

private const val SERIAL_LETTERS = 4

/** The region of a game from its serial (`SLES-54355`); null for any other serial. */
fun ps2RegionOf(serial: String): Ps2Region? {
    if (serial.length < SERIAL_LETTERS || serial[0] != 'S' || serial[1] !in "LC") {
        return null
    }
    return when (serial[2]) {
        'E' -> Ps2Region.Europe
        'U' -> Ps2Region.Usa
        'P', 'A', 'K' -> Ps2Region.JapanAsia
        else -> null
    }
}

/** A file of the BIOS folder that may be a PlayStation 2 BIOS, with what it is; [id] opens it in the tree. */
data class Ps2BiosFile(
    val name: String,
    val id: String,
    val size: Long,
    val modified: Long,
    val check: Ps2BiosCheck,
)

/**
 * The BIOS the games of [region] start with, among the good ones of [files]: those of the region first, then the newest version,
 * then the name, so that the same files always give the same BIOS. Null when none is good.
 */
fun chooseBios(
    files: List<Ps2BiosFile>,
    region: Ps2Region?,
): Ps2BiosFile? {
    val good =
        files.mapNotNull { file ->
            val check = file.check
            if (check is Ps2BiosCheck.Good) {
                file to check
            } else {
                null
            }
        }
    val ordered =
        good.sortedWith(
            compareByDescending<Pair<Ps2BiosFile, Ps2BiosCheck.Good>> { (_, check) ->
                region != null &&
                    check.zone in region.zones
            }.thenByDescending { (_, check) -> check.version }
                .thenBy { (file, _) -> file.name },
        )
    return ordered.firstOrNull()?.first
}

/** [files] without the good ones no game starts with, whatever its region; the refused ones stay, with their reason. */
fun withoutUnusedBios(files: List<Ps2BiosFile>): List<Ps2BiosFile> {
    val regions = Ps2Region.entries + null
    val used = regions.map { chooseBios(files, it) }
    return files.filter { it.check is Ps2BiosCheck.Refused || it in used }
}

sealed interface Ps2BiosScan {
    data class Listed(
        val files: List<Ps2BiosFile>,
    ) : Ps2BiosScan

    /** The folder or one of its files could not be read: nothing is known. */
    data object Unreachable : Ps2BiosScan
}

private val PS2_NAME = Regex("ps2|scph.?[1-9]\\d{4}|playstation.?2", RegexOption.IGNORE_CASE)
private val ARCHIVE_EXTENSIONS = setOf("zip", "7z", "rar")

/**
 * Finds the PlayStation 2 BIOS files in a folder and its subfolders. A file is read once: while its id, size and date stay the
 * same the answer of the last scan is kept.
 */
class Ps2BiosScanner(
    private val onError: (IOException) -> Unit,
) {
    private var known = emptyList<Ps2BiosFile>()

    /** Blocking. */
    @Synchronized
    fun scan(tree: ReadTree): Ps2BiosScan {
        val found = mutableListOf<Ps2BiosFile>()
        try {
            collect(tree, tree.rootId, found)
        } catch (e: IOException) {
            onError(e)
            return Ps2BiosScan.Unreachable
        }
        known = found
        return Ps2BiosScan.Listed(found)
    }

    private fun collect(
        tree: ReadTree,
        dirId: String,
        found: MutableList<Ps2BiosFile>,
    ) {
        for (node in tree.children(dirId)) {
            if (node.name.startsWith(SCRATCH_PREFIX)) {
                continue
            }
            if (node.isFolder) {
                collect(tree, node.id, found)
                continue
            }
            val check: Ps2BiosCheck
            if (isArchiveOfBios(node.name)) {
                check = Ps2BiosCheck.Refused(Ps2BiosRefusal.Archive)
            } else if (mayBeBios(node.name, node.size)) {
                check = checkOf(tree, node)
            } else {
                continue
            }
            found += Ps2BiosFile(node.name, node.id, node.size, node.lastModified, check)
        }
    }

    private fun checkOf(
        tree: ReadTree,
        node: TreeNode,
    ): Ps2BiosCheck {
        val same =
            known.firstOrNull {
                it.id == node.id && it.name == node.name && it.size == node.size && it.modified == node.lastModified
            }
        if (same != null) {
            return same.check
        }
        return checkPs2Bios(tree.open(node.id).use { it.readBytes() })
    }

    private fun isArchiveOfBios(name: String): Boolean =
        name.substringAfterLast('.').lowercase() in ARCHIVE_EXTENSIONS && PS2_NAME.containsMatchIn(name)

    /** By size, or by name so that a wrong file gets its reason; the small companions are left out. */
    private fun mayBeBios(
        name: String,
        size: Long,
    ): Boolean {
        if (isBiosSized(size)) {
            return true
        }
        return size <= PS2_BIOS_MAX_BYTES && name.endsWith(".bin", ignoreCase = true) && PS2_NAME.containsMatchIn(name)
    }
}

private fun isBiosSized(bytes: Long): Boolean = bytes in PS2_BIOS_MIN_BYTES..PS2_BIOS_MAX_BYTES

sealed interface Ps2BiosPreparation {
    data object Ready : Ps2BiosPreparation

    data class Failed(
        val problem: Ps2BiosProblem,
    ) : Ps2BiosPreparation
}

/**
 * Gives a PCSX2 core, in its [systemDirectory], the BIOS [chooseBios] picks in [scan] (null: no BIOS folder is chosen) for a
 * game of [region], read through [open]. The other files of a BIOS size there are then removed, the small ones the core
 * writes are kept. While the folder cannot be read, the BIOS of an earlier game does. Blocking.
 */
fun preparePs2Bios(
    scan: Ps2BiosScan?,
    region: Ps2Region?,
    systemDirectory: File,
    open: (Ps2BiosFile) -> InputStream,
): Ps2BiosPreparation {
    val directory = File(systemDirectory, "pcsx2/bios")
    return when (scan) {
        null -> Ps2BiosPreparation.Failed(Ps2BiosProblem.NoFolder)
        Ps2BiosScan.Unreachable -> withPlacedBios(directory)
        is Ps2BiosScan.Listed -> placeBest(scan.files, region, directory, open)
    }
}

private fun placeBest(
    files: List<Ps2BiosFile>,
    region: Ps2Region?,
    directory: File,
    open: (Ps2BiosFile) -> InputStream,
): Ps2BiosPreparation {
    val chosen = chooseBios(files, region)
    if (chosen == null) {
        return Ps2BiosPreparation.Failed(problemWithoutGoodBios(files))
    }
    try {
        place(chosen, directory, open)
    } catch (e: IOException) {
        return Ps2BiosPreparation.Failed(Ps2BiosProblem.CopyFailed)
    }
    return Ps2BiosPreparation.Ready
}

private fun withPlacedBios(directory: File): Ps2BiosPreparation {
    if (directory.listFiles().orEmpty().any(::isPlacedBios)) {
        return Ps2BiosPreparation.Ready
    }
    return Ps2BiosPreparation.Failed(Ps2BiosProblem.FolderUnreadable)
}

private fun isPlacedBios(file: File): Boolean = isBiosSized(file.length()) && !file.name.startsWith(SCRATCH_PREFIX)

private fun problemWithoutGoodBios(files: List<Ps2BiosFile>): Ps2BiosProblem {
    val only = files.singleOrNull()
    val check = only?.check
    if (only != null && check is Ps2BiosCheck.Refused) {
        return Ps2BiosProblem.OnlyRefused(only.name, check.reason)
    }
    return Ps2BiosProblem.NoneFound
}

/** Through a scratch file, so that a killed copy is never taken for a BIOS; the former BIOS goes only once the new one is there. */
private fun place(
    chosen: Ps2BiosFile,
    directory: File,
    open: (Ps2BiosFile) -> InputStream,
) {
    if (!directory.isDirectory && !directory.mkdirs()) {
        throw IOException("Cannot create ${directory.path}")
    }
    val target = File(directory, chosen.name)
    val bytes = open(chosen).use { it.readBytes() }
    if (bytes.size.toLong() != chosen.size) {
        throw IOException("${chosen.name} was read short")
    }
    if (!holds(target, bytes)) {
        val scratch = File(directory, SCRATCH_PREFIX + chosen.name)
        try {
            scratch.writeBytes(bytes)
            if (!scratch.renameTo(target)) {
                throw IOException("Cannot rename ${scratch.name}")
            }
        } finally {
            scratch.delete()
        }
    }
    for (other in directory.listFiles().orEmpty()) {
        if (other.name != chosen.name && (isBiosSized(other.length()) || other.name.startsWith(SCRATCH_PREFIX))) {
            other.delete()
        }
    }
}

private fun holds(
    file: File,
    bytes: ByteArray,
): Boolean = file.length() == bytes.size.toLong() && file.readBytes().contentEquals(bytes)
