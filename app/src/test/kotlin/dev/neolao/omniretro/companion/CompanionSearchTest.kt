package dev.neolao.omniretro.companion

import dev.neolao.omniretro.update.Fetch
import dev.neolao.omniretro.update.Version
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.IOException

private const val GAME = "gbc:e044d080"
private const val DAY = 24L * 60 * 60 * 1000

class CompanionSearchTest {
    private val repository = GitHubRepository("Game-Companion", "ucity")
    private val installed = FollowedCompanion(Version(1, 0, 0), repository)
    private val release = CompanionRelease(Version(1, 0, 1), "https://example.org/a.companion", 5000)
    private val kept = mutableMapOf<String, CompanionCheck>()
    private var storeFails = false
    private var automatic = true
    private var answer: Fetch<CompanionRelease> = Fetch.Fetched(release)
    private var now = 1_000_000L
    private val asked = mutableListOf<GitHubRepository>()

    private val store =
        object : CompanionCheckStore {
            override fun companionCheck(gameKey: String): CompanionCheck? = kept[gameKey]

            override fun setCompanionCheck(
                gameKey: String,
                check: CompanionCheck,
            ) {
                if (storeFails) {
                    throw IOException("full")
                }
                kept[gameKey] = check
            }
        }

    private val search =
        CompanionSearch(
            store,
            isAutomatic = { automatic },
            fetch = {
                asked.add(it)
                answer
            },
            now = { now },
        )

    private fun look(companion: FollowedCompanion = installed) = runBlocking { search.look(GAME, companion) }

    private fun ask() = runBlocking { search.ask(GAME, installed) }

    @Test
    fun `finds a newer version`() {
        assertEquals(release, look())
        assertEquals(listOf(repository), asked)
    }

    @Test
    fun `asks once a day and still tells what it found`() {
        look()
        now += DAY - 1
        assertEquals(release, look())
        assertEquals(1, asked.size)
        now += 1
        look()
        assertEquals(2, asked.size)
    }

    @Test
    fun `a companion that is up to date is asked for once a day too`() {
        answer = Fetch.Fetched(null)
        assertNull(look())
        assertNull(look())
        assertEquals(1, asked.size)
    }

    @Test
    fun `an unreachable repository says nothing and is asked again next time`() {
        answer = Fetch.Unreachable
        assertNull(look())
        assertNull(look())
        assertEquals(2, asked.size)
    }

    @Test
    fun `a version already found is still told when the repository is unreachable`() {
        look()
        now += DAY
        answer = Fetch.Unreachable
        assertEquals(release, look())
    }

    @Test
    fun `nothing is asked when searches are not automatic`() {
        automatic = false
        assertNull(look())
        assertEquals(emptyList<GitHubRepository>(), asked)
    }

    @Test
    fun `the player can ask at any time`() {
        automatic = false
        assertEquals(CompanionAnswer.Newer(release), ask())
        assertEquals(CompanionAnswer.Newer(release), ask())
        assertEquals(2, asked.size)
        assertEquals(release, look())
    }

    @Test
    fun `the player is told when there is nothing newer or no answer`() {
        answer = Fetch.Fetched(release.copy(version = Version(1, 0, 0)))
        assertEquals(CompanionAnswer.UpToDate, ask())
        answer = Fetch.Unreachable
        assertEquals(CompanionAnswer.Unreachable, ask())
    }

    @Test
    fun `a file replaced since then is no longer behind`() {
        look()
        assertNull(look(installed.copy(version = release.version)))
        assertNull(kept.getValue(GAME).newer)
        assertEquals(1, asked.size)
    }

    @Test
    fun `tells the version already found without asking, even a day later`() {
        assertNull(search.known(GAME, installed))
        look()
        now += DAY
        assertEquals(release, search.known(GAME, installed))
        assertEquals(1, asked.size)
    }

    @Test
    fun `an installed version is no longer newer`() {
        look()
        search.noteInstalled(GAME, installed.copy(version = release.version))
        assertNull(kept.getValue(GAME).newer)
        assertEquals(1, asked.size)
    }

    @Test
    fun `a companion with another address is asked for at once`() {
        look()
        val other = GitHubRepository("someone", "ucity")
        look(installed.copy(repository = other))
        assertEquals(listOf(repository, other), asked)
    }

    @Test
    fun `an answer that cannot be kept is still told`() {
        storeFails = true
        assertEquals(release, look())
    }

    @Test
    fun `only a companion with its version and a known address is followed`() {
        fun followed(fields: String) =
            followedCompanionOf(CompanionManifest.of(JSONObject("""{"api":1,"games":[]$fields}""")))

        val address = ""","updates":"https://github.com/Game-Companion/ucity""""
        assertEquals(installed, followed(""","version":"1.0.0"$address"""))
        assertNull(followed(address))
        assertNull(followed(""","version":"1.0"$address"""))
        assertNull(followed(""","version":"1.0.0""""))
        assertNull(followed(""","version":"1.0.0","updates":"https://example.org/feed.xml""""))
    }
}
