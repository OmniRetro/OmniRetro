package dev.neolao.omniretro.save

import dev.neolao.omniretro.folder.Folder
import java.io.File
import java.io.IOException

/**
 * The memory card a game plays with, for a console whose emulator keeps it as one file: [cardName], in [inSaveFolder] and in the
 * folder [appFolder] of the core saves. Only that card is ever read, written or recorded. Its name is the save name and the one
 * file of the save.
 */
internal sealed class MemoryCardSaveData(
    final override val system: String,
    val cardName: String,
    private val appFolder: String,
) : SaveDataLayout {
    /** The card in the folder the app gives the cores for their saves. */
    fun cardIn(coreSaves: File): File = File(File(coreSaves, appFolder), cardName)

    override val ownSaves: Set<String> = setOf(cardName)

    // As for the GameCube: a game writes a save in many small steps, and the player can leave between two of them.
    override val settleMillis = 1_500L

    override fun inCoreSaves(coreSaves: Folder): Folder = createdFolder(coreSaves, appFolder)

    override fun stored(root: Folder): Map<String, StoredSave> {
        val entry = root.find(cardName)
        if (entry == null) {
            return emptyMap()
        }
        return mapOf(cardName to StoredSave(root, listOf(entry)))
    }

    override fun read(
        root: Folder,
        name: String,
    ): SaveFiles? {
        val entry = root.find(cardName)
        if (name != cardName || entry == null) {
            return null
        }
        return mapOf(cardName to root.read(entry))
    }

    override fun write(
        root: Folder,
        name: String,
        save: SaveFiles?,
    ) {
        if (name != cardName) {
            throw IOException("Not the memory card $cardName: $name")
        }
        if (save == null) {
            root.find(cardName)?.let { root.delete(it) }
            return
        }
        val bytes = save[cardName]
        if (save.size != 1 || bytes == null) {
            throw IOException("The memory card must be the one file $cardName")
        }
        val written = writeSave(root, cardName, bytes)
        if (written is SaveWrite.Failed) {
            throw IOException("Cannot write the memory card $cardName", written.cause)
        }
    }

    /** Whether [folder] holds the card. An emulator can also make a folder of a card: throws [IOException], a file cannot replace it. */
    protected fun hasCard(folder: Folder): Boolean {
        if (cardName in folder.folders()) {
            throw IOException("The memory card $cardName is a folder")
        }
        return folder.find(cardName) != null
    }

    /** Whether [card] is a card a game or the console formatted: an emulator killed while it created one leaves something else. */
    protected abstract fun isFormatted(card: ByteArray): Boolean

    override fun isWhole(save: SaveFiles): Boolean {
        val card = save.values.singleOrNull()
        return card != null && isFormatted(card)
    }
}

/** The one card of every game of a console. */
internal sealed interface SharedMemoryCard {
    val cardName: String

    /** Its path in the save folder of the system where Batocera has it, which is where it is created. */
    val batoceraPath: String

    /** Its path in [systemFolder], where it is or where it will be created. Creates nothing. Throws [IOException]. */
    fun pathIn(systemFolder: Folder): String
}

internal fun createdFolder(
    parent: Folder,
    name: String,
): Folder {
    val folder = parent.subfolder(name, create = true)
    if (folder == null) {
        throw IOException("Cannot create the memory card folder $name")
    }
    return folder
}
