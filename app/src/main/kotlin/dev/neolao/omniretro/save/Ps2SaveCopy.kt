package dev.neolao.omniretro.save

import dev.neolao.omniretro.folder.CONFLICT_MARK
import dev.neolao.omniretro.folder.Folder
import dev.neolao.omniretro.folder.SCRATCH_PREFIX
import dev.neolao.omniretro.rom.PS2_SYSTEM
import java.io.IOException

private const val ERASED = 0xFF.toByte()

/** The cards PCSX2 names itself, `Mcd001.ps2` and `Mcd002.ps2` by default: not the card of one game. */
private val PCSX2_CARD = Regex("""^Mcd\d{3}\.ps2$""")

/** A PlayStation 2 game of the library: the name its card has, and the serial of its disc, empty when unknown. */
data class Ps2CardGame(
    val saveBaseName: String,
    val title: String,
    val serial: String,
)

/**
 * The card file [card] already has a save [name], with other contents. [gameTitle] is null when its game is not in the
 * library; the dates are in milliseconds since 1970.
 */
data class Ps2SaveConflict(
    val card: String,
    val name: String,
    val gameTitle: String?,
    val sourceModified: Long,
    val targetModified: Long,
)

/** The card file [name], left as it is because of [reason], for the log. */
data class Ps2UnusableCard(
    val name: String,
    val reason: String,
)

/**
 * What a copy did. [kept]: saves the player chose not to replace. [setAsideCards]: cards that changed both in the app and in the
 * save folder, whose app version was set aside. The other lists name what was left where it was.
 */
data class Ps2CopyReport(
    val copied: Int,
    val kept: Int,
    val withoutGame: List<String>,
    val withoutRoom: List<String>,
    val unusableCards: List<Ps2UnusableCard>,
    val setAsideCards: List<String>,
)

sealed interface Ps2CopyResult {
    /** Nothing was copied: the player first says which of [conflicts] to replace. */
    data class Ask(
        val conflicts: List<Ps2SaveConflict>,
    ) : Ps2CopyResult

    data class Done(
        val report: Ps2CopyReport,
    ) : Ps2CopyResult
}

/** The saves to write to the card [layout]: those it has no save of the name of, and those it has with other contents. */
private class CardChanges(
    val layout: Ps2SaveData,
    val added: List<Ps2CardSave>,
    val differing: Map<Ps2SaveConflict, Ps2CardSave>,
)

/** What reading the cards found besides their saves. */
private class CardFindings {
    val unusableCards = mutableListOf<Ps2UnusableCard>()

    /** The bytes of a card the saves come from: a card to create starts as a copy of it, without its saves. */
    var sourceCard: ByteArray? = null
}

/** The cards the app gives the emulators, in [coreSaves], and where their version goes when the save folder has another one. */
class Ps2AppCards(
    internal val coreSaves: Folder,
    internal val setAside: Folder,
    internal val saveFolderId: () -> String,
)

/**
 * Copies the saves of the PlayStation 2 cards of [systemFolder] from one way of keeping them to the other (ADR 063): from the
 * shared card to the card of the game whose disc made each save, or from every card per game to the shared one. The cards the
 * saves come from are never written, and the one written is first copied to [backups].
 */
class Ps2SaveCopy(
    private val systemFolder: Folder,
    private val appCards: Ps2AppCards,
    private val backups: Folder,
    private val games: List<Ps2CardGame>,
) {
    /**
     * Copies the saves to the cards of the choice [to]. [answers]: for each conflict the player was asked about, whether to replace
     * the save already there; one that is not among them, or whose dates changed since, is asked about before anything is copied.
     * Blocking, under the save lock, while no game runs. Throws [IOException] when a folder or a file cannot be read or written; a
     * card that is damaged is reported instead.
     */
    fun copy(
        to: MemoryCardChoice,
        answers: Map<Ps2SaveConflict, Boolean>,
    ): Ps2CopyResult {
        val setAsideCards = bringAppCards()
        val findings = CardFindings()
        var withoutGame = emptyList<Ps2CardSave>()
        val changes: List<CardChanges>
        when (to) {
            MemoryCardChoice.PER_GAME -> {
                val (own, others) = savesOf(Ps2SharedCard, findings).partition { gamesOf(it).isNotEmpty() }
                withoutGame = others
                changes = groupByCard(own).mapNotNull { (card, saves) -> changesOf(Ps2GameCard(card), saves, findings) }
            }
            MemoryCardChoice.SHARED ->
                changes = listOfNotNull(changesOf(Ps2SharedCard, savesOfGameCards(findings), findings))
        }
        val unanswered = changes.flatMap { it.differing.keys } - answers.keys
        if (unanswered.isNotEmpty()) {
            return Ps2CopyResult.Ask(unanswered)
        }
        var copied = 0
        var kept = 0
        val withoutRoom = mutableListOf<String>()
        for (change in changes) {
            val replacing = change.differing.filterKeys { answers[it] == true }.values
            val saves = change.added + replacing
            val left = write(change.layout, saves, findings.sourceCard)
            kept += change.differing.size - replacing.size
            copied += saves.size - left.size
            withoutRoom += left
        }
        val names = withoutGame.map { it.name }
        return Ps2CopyResult.Done(
            Ps2CopyReport(copied, kept, names, withoutRoom, findings.unusableCards, setAsideCards),
        )
    }

    /**
     * Brings to the save folder what a game saved in the card of the app and could not copy there, as its next start would; the
     * cards whose app version was set aside.
     */
    private fun bringAppCards(): List<String> {
        val setAsideCards = mutableListOf<String>()
        for ((owner, layout) in cardsOfApp()) {
            val app = appSaveDataOf(appCards.coreSaves, layout, appCards.saveFolderId)
            setAsideCards += syncSaveData(owner, app, systemFolder, appCards.setAside, backups).setAsideSaves
        }
        return setAsideCards
    }

    /** The cards the app has, by the name of the game or of the card. */
    private fun cardsOfApp(): Map<String, Ps2SaveData> {
        val cards = mutableMapOf<String, Ps2SaveData>()
        for (name in ps2GameCardNamesIn(Ps2GameCard("").inCoreSaves(appCards.coreSaves))) {
            cards[name] = Ps2GameCard(name)
        }
        if (PCSX2_FIRST_CARD in Ps2SharedCard.inCoreSaves(appCards.coreSaves).names()) {
            cards[PCSX2_FIRST_CARD] = Ps2SharedCard
        }
        return cards
    }

    private fun gamesOf(save: Ps2CardSave): List<Ps2CardGame> = games.filter { it.serial == save.serial }

    /** The saves of each card per game, by its name without extension; two copies of a game in the library have one card each. */
    private fun groupByCard(saves: List<Ps2CardSave>): Map<String, List<Ps2CardSave>> {
        val byCard = sortedMapOf<String, MutableList<Ps2CardSave>>()
        for (save in saves) {
            for (card in gamesOf(save).map { it.saveBaseName }.distinct()) {
                byCard.getOrPut(card) { mutableListOf() }.add(save)
            }
        }
        return byCard
    }

    /** One save per name: the one of the card of its own game, else the newest. */
    private fun savesOfGameCards(findings: CardFindings): List<Ps2CardSave> {
        val ownFirst = mutableMapOf<String, Ps2CardSave>()
        val others = mutableListOf<Ps2CardSave>()
        for (card in ps2GameCardNamesIn(systemFolder)) {
            val (own, foreign) =
                savesOf(Ps2GameCard(card), findings).partition { save ->
                    gamesOf(save).any { it.saveBaseName == card }
                }
            others += foreign
            for (save in own) {
                val known = ownFirst[save.name]
                if (known == null || save.modified > known.modified) {
                    ownFirst[save.name] = save
                }
            }
        }
        for (save in others.sortedByDescending { it.modified }) {
            ownFirst.putIfMissing(save)
        }
        return ownFirst.values.sortedBy { it.name }
    }

    private fun MutableMap<String, Ps2CardSave>.putIfMissing(save: Ps2CardSave) {
        if (save.name !in this) {
            this[save.name] = save
        }
    }

    /** The saves of the card [layout] to copy, none when there is no card or when it is unusable. */
    private fun savesOf(
        layout: Ps2SaveData,
        findings: CardFindings,
    ): List<Ps2CardSave> {
        val file = cardFile(layout)
        if (file == null) {
            return emptyList()
        }
        try {
            val saves = Ps2CardImage(file).saves()
            findings.sourceCard = file
            return saves
        } catch (e: Ps2CardDamagedException) {
            findings.unusableCards.add(Ps2UnusableCard(layout.cardName, e.message.orEmpty()))
            return emptyList()
        }
    }

    /** What [saves] change on the card [layout]; null when it is unusable. */
    private fun changesOf(
        layout: Ps2SaveData,
        saves: List<Ps2CardSave>,
        findings: CardFindings,
    ): CardChanges? {
        val present: Map<String, Ps2CardSave>
        try {
            present = cardFile(layout)?.let { Ps2CardImage(it).saves() }.orEmpty().associateBy { it.name }
        } catch (e: Ps2CardDamagedException) {
            findings.unusableCards.add(Ps2UnusableCard(layout.cardName, e.message.orEmpty()))
            return null
        }
        val differing = mutableMapOf<Ps2SaveConflict, Ps2CardSave>()
        for (save in saves) {
            val current = present[save.name]
            if (current != null && !current.hasSameFilesAs(save)) {
                val title = gamesOf(save).firstOrNull()?.title
                differing[Ps2SaveConflict(layout.cardName, save.name, title, save.modified, current.modified)] = save
            }
        }
        return CardChanges(layout, saves.filter { it.name !in present }, differing)
    }

    /** Writes [saves] to the card [layout], made from [sourceCard] when there is none; the names of those it had no room for. */
    private fun write(
        layout: Ps2SaveData,
        saves: List<Ps2CardSave>,
        sourceCard: ByteArray?,
    ): List<String> {
        if (saves.isEmpty()) {
            return emptyList()
        }
        val current = cardFile(layout)
        val image: Ps2CardImage
        if (current != null) {
            image = Ps2CardImage(current)
        } else {
            image = Ps2CardImage(checkNotNull(sourceCard) { "Saves without a card they come from" })
            image.clear()
        }
        val left = saves.filterNot { image.put(it) }.map { it.name }
        if (left.size == saves.size) {
            return left
        }
        if (current != null) {
            backUp(layout, current)
        }
        layout.write(layout.inSaveFolder(systemFolder), layout.cardName, mapOf(layout.cardName to image.toBytes()))
        return left
    }

    private fun backUp(
        layout: Ps2SaveData,
        card: ByteArray,
    ) {
        val name = saveFileName(layout.cardName.removeSuffix(CARD_EXTENSION), PS2_SYSTEM)
        val archive = packSaveData(mapOf(layout.cardName to mapOf(layout.cardName to card)))
        if (!keepPreviousSave(backups, name, archive, System.currentTimeMillis())) {
            throw IOException("Cannot back up the memory card ${layout.cardName}")
        }
    }

    /** The bytes of the card [layout]; null when there is none, or one no game formatted yet, which is all erased. */
    private fun cardFile(layout: Ps2SaveData): ByteArray? {
        val file = layout.read(layout.inSaveFolder(systemFolder), layout.cardName)?.get(layout.cardName)
        if (file == null || file.all { it == ERASED }) {
            return null
        }
        return file
    }
}

/** The names, without extension, of the cards per game of [folder]: every `.ps2` file but the cards of PCSX2 and the copies of a conflict. */
internal fun ps2GameCardNamesIn(folder: Folder): List<String> =
    folder
        .names()
        .filter { it.endsWith(CARD_EXTENSION) && !PCSX2_CARD.matches(it) }
        .filter { !it.startsWith(SCRATCH_PREFIX) && !it.contains(CONFLICT_MARK) }
        .map { it.removeSuffix(CARD_EXTENSION) }
        .sorted()
