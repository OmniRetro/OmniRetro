package dev.neolao.omniretro.cover

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class GameLookupsTest {
    private val access = ScreenScraperAccess(ScreenScraperDeveloper("dev", "secret"), ScreenScraperAccount("a", "pw"))
    private val found = ScreenScraperResult.Found(mapOf(GameMedia.Screenshot to "https://x/1.png"))
    private var asked = 0
    private var answer: ScreenScraperResult = found
    private val lookups =
        GameLookups { _, _, _ ->
            asked++
            answer
        }

    private fun lookup(crc: Long = 1) = runBlocking { lookups.lookup(access, "gba", crc) }

    @Test
    fun `asks once for the images of a game`() {
        lookup()

        assertEquals(found, lookup())
        assertEquals(1, asked)
    }

    @Test
    fun `asks again for a game that got no answer`() {
        answer = ScreenScraperResult.NoAnswer
        lookup()
        answer = found

        assertEquals(found, lookup())
        assertEquals(2, asked)
    }

    @Test
    fun `asks for each game`() {
        lookup(1)
        lookup(2)

        assertEquals(2, asked)
    }

    @Test
    fun `forgets the oldest of more than 200 games`() {
        for (crc in 1L..201L) {
            lookup(crc)
        }
        lookup(1)

        assertEquals(202, asked)
    }
}
