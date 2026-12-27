package dev.neolao.omniretro.save

import dev.neolao.omniretro.folder.Folder
import dev.neolao.omniretro.rom.PS2_SYSTEM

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

internal fun ps2SaveDataOf(
    saveBaseName: String,
    card: MemoryCardChoice,
): Ps2SaveData =
    when (card) {
        MemoryCardChoice.PER_GAME -> Ps2GameCard(saveBaseName)
        MemoryCardChoice.SHARED -> Ps2SharedCard
    }

/** The memory card a PlayStation 2 game plays with: one standard `.ps2` file of 8 MB. */
internal sealed class Ps2SaveData(
    cardName: String,
    appFolder: String,
) : MemoryCardSaveData(PS2_SYSTEM, cardName, appFolder) {
    override fun isFormatted(card: ByteArray): Boolean = isFormattedCard(card)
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
internal data object Ps2SharedCard :
    Ps2SaveData(cardName = PCSX2_FIRST_CARD, appFolder = "ps2_shared"),
    SharedMemoryCard {
    override val batoceraPath = "$BATOCERA_CARD_FOLDER/$PCSX2_FIRST_CARD"

    override val recordName = "ps2_shared.txt"

    override fun ownerOf(game: String): String = SHARED_CARD_OWNER

    override fun inSaveFolder(systemFolder: Folder): Folder {
        if (isAtRoot(systemFolder)) {
            return systemFolder
        }
        return createdFolder(systemFolder, BATOCERA_CARD_FOLDER)
    }

    override fun pathIn(systemFolder: Folder): String {
        if (isAtRoot(systemFolder)) {
            return cardName
        }
        return batoceraPath
    }

    /** Only when the folder of Batocera has no card. */
    private fun isAtRoot(systemFolder: Folder): Boolean {
        val batoceraFolder = systemFolder.subfolder(BATOCERA_CARD_FOLDER, create = false)
        if (batoceraFolder != null && hasCard(batoceraFolder)) {
            return false
        }
        return hasCard(systemFolder)
    }
}

/** The folder [root] is; null when it cannot be reached. */
internal fun folderOf(root: SaveRoot): Folder? =
    when (root) {
        is SaveRoot.AppStorage -> root.folder
        is SaveRoot.Chosen -> root.folder
        SaveRoot.Unavailable -> null
    }
