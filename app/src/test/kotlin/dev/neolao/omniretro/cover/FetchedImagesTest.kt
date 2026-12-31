package dev.neolao.omniretro.cover

import dev.neolao.omniretro.library.GameKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FetchedImagesTest {
    @get:Rule
    val folder = TemporaryFolder()
    private val scope = CoroutineScope(Dispatchers.Default)
    private val access = ScreenScraperAccess(ScreenScraperDeveloper("dev", "secret"), ScreenScraperAccount("a", "pw"))
    private val key = GameKey("gba", 1)
    private val memory by lazy { LookupMemory(File(folder.root, "lookups.tsv"), { 1_000_000_000_000L }) }
    private var asked = 0
    private var shown = GameMedia.entries.toSet()
    private var answer: ScreenScraperResult =
        ScreenScraperResult.Found(mapOf(GameMedia.Screenshot to "https://x/ss.png"))
    private val images by lazy {
        val lookups =
            GameLookups { _, _, _ ->
                asked++
                answer
            }
        FetchedImages(
            folder.root,
            scope,
            { media -> access.takeIf { media in shown } },
            { _, _ -> false },
            lookups::lookup,
            { _, address -> ImageResult.Image(address.toByteArray()) },
            RequestGate {},
            memory,
        )
    }

    @After
    fun stop() = scope.cancel()

    private fun await(image: GameMedia): String =
        runBlocking {
            withTimeout(5_000) {
                val kept =
                    images
                        .kept(image)
                        .byGame
                        .first { key in it }
                        .getValue(key)
                kept.file.readText()
            }
        }

    @Test
    fun `keeps each kind of image apart, from one question`() {
        answer =
            ScreenScraperResult.Found(
                mapOf(GameMedia.Cover to "https://x/front.png", GameMedia.Screenshot to "https://x/ss.png"),
            )
        images.request(GameMedia.Cover, key)
        assertEquals("https://x/front.png", await(GameMedia.Cover))
        images.request(GameMedia.Screenshot, key)
        assertEquals("https://x/ss.png", await(GameMedia.Screenshot))

        assertEquals(1, asked)
        assertEquals(2, runBlocking { images.count.first { it == 2 } })
        assertTrue(File(folder.root, "fetched-screenshots/gba-00000001.jpg").exists())
    }

    @Test
    fun `remembers the one kind of image a known game has not`() {
        runBlocking { images.asker(GameMedia.Cover).ask(key) { access } }

        assertTrue(memory.hasNone(GameMedia.Cover, key))
        assertFalse(memory.hasNone(GameMedia.Screenshot, key))
    }

    @Test
    fun `asks nothing more about a game the service does not know`() {
        answer = ScreenScraperResult.NotFound
        runBlocking { images.asker(GameMedia.Screenshot).ask(key) { access } }

        assertFalse(runBlocking { images.asker(GameMedia.Screenshot).mayAsk(key) })
    }

    @Test
    fun `tells the problem met by any kind of image`() {
        answer = ScreenScraperResult.DailyLimit
        images.request(GameMedia.Screenshot, key)

        val status = runBlocking { withTimeout(5_000) { images.status.first { it.state is FetchState.Problem } } }
        assertEquals(FetchState.Problem(FetchProblem.DailyLimit), status.state)
    }

    @Test
    fun `deletes every image`() {
        images.request(GameMedia.Screenshot, key)
        await(GameMedia.Screenshot)

        assertTrue(runBlocking { images.clear() })
        assertEquals(emptyMap<GameKey, KeptImage>(), images.kept(GameMedia.Screenshot).byGame.value)
    }

    @Test
    fun `asks nothing for a kind the look does not show, then asks once it does`() {
        answer =
            ScreenScraperResult.Found(
                mapOf(GameMedia.Cover to "https://x/front.png", GameMedia.Video to "https://x/v.mp4"),
            )
        shown = setOf(GameMedia.Cover)
        images.request(GameMedia.Video, key)
        images.request(GameMedia.Cover, key)
        await(GameMedia.Cover)
        runBlocking { withTimeout(5_000) { images.status.first { it.state == FetchState.Idle } } }
        assertFalse(File(folder.root, "fetched-videos").exists())

        shown = GameMedia.entries.toSet()
        images.request(GameMedia.Video, key)
        assertEquals("https://x/v.mp4", await(GameMedia.Video))
    }

    @Test
    fun `keeps a video under its own kind of file`() {
        answer = ScreenScraperResult.Found(mapOf(GameMedia.Video to "https://x/v.mp4"))
        images.request(GameMedia.Video, key)

        assertEquals("https://x/v.mp4", await(GameMedia.Video))
        assertTrue(File(folder.root, "fetched-videos/gba-00000001.mp4").exists())
    }
}
