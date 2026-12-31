package dev.neolao.omniretro.library

/** What the library opens on: the games played last, the favorites, or the games of one system. */
sealed interface GameGroup {
    val id: String

    data object Recent : GameGroup {
        override val id = "recent"
    }

    data object Favorites : GameGroup {
        override val id = "favorites"
    }

    data class OfSystem(
        val system: String,
    ) : GameGroup {
        override val id = system
    }
}

fun groupOf(id: String): GameGroup =
    when (id) {
        GameGroup.Recent.id -> GameGroup.Recent
        GameGroup.Favorites.id -> GameGroup.Favorites
        else -> GameGroup.OfSystem(id)
    }

/** The groups holding a game with how many: the games played last, the favorites, then the systems by id. */
fun groupCounts(
    games: List<Game>,
    records: GameRecords,
): Map<GameGroup, Int> {
    val counts = LinkedHashMap<GameGroup, Int>()
    for (group in listOf(GameGroup.Recent, GameGroup.Favorites)) {
        val count = gamesOf(group, games, records).size
        if (count > 0) {
            counts[group] = count
        }
    }
    for ((system, count) in systemGameCounts(games)) {
        counts[GameGroup.OfSystem(system)] = count
    }
    return counts
}

/** The games of [group]: the newest first for those played last, else by title. */
fun gamesOf(
    group: GameGroup,
    games: List<Game>,
    records: GameRecords,
): List<Game> =
    when (group) {
        GameGroup.Recent -> recentGames(records.history, games)
        GameGroup.Favorites -> favoriteGames(records.favorites, games)
        is GameGroup.OfSystem -> gamesOfSystem(games, group.system)
    }
