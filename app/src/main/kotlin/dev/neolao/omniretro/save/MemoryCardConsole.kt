package dev.neolao.omniretro.save

import dev.neolao.omniretro.folder.CONFLICT_MARK
import dev.neolao.omniretro.folder.Folder
import dev.neolao.omniretro.folder.SCRATCH_PREFIX
import dev.neolao.omniretro.rom.DREAMCAST_SYSTEM
import dev.neolao.omniretro.rom.PS2_SYSTEM

private const val ERASED = 0xFF.toByte()

/** The cards PCSX2 names itself, `Mcd001.ps2` and `Mcd002.ps2` by default: not the card of one game. */
private val PCSX2_CARD = Regex("""^Mcd\d{3}\.ps2$""")

/** What differs from one console to the other in copying the saves of its memory cards. */
internal interface MemoryCardConsole<S : MemoryCardSave> {
    val system: String
    val shared: MemoryCardSaveData

    /** The end of the name of the file of the card of a game. */
    val cardSuffix: String

    /** Whether a save says which game made it: a PlayStation 2 one does, by the serial of the disc, a Dreamcast one does not. */
    val savesNameTheirGame: Boolean

    fun gameCard(saveBaseName: String): MemoryCardSaveData

    /** Whether the file [fileName] is the card of a game, not a card of the emulator itself. */
    fun isGameCard(fileName: String): Boolean

    fun image(bytes: ByteArray): MemoryCardImage<S>

    /** Whether [file] is a card nothing ever wrote on, which the first game that uses it formats. */
    fun isBlank(file: ByteArray): Boolean

    /** The games of [games] a save belongs to; none for a console whose saves do not name their game. */
    fun gamesOf(
        save: S,
        games: List<MemoryCardGame>,
    ): List<MemoryCardGame>
}

internal object Ps2MemoryCards : MemoryCardConsole<Ps2CardSave> {
    override val system = PS2_SYSTEM
    override val shared = Ps2SharedCard
    override val cardSuffix = CARD_EXTENSION
    override val savesNameTheirGame = true

    override fun gameCard(saveBaseName: String): MemoryCardSaveData = Ps2GameCard(saveBaseName)

    override fun isGameCard(fileName: String): Boolean =
        fileName.endsWith(CARD_EXTENSION) && !PCSX2_CARD.matches(fileName)

    override fun image(bytes: ByteArray): MemoryCardImage<Ps2CardSave> = Ps2CardImage(bytes)

    override fun isBlank(file: ByteArray): Boolean = file.all { it == ERASED }

    override fun gamesOf(
        save: Ps2CardSave,
        games: List<MemoryCardGame>,
    ): List<MemoryCardGame> = games.filter { it.serial == save.serial }
}

internal object DreamcastMemoryCards : MemoryCardConsole<VmuSave> {
    override val system = DREAMCAST_SYSTEM
    override val shared = DreamcastSharedCard
    override val cardSuffix = DREAMCAST_GAME_CARD_SUFFIX
    override val savesNameTheirGame = false

    override fun gameCard(saveBaseName: String): MemoryCardSaveData = DreamcastGameCard(saveBaseName)

    override fun isGameCard(fileName: String): Boolean = fileName.endsWith(DREAMCAST_GAME_CARD_SUFFIX)

    override fun image(bytes: ByteArray): MemoryCardImage<VmuSave> = VmuCardImage(bytes)

    // Flycast formats a card of zeros itself.
    override fun isBlank(file: ByteArray): Boolean = file.all { it == ERASED } || file.all { it.toInt() == 0 }

    override fun gamesOf(
        save: VmuSave,
        games: List<MemoryCardGame>,
    ): List<MemoryCardGame> = emptyList()
}

/** The consoles whose games play with one memory card file, by the id of their system. */
internal val MEMORY_CARD_CONSOLES: Map<String, MemoryCardConsole<*>> =
    listOf(Ps2MemoryCards, DreamcastMemoryCards).associateBy { it.system }

/** The names, without extension, of the cards per game of [folder]: not the cards of the emulator, scratch files and copies of a conflict. */
internal fun gameCardNamesIn(
    console: MemoryCardConsole<*>,
    folder: Folder,
): List<String> =
    folder
        .names()
        .filter { console.isGameCard(it) }
        .filter { !it.startsWith(SCRATCH_PREFIX) && !it.contains(CONFLICT_MARK) }
        .map { it.removeSuffix(console.cardSuffix) }
        .sorted()
