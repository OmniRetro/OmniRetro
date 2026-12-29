package dev.neolao.omniretro.save

import java.text.Normalizer

private const val MIN_LETTERS = 3
private val SKIPPED_WORDS = setOf("the", "of", "and", "a")
private val PARENTHESISED = Regex("""\([^)]*\)""")
private val MARKS = Regex("""\p{M}+""")
private val SPACES = Regex("""\s+""")

/** A save of the shared card the player gives a game to; [modified] in milliseconds since 1970. */
data class ListedSave(
    val name: String,
    val description: String,
    val modified: Long,
) {
    val label: String
        get() = saveLabelOf(name, description)
}

/** A [save] to give to a game, with the card [proposedGame] (its `saveBaseName`) the app suggests; null when it has no clue. */
data class OwnerProposal(
    val save: ListedSave,
    val proposedGame: String?,
)

internal fun MemoryCardSave.listed(): ListedSave = ListedSave(name, description, modified)

/**
 * The game a Dreamcast save most likely belongs to: the only one whose card is in [savedNames] (the names of the saves of each
 * card, by `saveBaseName`) with a save of that name, else the one whose title resembles the description. Null when there is no clue
 * or when several games tie.
 */
internal fun proposedGame(
    save: ListedSave,
    games: List<MemoryCardGame>,
    savedNames: Map<String, Set<String>>,
): String? {
    val holders = savedNames.filterValues { save.name in it }.keys
    if (holders.isNotEmpty()) {
        return holders.singleOrNull()
    }
    return gameResembling(save.description, games)
}

/** The game with the most letters in its title (without what is in parentheses) found in [description]. */
private fun gameResembling(
    description: String,
    games: List<MemoryCardGame>,
): String? {
    val text = normalised(description)
    val scored = mutableListOf<Pair<String, Int>>()
    for (game in games) {
        val words = wordsOf(game.title)
        val total = words.sumOf { it.length }
        if (total >= MIN_LETTERS && words.all { it in text }) {
            scored.add(game.saveBaseName to total)
        }
    }
    val best = scored.maxOfOrNull { it.second }
    return scored
        .filter { it.second == best }
        .map { it.first }
        .distinct()
        .singleOrNull()
}

private fun wordsOf(title: String): List<String> =
    title
        .replace(PARENTHESISED, " ")
        .split(SPACES)
        .map { normalised(it) }
        .filter { it.isNotEmpty() && it !in SKIPPED_WORDS }

/** Lower case, without accents, letters and digits only. */
private fun normalised(text: String): String =
    Normalizer
        .normalize(text, Normalizer.Form.NFD)
        .replace(MARKS, "")
        .lowercase()
        .filter { it.isLetterOrDigit() }
