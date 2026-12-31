package dev.neolao.omniretro.home.bedroom

import dev.neolao.omniretro.library.Game
import java.text.Normalizer

private const val OTHER_INITIAL = "#"

private val DUMP_TAGS = Regex("""(\s*[(\[][^)\]]*[)\]])+\s*$""")

/** [title] without the tags of its dump at the end: "Tetris (World) (Rev 1)" is "Tetris". */
fun plainTitle(title: String): String = title.replace(DUMP_TAGS, "").ifEmpty { title }

/** The title to show for each game of [games], in their order: the plain one, unless two games would then read the same. */
fun shownTitles(games: List<Game>): List<String> {
    val counts = games.groupingBy { plainTitle(it.title) to it.system }.eachCount()
    return games.map { game ->
        val plain = plainTitle(game.title)
        if (counts.getValue(plain to game.system) > 1) game.title else plain
    }
}

/** The letter a game is filed under: its first one without accent, "#" when the title starts with something else. */
fun initialOf(title: String): String {
    val first = Normalizer.normalize(title.trim(), Normalizer.Form.NFD).firstOrNull()
    if (first == null || !first.isLetter()) {
        return OTHER_INITIAL
    }
    return first.uppercase()
}

/** Each letter [games] are filed under, with the place of the first of them. */
fun initialsOf(games: List<Game>): Map<String, Int> {
    val places = linkedMapOf<String, Int>()
    games.forEachIndexed { place, game ->
        val initial = initialOf(game.title)
        if (initial !in places) {
            places[initial] = place
        }
    }
    return places
}
