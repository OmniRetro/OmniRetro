package dev.neolao.omniretro.save

import dev.neolao.omniretro.folder.Folder
import java.io.IOException

/**
 * A game of the library: the name its card has, and the serial of its disc, empty when unknown or not used (the Dreamcast saves
 * do not name their disc).
 */
data class MemoryCardGame(
    val saveBaseName: String,
    val title: String,
    val serial: String,
)

/**
 * The card file [card] already has a save [name], with other contents. [gameTitle] is null when its game is not in the
 * library; the dates are in milliseconds since 1970.
 */
data class MemoryCardConflict(
    val card: String,
    val name: String,
    val gameTitle: String?,
    val sourceModified: Long,
    val targetModified: Long,
)

/** The card file [name], left as it is because of [reason], for the log. */
data class UnusableMemoryCard(
    val name: String,
    val reason: String,
)

/**
 * What a copy did. [kept]: saves the player chose not to replace. [setAsideCards]: cards that changed both in the app and in the
 * save folder, whose app version was set aside. [olderVersions]: saves that were not copied because another card had a newer save
 * of the same name with other contents. The other lists name what was left where it was.
 */
data class MemoryCardCopyReport(
    val copied: Int,
    val kept: Int,
    val withoutGame: List<String>,
    val withoutRoom: List<String>,
    val unusableCards: List<UnusableMemoryCard>,
    val setAsideCards: List<String>,
    val olderVersions: List<String>,
)

sealed interface MemoryCardCopyResult {
    /** Nothing was copied: the player first says which of [conflicts] to replace. */
    data class Ask(
        val conflicts: List<MemoryCardConflict>,
    ) : MemoryCardCopyResult

    /** Nothing was copied: the player first says which game each of these saves of the shared card belongs to, or none. */
    data class Owners(
        val saves: List<OwnerProposal>,
    ) : MemoryCardCopyResult

    data class Done(
        val report: MemoryCardCopyReport,
    ) : MemoryCardCopyResult
}

/** The saves to write to the card [layout]: those it has no save of the name of, and those it has with other contents. */
private class CardChanges<S : MemoryCardSave>(
    val layout: MemoryCardSaveData,
    val added: List<S>,
    val differing: Map<MemoryCardConflict, S>,
)

/** What reading the cards found besides their saves. */
private class CardFindings<S : MemoryCardSave> {
    val unusableCards = mutableListOf<UnusableMemoryCard>()
    val olderVersions = mutableListOf<String>()

    /** The card per game each save to copy to the shared card was read from, by its name without extension. */
    val cardOf = mutableMapOf<S, String>()

    /** The bytes of a card the saves come from: a card to create starts as a copy of it, without its saves. */
    var sourceCard: ByteArray? = null
}

/**
 * The cards the app gives the emulators, in [coreSaves], and where their version goes when the save folder has another one. The same
 * object serves the whole copy, questions included: a card set aside before a question is still told in the report.
 */
class AppMemoryCards(
    internal val coreSaves: Folder,
    internal val setAside: Folder,
    internal val saveFolderId: () -> String,
) {
    internal val setAsideCards = mutableSetOf<String>()
}

/**
 * Copies the saves of the memory cards of [systemFolder], those of the PlayStation 2 or of the Dreamcast according to [system],
 * from one way of keeping them to the other (ADR 063): from the shared card to the card of each game, or from every card per game
 * to the shared one. The cards the saves come from are never written, and the one written is first copied to [backups].
 */
class MemoryCardCopy(
    system: String,
    systemFolder: Folder,
    appCards: AppMemoryCards,
    backups: Folder,
    games: List<MemoryCardGame>,
) {
    private val copier = CardCopy(MEMORY_CARD_CONSOLES.getValue(system), systemFolder, appCards, backups, games)

    /**
     * Copies the saves to the cards of the choice [to]. [answers]: for each conflict the player was asked about, whether to replace
     * the save already there; one that is not among them, or whose dates changed since, is asked about before anything is copied.
     * [owners]: for each save of the shared card of the Dreamcast, the card of the game it goes to (its `saveBaseName`), null for
     * none; the saves without an answer are asked about first. Blocking, under the save lock, while no game runs. Throws
     * [IOException] when a folder or a file cannot be read or written; a card that is damaged is reported instead.
     */
    fun copy(
        to: MemoryCardChoice,
        answers: Map<MemoryCardConflict, Boolean>,
        owners: Map<ListedSave, String?>,
    ): MemoryCardCopyResult = copier.copy(to, answers, owners)
}

private class CardCopy<S : MemoryCardSave>(
    private val console: MemoryCardConsole<S>,
    private val systemFolder: Folder,
    private val appCards: AppMemoryCards,
    private val backups: Folder,
    private val games: List<MemoryCardGame>,
) {
    fun copy(
        to: MemoryCardChoice,
        answers: Map<MemoryCardConflict, Boolean>,
        owners: Map<ListedSave, String?>,
    ): MemoryCardCopyResult {
        bringAppCards()
        val findings = CardFindings<S>()
        var withoutGame = emptyList<String>()
        val changes: List<CardChanges<S>>
        when (to) {
            MemoryCardChoice.PER_GAME -> {
                val saves = savesOf(console.shared, findings)
                val unanswered = unansweredOwners(saves, owners)
                if (unanswered.isNotEmpty()) {
                    return MemoryCardCopyResult.Owners(unanswered)
                }
                // A save the player gives to no game is not one whose game is missing.
                withoutGame =
                    saves.filter { it.listed() !in owners && cardsOf(it, owners).isEmpty() }.map { it.label }
                changes =
                    groupByCard(saves, owners).mapNotNull { (card, cardSaves) ->
                        changesOf(console.gameCard(card), cardSaves, findings, card)
                    }
            }
            MemoryCardChoice.SHARED ->
                changes = listOfNotNull(changesOf(console.shared, savesOfGameCards(findings), findings, null))
        }
        val unanswered = changes.flatMap { it.differing.keys } - answers.keys
        if (unanswered.isNotEmpty()) {
            return MemoryCardCopyResult.Ask(unanswered)
        }
        return writeAll(changes, answers, findings, withoutGame)
    }

    private fun writeAll(
        changes: List<CardChanges<S>>,
        answers: Map<MemoryCardConflict, Boolean>,
        findings: CardFindings<S>,
        withoutGame: List<String>,
    ): MemoryCardCopyResult {
        var copied = 0
        var kept = 0
        val withoutRoom = mutableListOf<String>()
        for (change in changes) {
            val replacing = change.differing.filterKeys { answers[it] == true }.values
            val saves = inOrderOfRoom(change.added + replacing)
            val left = write(change.layout, saves, findings.sourceCard)
            kept += change.differing.size - replacing.size
            copied += saves.size - left.size
            withoutRoom += left
        }
        return MemoryCardCopyResult.Done(
            MemoryCardCopyReport(
                copied,
                kept,
                withoutGame,
                withoutRoom,
                findings.unusableCards,
                appCards.setAsideCards.toList(),
                findings.olderVersions,
            ),
        )
    }

    /** Brings to the save folder what a game saved in the card of the app and could not copy there, as its next start would. */
    private fun bringAppCards() {
        for ((owner, layout) in cardsOfApp()) {
            val app = appSaveDataOf(appCards.coreSaves, layout, appCards.saveFolderId)
            appCards.setAsideCards += syncSaveData(owner, app, systemFolder, appCards.setAside, backups).setAsideSaves
        }
    }

    /** The cards the app has, by the name of the game or of the card. */
    private fun cardsOfApp(): Map<String, MemoryCardSaveData> {
        val cards = mutableMapOf<String, MemoryCardSaveData>()
        for (name in gameCardNamesIn(console, console.gameCard("").inCoreSaves(appCards.coreSaves))) {
            cards[name] = console.gameCard(name)
        }
        if (console.shared.cardName in console.shared.inCoreSaves(appCards.coreSaves).names()) {
            cards[console.shared.cardName] = console.shared
        }
        return cards
    }

    private fun gamesOf(save: S): List<MemoryCardGame> = console.gamesOf(save, games)

    /** The cards per game [save] goes to: those of the games its disc made it, or the one the player chose. */
    private fun cardsOf(
        save: S,
        owners: Map<ListedSave, String?>,
    ): List<String> {
        if (console.savesNameTheirGame) {
            return gamesOf(save).map { it.saveBaseName }.distinct()
        }
        return listOfNotNull(owners[save.listed()])
    }

    /** The saves the player has not said the game of, with the game each probably belongs to; none when there is no game to choose. */
    private fun unansweredOwners(
        saves: List<S>,
        owners: Map<ListedSave, String?>,
    ): List<OwnerProposal> {
        if (console.savesNameTheirGame || games.isEmpty()) {
            return emptyList()
        }
        val gameNames = games.map { it.saveBaseName }.toSet()
        val savedNames =
            gameCardNamesIn(
                console,
                systemFolder,
            ).filter { it in gameNames }.associateWith { savedNamesOn(it) }
        return saves
            .map { it.listed() }
            .filter { it !in owners }
            .map { OwnerProposal(it, proposedGame(it, games, savedNames)) }
    }

    /** The names of the saves of the card of a game; none when it has no card or an unusable one. */
    private fun savedNamesOn(saveBaseName: String): Set<String> {
        val file = cardFile(console.gameCard(saveBaseName))
        if (file == null) {
            return emptySet()
        }
        try {
            return console
                .image(file)
                .saves()
                .map { it.name }
                .toSet()
        } catch (e: MemoryCardDamagedException) {
            return emptySet()
        }
    }

    /** The saves of each card per game, by its name without extension; two copies of a game in the library have one card each. */
    private fun groupByCard(
        saves: List<S>,
        owners: Map<ListedSave, String?>,
    ): Map<String, List<S>> {
        val byCard = sortedMapOf<String, MutableList<S>>()
        for (save in saves) {
            for (card in cardsOf(save, owners)) {
                byCard.getOrPut(card) { mutableListOf() }.add(save)
            }
        }
        return byCard
    }

    /**
     * One save per name: the one of the card of its own game, else the newest. The newest one is also the one a card holding other
     * contents of the same name is told apart from, when the saves do not name their game.
     */
    private fun savesOfGameCards(findings: CardFindings<S>): List<S> {
        val chosen = mutableMapOf<String, S>()
        val others = mutableListOf<S>()
        for (card in gameCardNamesIn(console, systemFolder)) {
            val saves = savesOf(console.gameCard(card), findings)
            val (own, foreign) = saves.partition { save -> gamesOf(save).any { it.saveBaseName == card } }
            for (save in saves) {
                findings.cardOf[save] = card
            }
            others += foreign
            for (save in own) {
                val known = chosen[save.name]
                if (known == null || save.modified > known.modified) {
                    chosen[save.name] = save
                }
            }
        }
        for (save in others.sortedByDescending { it.modified }) {
            val known = chosen[save.name]
            if (known == null) {
                chosen[save.name] = save
            } else if (!console.savesNameTheirGame && !known.hasSameFilesAs(save)) {
                findings.olderVersions.add(save.label)
            }
        }
        return chosen.values.sortedBy { it.name }
    }

    /** The saves of the card [layout] to copy, none when there is no card or when it is unusable. */
    private fun savesOf(
        layout: MemoryCardSaveData,
        findings: CardFindings<S>,
    ): List<S> {
        val file = cardFile(layout)
        if (file == null) {
            return emptyList()
        }
        try {
            val saves = console.image(file).saves()
            findings.sourceCard = file
            return saves
        } catch (e: MemoryCardDamagedException) {
            findings.unusableCards.add(UnusableMemoryCard(layout.cardName, e.message.orEmpty()))
            return emptyList()
        }
    }

    /** What [saves] change on the card [layout], of the game whose card is [assignedCard] if the saves go to one; null when it is unusable. */
    private fun changesOf(
        layout: MemoryCardSaveData,
        saves: List<S>,
        findings: CardFindings<S>,
        assignedCard: String?,
    ): CardChanges<S>? {
        val present: Map<String, S>
        try {
            present = cardFile(layout)?.let { console.image(it).saves() }.orEmpty().associateBy { it.name }
        } catch (e: MemoryCardDamagedException) {
            findings.unusableCards.add(UnusableMemoryCard(layout.cardName, e.message.orEmpty()))
            return null
        }
        val differing = mutableMapOf<MemoryCardConflict, S>()
        for (save in saves) {
            val current = present[save.name]
            if (current != null && !current.hasSameFilesAs(save)) {
                val title = titleOf(save, assignedCard, findings)
                differing[MemoryCardConflict(layout.cardName, save.label, title, save.modified, current.modified)] =
                    save
            }
        }
        return CardChanges(layout, saves.filter { it.name !in present }, differing)
    }

    /** The title of the game of [save]: the one its disc made it, else the one of the card it goes to or comes from. */
    private fun titleOf(
        save: S,
        assignedCard: String?,
        findings: CardFindings<S>,
    ): String? {
        val named = gamesOf(save).firstOrNull()
        if (named != null || console.savesNameTheirGame) {
            return named?.title
        }
        val card = assignedCard ?: findings.cardOf[save]
        return games.firstOrNull { it.saveBaseName == card }?.title
    }

    /** The newest saves first when they do not name their game: those that find no room are the oldest. */
    private fun inOrderOfRoom(saves: List<S>): List<S> {
        if (console.savesNameTheirGame) {
            return saves
        }
        return saves.sortedByDescending { it.modified }
    }

    /** Writes [saves] to the card [layout], made from [sourceCard] when there is none; the names of those it had no room for. */
    private fun write(
        layout: MemoryCardSaveData,
        saves: List<S>,
        sourceCard: ByteArray?,
    ): List<String> {
        if (saves.isEmpty()) {
            return emptyList()
        }
        val current = cardFile(layout)
        val image: MemoryCardImage<S>
        if (current != null) {
            image = console.image(current)
        } else {
            image = console.image(checkNotNull(sourceCard) { "Saves without a card they come from" })
            image.clear()
        }
        val left = saves.filterNot { image.put(it) }.map { it.label }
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
        layout: MemoryCardSaveData,
        card: ByteArray,
    ) {
        val name = saveFileName(layout.cardName.removeSuffix(console.cardSuffix), console.system)
        val archive = packSaveData(mapOf(layout.cardName to mapOf(layout.cardName to card)))
        if (!keepPreviousSave(backups, name, archive, System.currentTimeMillis())) {
            throw IOException("Cannot back up the memory card ${layout.cardName}")
        }
    }

    /** The bytes of the card [layout]; null when there is none, or one no game formatted yet. */
    private fun cardFile(layout: MemoryCardSaveData): ByteArray? {
        val file = layout.read(layout.inSaveFolder(systemFolder), layout.cardName)?.get(layout.cardName)
        if (file == null || console.isBlank(file)) {
            return null
        }
        return file
    }
}
