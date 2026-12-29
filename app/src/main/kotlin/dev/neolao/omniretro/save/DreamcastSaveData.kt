package dev.neolao.omniretro.save

import dev.neolao.omniretro.folder.Folder
import dev.neolao.omniretro.rom.DREAMCAST_SYSTEM

/** The first card of the first controller of Flycast, the one its games save on, by the name it gives it. */
private const val FIRST_CARD_BASE_NAME = "vmu_save_A1"
internal const val FLYCAST_FIRST_CARD = "$FIRST_CARD_BASE_NAME.bin"

internal const val DREAMCAST_GAME_CARD_SUFFIX = ".A1.bin"

/** Where Batocera keeps the cards of Flycast, in the save folder of the system. */
private const val BATOCERA_CARD_FOLDER = "flycast"

internal fun dreamcastSaveDataOf(
    saveBaseName: String,
    card: MemoryCardChoice,
): DreamcastSaveData =
    when (card) {
        MemoryCardChoice.PER_GAME -> DreamcastGameCard(saveBaseName)
        MemoryCardChoice.SHARED -> DreamcastSharedCard
    }

/** The card (VMU) of the first controller. Those of the others stay in the app, shared by every game (ADR 064). */
internal sealed class DreamcastSaveData(
    cardName: String,
    appFolder: String,
) : MemoryCardSaveData(DREAMCAST_SYSTEM, cardName, appFolder) {
    override fun isFormatted(card: ByteArray): Boolean = isFormattedVmuCard(card)
}

/** The card of the game whose saves are named [saveBaseName], named after it, in the save folder of the system. */
internal data class DreamcastGameCard(
    val saveBaseName: String,
) : DreamcastSaveData(cardName = saveBaseName + DREAMCAST_GAME_CARD_SUFFIX, appFolder = DREAMCAST_SYSTEM) {
    override val recordName = "dreamcast-$saveBaseName.txt"

    override fun inSaveFolder(systemFolder: Folder): Folder = systemFolder
}

/** The one card of every game, where Batocera has it. In the app it is kept apart from the cards of the games. */
internal data object DreamcastSharedCard :
    DreamcastSaveData(cardName = FLYCAST_FIRST_CARD, appFolder = "dreamcast_shared"),
    SharedMemoryCard {
    override val batoceraPath = "$BATOCERA_CARD_FOLDER/$FLYCAST_FIRST_CARD"

    override val recordName = "dreamcast_shared.txt"

    override fun ownerOf(game: String): String = FIRST_CARD_BASE_NAME

    override fun inSaveFolder(systemFolder: Folder): Folder = createdFolder(systemFolder, BATOCERA_CARD_FOLDER)

    override fun pathIn(systemFolder: Folder): String {
        systemFolder.subfolder(BATOCERA_CARD_FOLDER, create = false)?.let { hasCard(it) }
        return batoceraPath
    }
}
