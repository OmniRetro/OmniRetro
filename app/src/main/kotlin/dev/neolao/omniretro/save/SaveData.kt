package dev.neolao.omniretro.save

import dev.neolao.omniretro.folder.CONFLICT_MARK
import dev.neolao.omniretro.folder.Entry
import dev.neolao.omniretro.folder.Folder
import dev.neolao.omniretro.folder.SCRATCH_PREFIX
import dev.neolao.omniretro.folder.withinMemory
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * The files of one save, by path from the save's folder, `/` between the parts: a PSP keeps each save as a folder of files,
 * a 3DS as a tree. A path ending in `/` is an empty folder, whose bytes are none.
 */
typealias SaveFiles = Map<String, ByteArray>

/** The file describing a PSP save: written last, so that it never describes files that are not there yet. */
private const val PSP_DESCRIPTION = "PARAM.SFO"

/** The folder of the PSP saves in [memoryStick], the root of a PSP memory stick, where PPSSPP keeps them too; created. */
fun saveDataFolder(memoryStick: Folder): Folder {
    val saves = memoryStick.subfolder("PSP", create = true)?.subfolder("SAVEDATA", create = true)
    if (saves == null) {
        throw IOException("Cannot create the PSP save folder")
    }
    return saves
}

/** A file of a save: its [path] from the save's folder, and where it is stored. */
internal class StoredFile(
    val path: String,
    val folder: Folder,
    val entry: Entry,
)

/**
 * A save where it is stored: its files are listed at once and only read when asked for. [emptyFolders] are the paths of the
 * folders of the save that hold nothing.
 */
internal class StoredSave(
    listed: List<StoredFile>,
    private val emptyFolders: List<String> = emptyList(),
) {
    /** The files directly in [folder], listed as [entries]. */
    constructor(folder: Folder, entries: List<Entry>) : this(entries.map { StoredFile(it.name, folder, it) })

    private val stored =
        listed.filter {
            !it.entry.name.startsWith(SCRATCH_PREFIX) &&
                !it.entry.name.contains(CONFLICT_MARK)
        }

    val isEmpty: Boolean get() = stored.isEmpty() && emptyFolders.isEmpty()

    /** Changes with any file of the save, without reading them; null when the storage does not date its files. */
    val stamp: String? by lazy {
        if (stored.any { it.entry.modified == null }) {
            null
        } else {
            val files = stored.sortedBy { it.path }.map { "${it.path}:${it.entry.modified}" }
            (files + emptyFolders.sorted().map { "$it/" }).joinToString("/")
        }
    }

    /** The content, read once and kept; [read] gives it without keeping it. */
    val files: SaveFiles by lazy { read() }

    fun read(): SaveFiles =
        stored.associate { it.path to it.folder.read(it.entry) } + emptyFolders.associate { "$it/" to ByteArray(0) }
}

/** False for a path of a save that is empty, absolute, or has an empty part, `.`, `..` or a backslash; a trailing `/` marks a folder. */
internal fun isSafeSavePath(path: String): Boolean {
    val parts = path.removeSuffix("/").split('/')
    return '\\' !in path && parts.none { it.isEmpty() || it == "." || it == ".." }
}

/** Every save of [saveData] by the name of its folder; an empty or hidden folder is no save. */
internal fun storedSaves(saveData: Folder): Map<String, StoredSave> =
    saveData
        .folders()
        .filterKeys { !it.startsWith('.') }
        .mapValues { StoredSave(it.value, it.value.entries()) }
        .filterValues { !it.isEmpty }

/** The save [name] of [saveData]; null when absent or empty. */
internal fun readSaveFiles(
    saveData: Folder,
    name: String,
): SaveFiles? {
    val folder = saveData.subfolder(name, create = false)
    if (folder == null) {
        return null
    }
    return StoredSave(folder, folder.entries()).files.ifEmpty { null }
}

/** Makes the save [name] of [saveData] hold exactly the files of [save] (null: none). Each file is replaced whole; the save is not. */
internal fun writeSaveFiles(
    saveData: Folder,
    name: String,
    save: SaveFiles?,
) {
    val wanted = save.orEmpty()
    if (wanted.keys.any { '/' in it }) {
        throw IOException("A PSP save is a folder of files, not of folders: $name")
    }
    val folder = saveData.subfolder(name, create = wanted.isNotEmpty())
    if (folder == null) {
        return
    }
    for (file in wanted.keys.sortedBy { it == PSP_DESCRIPTION }) {
        val written = writeSave(folder, file, wanted.getValue(file))
        if (written is SaveWrite.Failed) {
            throw IOException("Cannot write $file of the PSP save $name", written.cause)
        }
    }
    for (entry in folder.entries()) {
        if (entry.name !in wanted && !entry.name.contains(CONFLICT_MARK)) {
            folder.delete(entry)
        }
    }
}

/**
 * [saves] in one zip file, empty when there are none. The same saves give the same bytes on every device, since save states
 * compare them: a fixed local date (a zip holds no time zone) and no compression, whose result depends on the system.
 */
internal fun packSaveData(saves: Map<String, SaveFiles>): ByteArray {
    val out = ByteArrayOutputStream()
    if (saves.isEmpty()) {
        return out.toByteArray()
    }
    val time = GregorianCalendar(2000, Calendar.JANUARY, 1).timeInMillis
    ZipOutputStream(out).use { zip ->
        for ((folder, files) in saves.toSortedMap()) {
            for ((name, bytes) in files.toSortedMap()) {
                val entry = ZipEntry("$folder/$name")
                entry.time = time
                entry.method = ZipEntry.STORED
                entry.size = bytes.size.toLong()
                entry.crc = CRC32().apply { update(bytes) }.value
                zip.putNextEntry(entry)
                zip.write(bytes)
                zip.closeEntry()
            }
        }
    }
    return out.toByteArray()
}

/** The saves [packSaveData] packed; throws [IOException] when [archive] is damaged or names a file outside a save folder. */
internal fun unpackSaveData(archive: ByteArray): Map<String, SaveFiles> {
    val saves = sortedMapOf<String, MutableMap<String, ByteArray>>()
    ZipInputStream(ByteArrayInputStream(archive)).use { zip ->
        var entry = zip.nextEntry
        while (entry != null) {
            val save = entry.name.substringBefore('/')
            val path = entry.name.substringAfter('/')
            if (save == entry.name || path.isEmpty() || !isSafeSavePath(entry.name)) {
                throw IOException("Unexpected file in the save archive: ${entry.name}")
            }
            saves.getOrPut(save) { sortedMapOf() }[path] = withinMemory(entry.name) { zip.readBytes() }
            entry = zip.nextEntry
        }
    }
    if (saves.isEmpty()) {
        throw IOException("The PSP save archive is empty or damaged")
    }
    return saves
}

/** Tells one content of a save from another; null for no save. */
internal fun digestOf(save: SaveFiles?): String? {
    if (save == null) {
        return null
    }
    return contentDigest(save)
}

internal fun contentDigest(save: SaveFiles): String {
    val digest = MessageDigest.getInstance("SHA-256")
    for ((name, bytes) in save.toSortedMap()) {
        digest.update("$name/${bytes.size}/".toByteArray())
        digest.update(bytes)
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}
