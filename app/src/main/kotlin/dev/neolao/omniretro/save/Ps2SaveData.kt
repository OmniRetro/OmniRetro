package dev.neolao.omniretro.save

import dev.neolao.omniretro.folder.Folder
import dev.neolao.omniretro.rom.PS2_SYSTEM
import java.io.File
import java.io.IOException

internal const val CARD_EXTENSION = ".ps2"
private const val CARD_MARK = "Sony PS2 Memory Card Format "
private const val CARD_SECTOR_BYTES = 528

/** A formatted card of 8 MB: 16384 pages of 528 bytes. */
private const val CARD_MIN_BYTES = 8_650_752

/** The first card of PCSX2, by the name it gives it. */
private const val SHARED_CARD_OWNER = "Mcd001"
const val PCSX2_FIRST_CARD = SHARED_CARD_OWNER + CARD_EXTENSION

/** Where Batocera keeps the cards of PCSX2, in the save folder of the system. */
private const val BATOCERA_CARD_FOLDER = "pcsx2"

/** Which memory card the PlayStation 2 games play with (ADR 062). */
enum class Ps2CardChoice(
    val id: String,
) {
    PER_GAME("per_game"),
    SHARED("shared"),
}

/** The card whose id is [storedId], one per game by default. */
fun ps2CardChoiceOf(storedId: String?): Ps2CardChoice =
    Ps2CardChoice.entries.firstOrNull { it.id == storedId } ?: Ps2CardChoice.PER_GAME

internal fun ps2SaveDataOf(
    saveBaseName: String,
    card: Ps2CardChoice,
): Ps2SaveData =
    when (card) {
        Ps2CardChoice.PER_GAME -> Ps2GameCard(saveBaseName)
        Ps2CardChoice.SHARED -> Ps2SharedCard
    }

/**
 * The memory card a PlayStation 2 game plays with: one standard `.ps2` file, [cardName], in [inSaveFolder] and in the folder
 * [appFolder] of the core saves. Only that card is ever read, written or recorded: the cards weigh 8 MB each. Its name is the
 * save name and the one file of the save.
 */
internal sealed class Ps2SaveData(
    val cardName: String,
    private val appFolder: String,
) : SaveDataLayout {
    /** The card in the folder the app gives the cores for their saves. */
    fun cardIn(coreSaves: File): File = File(File(coreSaves, appFolder), cardName)

    override val system = PS2_SYSTEM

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

    override fun isWhole(save: SaveFiles): Boolean {
        val bytes = save.values.singleOrNull()
        return bytes != null && isFormattedCard(bytes)
    }
}

/** Whether [file] is a memory card a game or the console formatted, by its size and its first bytes. */
internal fun isFormattedCard(file: ByteArray): Boolean {
    if (file.size < CARD_MIN_BYTES || file.size % CARD_SECTOR_BYTES != 0) {
        return false
    }
    return String(file, 0, CARD_MARK.length, Charsets.ISO_8859_1) == CARD_MARK
}

/** The card of the game whose saves are named [saveBaseName], named after it, in the save folder of the system. */
internal data class Ps2GameCard(
    val saveBaseName: String,
) : Ps2SaveData(cardName = saveBaseName + CARD_EXTENSION, appFolder = PS2_SYSTEM) {
    override val recordName = "ps2-$saveBaseName.txt"

    override fun inSaveFolder(systemFolder: Folder): Folder = systemFolder
}

/** The one card of every game, where Batocera has it. In the app it is kept apart from the cards of the games. */
internal data object Ps2SharedCard : Ps2SaveData(cardName = PCSX2_FIRST_CARD, appFolder = "ps2_shared") {
    const val BATOCERA_PATH = "$BATOCERA_CARD_FOLDER/$PCSX2_FIRST_CARD"

    override val recordName = "ps2_shared.txt"

    override fun ownerOf(game: String): String = SHARED_CARD_OWNER

    override fun inSaveFolder(systemFolder: Folder): Folder {
        if (isAtRoot(systemFolder)) {
            return systemFolder
        }
        return createdFolder(systemFolder, BATOCERA_CARD_FOLDER)
    }

    /** The path of the card in [systemFolder], where it is or where it will be created. */
    fun pathIn(systemFolder: Folder): String {
        if (isAtRoot(systemFolder)) {
            return cardName
        }
        return BATOCERA_PATH
    }

    /** Only when the folder of Batocera has no card. PCSX2 can also make a folder of a card: throws [IOException], a file cannot replace it. */
    private fun isAtRoot(systemFolder: Folder): Boolean {
        val batoceraFolder = systemFolder.subfolder(BATOCERA_CARD_FOLDER, create = false)
        if (batoceraFolder != null && hasCard(batoceraFolder)) {
            return false
        }
        return hasCard(systemFolder)
    }

    private fun hasCard(folder: Folder): Boolean {
        if (cardName in folder.folders()) {
            throw IOException("The memory card $cardName is a folder")
        }
        return folder.find(cardName) != null
    }
}

/**
 * The path of the shared card in the save folder [root], where it is or where the first game will create it; null when the
 * folder cannot be reached. Creates nothing. Throws [IOException] when it cannot be read or a folder has the name of the card.
 */
fun ps2SharedCardPath(root: SaveRoot): String? {
    val saves = folderOf(root)
    if (saves == null) {
        return null
    }
    val systemFolder = saves.subfolder(PS2_SYSTEM, create = false)
    if (systemFolder == null) {
        return "$PS2_SYSTEM/${Ps2SharedCard.BATOCERA_PATH}"
    }
    return "$PS2_SYSTEM/${Ps2SharedCard.pathIn(systemFolder)}"
}

/** The folder [root] is; null when it cannot be reached. */
internal fun folderOf(root: SaveRoot): Folder? =
    when (root) {
        is SaveRoot.AppStorage -> root.folder
        is SaveRoot.Chosen -> root.folder
        SaveRoot.Unavailable -> null
    }

private fun createdFolder(
    parent: Folder,
    name: String,
): Folder {
    val folder = parent.subfolder(name, create = true)
    if (folder == null) {
        throw IOException("Cannot create the PlayStation 2 card folder $name")
    }
    return folder
}
