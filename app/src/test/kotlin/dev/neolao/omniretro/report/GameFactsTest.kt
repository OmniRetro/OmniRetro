package dev.neolao.omniretro.report

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GameFactsTest {
    private val facts =
        GameFacts(
            launchId = "L1",
            launchedAtMillis = 1_700_000_000_000,
            engineName = "mGBA",
            engineVersion = "0.11",
            libraryFile = "libmgba_libretro_android.so",
            graphicsApiUsed = "OpenGL ES",
            graphicsApiChosen = "Vulkan",
            picture = "Filter: sharp",
            rewindOn = true,
            refreshRateHz = 60f,
            announcedFramesPerSecond = 59.7,
            options = listOf(ChangedOption("Resolution", "res", "2x"), ChangedOption("Tab\tName", "k", "v\nw")),
        )

    @Test
    fun `reads back what was written`() {
        val back = parseFacts(factsText(facts), "L1")!!
        assertEquals(
            facts.copy(
                options = listOf(ChangedOption("Resolution", "res", "2x"), ChangedOption("Tab Name", "k", "v w")),
            ),
            back,
        )
    }

    @Test
    fun `keeps unknown facts unknown`() {
        val minimal = GameFacts(launchId = "L1", launchedAtMillis = 5)
        assertEquals(minimal, parseFacts(factsText(minimal), "L1"))
    }

    @Test
    fun `ignores the facts of another launch`() {
        assertNull(parseFacts(factsText(facts), "L2"))
    }

    @Test
    fun `ignores unreadable facts`() {
        assertNull(parseFacts("", "L1"))
        assertNull(parseFacts("launch_id=L1\nlaunched_at=notanumber\n", "L1"))
    }
}
