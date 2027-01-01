package dev.neolao.omniretro.home.staging

import dev.neolao.omniretro.library.Game
import org.junit.Assert.assertEquals
import org.junit.Test

class GameTitlesTest {
    private fun games(vararg titles: String): List<Game> = titles.map { Game(it, "roms", it, it, "gb", 0L) }

    @Test
    fun `files a game under its first letter, without accent`() {
        assertEquals("Z", initialOf("Zelda"))
        assertEquals("E", initialOf("Élite"))
        assertEquals("T", initialOf("tetris"))
    }

    @Test
    fun `files a title that starts with no letter, or is empty, under #`() {
        assertEquals("#", initialOf("1942"))
        assertEquals("#", initialOf(""))
    }

    @Test
    fun `gives the place of the first game of each letter`() {
        val places = initialsOf(games("1942", "Adjustris", "Alien", "Zelda"))

        assertEquals(mapOf("#" to 0, "A" to 1, "Z" to 3), places)
    }

    @Test
    fun `has no letter without a game`() = assertEquals(emptyMap<String, Int>(), initialsOf(emptyList()))

    @Test
    fun `a title loses the tags of its dump, not its own words`() {
        assertEquals("Tetris", plainTitle("Tetris (World) (Rev 1)"))
        assertEquals("Homebrew", plainTitle("Homebrew [b1]"))
        assertEquals("Game (Demo) Two", plainTitle("Game (Demo) Two"))
        assertEquals("(World)", plainTitle("(World)"))
    }

    @Test
    fun `two versions of a game keep the tags that tell them apart`() {
        val titles = shownTitles(games("Tetris (World)", "Zelda (Europe)", "Zelda (USA)"))

        assertEquals(listOf("Tetris", "Zelda (Europe)", "Zelda (USA)"), titles)
    }
}
