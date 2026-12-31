package dev.neolao.omniretro.library

import dev.neolao.omniretro.rom.KNOWN_SYSTEMS
import org.junit.Assert.assertEquals
import org.junit.Test

class GameGroupTest {
    private val zelda = game("Zelda", "gba", 1)
    private val alpha = game("Alpha", "gba", 2)
    private val sonic = game("Sonic", "md", 3)
    private val games = listOf(zelda, sonic, alpha)

    private fun game(
        title: String,
        system: String,
        crc: Long,
    ) = Game(title, "roms", title, title, system, crc)

    private fun records(
        favorites: Set<GameKey> = emptySet(),
        history: List<GameKey> = emptyList(),
    ) = GameRecords(favorites = favorites, history = history)

    @Test
    fun `lists the games played last and the favorites before the systems`() {
        val counts = groupCounts(games, records(setOf(sonic.key), listOf(sonic.key, zelda.key)))

        assertEquals(
            listOf(
                GameGroup.Recent to 2,
                GameGroup.Favorites to 1,
                GameGroup.OfSystem("gba") to 2,
                GameGroup.OfSystem("md") to 1,
            ),
            counts.toList(),
        )
    }

    @Test
    fun `leaves out a group without a game`() {
        val gone = GameKey("gba", 99)

        assertEquals(
            setOf(GameGroup.OfSystem("gba"), GameGroup.OfSystem("md")),
            groupCounts(games, records(setOf(gone), listOf(gone))).keys,
        )
        assertEquals(emptyMap<GameGroup, Int>(), groupCounts(emptyList(), records(setOf(gone))))
    }

    @Test
    fun `orders each group its own way`() {
        val records = records(setOf(zelda.key, alpha.key), listOf(zelda.key, sonic.key))

        assertEquals(listOf(zelda, sonic), gamesOf(GameGroup.Recent, games, records))
        assertEquals(listOf(alpha, zelda), gamesOf(GameGroup.Favorites, games, records))
        assertEquals(listOf(alpha, zelda), gamesOf(GameGroup.OfSystem("gba"), games, records))
    }

    @Test
    fun `a group is found again by its id, which no system shares`() {
        for (group in listOf(GameGroup.Recent, GameGroup.Favorites) + KNOWN_SYSTEMS.map { GameGroup.OfSystem(it) }) {
            assertEquals(group, groupOf(group.id))
        }
    }
}
