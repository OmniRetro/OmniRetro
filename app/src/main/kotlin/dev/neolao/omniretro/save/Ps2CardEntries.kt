package dev.neolao.omniretro.save

import dev.neolao.omniretro.rom.serialOf
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.TimeZone

internal const val CARD_ENTRY_BYTES = 512
private const val LENGTH_OFFSET = 4
private const val CLUSTER_OFFSET = 16
private const val PARENT_ENTRY_OFFSET = 20
private const val MODIFIED_OFFSET = 24
private const val NAME_OFFSET = 64
private const val NAME_BYTES = 32

private const val FILE_MODE = 0x0010
private const val FOLDER_MODE = 0x0020
private const val EXISTS_MODE = 0x8000

/** The cluster of an empty file. */
internal const val NO_CLUSTER = -1

/** `BESLES-54355...`: two letters for the region, the serial of the disc, then what the game wants. */
private val SAVE_SERIAL = Regex("""^B[A-Z]([A-Z]{4})[-_](\d{5})""")

/** The settings of the console, which it keeps on every card. */
private val CONSOLE_SETTINGS = Regex("""^B[A-Z]DATA-SYSTEM$""")

/** The clock of the console is set to the time of Japan. */
private val CARD_TIME_ZONE = TimeZone.getTimeZone("GMT+9")

/** An entry of a folder of the card, as its [bytes] on the card: every field the app does not know is kept. */
internal class Ps2CardEntry(
    private val bytes: ByteArray,
) {
    private val fields = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
    private val mode = fields.getShort(0).toInt() and 0xFFFF

    val exists = mode and EXISTS_MODE != 0
    val isFolder = mode and FOLDER_MODE != 0
    val isFile = mode and FILE_MODE != 0

    /** In bytes for a file, in entries for a folder. */
    val length = fields.getInt(LENGTH_OFFSET)
    val cluster = fields.getInt(CLUSTER_OFFSET)

    val name: String
        get() {
            val end = (NAME_OFFSET until NAME_OFFSET + NAME_BYTES).firstOrNull { bytes[it].toInt() == 0 }
            val nameEnd = end ?: (NAME_OFFSET + NAME_BYTES)
            return String(bytes, NAME_OFFSET, nameEnd - NAME_OFFSET, Charsets.ISO_8859_1)
        }

    /** In milliseconds since 1970. */
    val modified: Long
        get() {
            val calendar = GregorianCalendar(CARD_TIME_ZONE)
            calendar.clear()
            calendar.set(
                fields.getShort(MODIFIED_OFFSET + 6).toInt(),
                bytes[MODIFIED_OFFSET + 5].toInt() - 1 + Calendar.JANUARY,
                bytes[MODIFIED_OFFSET + 4].toInt(),
                bytes[MODIFIED_OFFSET + 3].toInt(),
                bytes[MODIFIED_OFFSET + 2].toInt(),
                bytes[MODIFIED_OFFSET + 1].toInt(),
            )
            return calendar.timeInMillis
        }

    fun toBytes(): ByteArray = bytes.copyOf()

    fun at(
        cluster: Int,
        length: Int,
    ): Ps2CardEntry = changed { putInt(CLUSTER_OFFSET, cluster).putInt(LENGTH_OFFSET, length) }

    /** The `.` entry of a folder tells where the entry of that folder is: in the folder at [cluster], at [index]. */
    fun pointingTo(
        cluster: Int,
        index: Int,
    ): Ps2CardEntry = changed { putInt(CLUSTER_OFFSET, cluster).putInt(PARENT_ENTRY_OFFSET, index) }

    fun deleted(): Ps2CardEntry = changed { putShort(0, (mode and EXISTS_MODE.inv()).toShort()) }

    private fun changed(change: ByteBuffer.() -> Unit): Ps2CardEntry {
        val copy = bytes.copyOf()
        ByteBuffer.wrap(copy).order(ByteOrder.LITTLE_ENDIAN).change()
        return Ps2CardEntry(copy)
    }
}

/** What a card holds under [entry], wherever its clusters are. */
internal sealed interface Ps2CardItem {
    val entry: Ps2CardEntry
}

internal class Ps2CardFile(
    override val entry: Ps2CardEntry,
    val bytes: ByteArray,
) : Ps2CardItem

/** [self] and [parent] are its `.` and `..` entries. */
internal class Ps2CardFolder(
    override val entry: Ps2CardEntry,
    val self: Ps2CardEntry,
    val parent: Ps2CardEntry,
    val items: List<Ps2CardItem>,
) : Ps2CardItem

/** Whether the folder [name] of the root holds the settings of the console, not a save. */
internal fun isConsoleSettings(name: String): Boolean = CONSOLE_SETTINGS.matches(name)

/** A save of a memory card: one [folder] of its root. */
internal class Ps2CardSave(
    val folder: Ps2CardFolder,
) {
    val name: String = folder.entry.name

    /** The serial of the disc that made the save, as the library reads it (`SLES-54355`); null when its name has none. */
    val serial: String? = SAVE_SERIAL.find(name)?.let { serialOf(it.groupValues[1], it.groupValues[2]) }

    /** When the save was last written, in milliseconds since 1970. */
    val modified: Long = maxOf(folder.entry.modified, folder.items.maxOfOrNull { it.entry.modified } ?: 0L)

    /** Its files by path. */
    val files: SaveFiles by lazy { filesOf(folder, "") }

    fun hasSameFilesAs(other: Ps2CardSave): Boolean = digestOf(files) == digestOf(other.files)
}

private fun filesOf(
    folder: Ps2CardFolder,
    path: String,
): Map<String, ByteArray> {
    val files = mutableMapOf<String, ByteArray>()
    for (item in folder.items) {
        val itemPath = path + item.entry.name
        when (item) {
            is Ps2CardFile -> files[itemPath] = item.bytes
            is Ps2CardFolder -> files.putAll(filesOf(item, "$itemPath/"))
        }
    }
    return files
}
