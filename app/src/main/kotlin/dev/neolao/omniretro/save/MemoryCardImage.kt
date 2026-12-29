package dev.neolao.omniretro.save

import java.io.IOException

/** The card is damaged, or of a kind the app does not know. */
internal class MemoryCardDamagedException(
    message: String,
) : IOException(message)

/** A save of a memory card, whichever the console. */
internal interface MemoryCardSave {
    val name: String

    /** What the card says of the save besides its name; empty when it says nothing. */
    val description: String

    /** When the save was last written, in milliseconds since 1970. */
    val modified: Long

    /** Its files by path. */
    val files: SaveFiles

    val label: String
        get() = saveLabelOf(name, description)

    fun hasSameFilesAs(other: MemoryCardSave): Boolean = digestOf(files) == digestOf(other.files)
}

/** What names a save to the player: its [description] when it has one, then its [name]. */
internal fun saveLabelOf(
    name: String,
    description: String,
): String {
    if (description.isEmpty()) {
        return name
    }
    return "$description ($name)"
}

/** The file system of a memory card, read from the bytes of its file and changed in memory. */
internal interface MemoryCardImage<S : MemoryCardSave> {
    /** Throws [MemoryCardDamagedException] when what it reads makes no sense, as every function does. */
    fun saves(): List<S>

    /** Writes [save], in place of the one of the same name if any; false, and nothing changes, when the card has no room for it. */
    fun put(save: S): Boolean

    /** Frees every save that is not of the console itself. */
    fun clear()

    fun toBytes(): ByteArray
}
