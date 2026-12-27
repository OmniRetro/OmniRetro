package dev.neolao.omniretro.save

/** Which memory card the games of a console play with: one each, or one for all (ADR 062, 064). */
enum class MemoryCardChoice(
    val id: String,
) {
    PER_GAME("per_game"),
    SHARED("shared"),
}

/** The card whose id is [storedId], one per game by default. */
fun memoryCardChoiceOf(storedId: String?): MemoryCardChoice =
    MemoryCardChoice.entries.firstOrNull { it.id == storedId } ?: MemoryCardChoice.PER_GAME

/** The setting that holds the choice of [system]. */
fun memoryCardKeyOf(system: String): String = system + "_memory_card"

/** The card all the games of [system], one of [MEMORY_CARD_SYSTEMS], share. */
private fun sharedCardOf(system: String): SharedMemoryCard {
    val layout = saveDataLayoutOf(system, saveBaseName = "", MemoryCardChoice.SHARED)
    require(layout is SharedMemoryCard) { "$system has no shared memory card" }
    return layout
}

fun sharedCardName(system: String): String = sharedCardOf(system).cardName

/**
 * The path of the card all the games of [system] share in the save folder [root], where it is or where the first game will create
 * it; null when the folder cannot be reached. Creates nothing. Throws [java.io.IOException] when a folder cannot be read or has the name of the card.
 */
fun sharedCardPath(
    system: String,
    root: SaveRoot,
): String? {
    val saves = folderOf(root)
    if (saves == null) {
        return null
    }
    val card = sharedCardOf(system)
    val systemFolder = saves.subfolder(system, create = false)
    if (systemFolder == null) {
        return "$system/${card.batoceraPath}"
    }
    return "$system/${card.pathIn(systemFolder)}"
}
