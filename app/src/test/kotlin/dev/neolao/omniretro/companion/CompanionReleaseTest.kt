package dev.neolao.omniretro.companion

import dev.neolao.omniretro.update.Version
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CompanionReleaseTest {
    private fun body(
        file: String = "ucity.companion",
        size: Long = 5000,
        url: String = "https://github.com/a/b/releases/download/v1.0.10/ucity.companion",
        tag: String = "v1.0.10",
        more: String = "",
    ): String {
        val notes = """{"name":"notes.txt","browser_download_url":"https://x/n","size":1}"""
        val companion = """{"name":"$file","browser_download_url":"$url","size":$size}"""
        return """{"tag_name":"$tag","body":null,"assets":[$notes,$companion]$more}"""
    }

    @Test
    fun `the address of a GitHub repository is followed`() {
        val expected = GitHubRepository("Game-Companion", "ucity")
        assertEquals(expected, repositoryAt("https://github.com/Game-Companion/ucity"))
        assertEquals(expected, repositoryAt("https://github.com/Game-Companion/ucity/"))
        assertEquals(expected, repositoryAt("https://www.GitHub.com/Game-Companion/ucity"))
    }

    @Test
    fun `the release page is built from the repository`() {
        val repository = GitHubRepository("Game-Companion", "ucity")
        assertEquals("https://github.com/Game-Companion/ucity/releases/latest", repository.releasePage)
    }

    @Test
    fun `any other address is not followed`() {
        val others =
            listOf(
                "",
                "not an address",
                "http://github.com/a/b",
                "https://gitlab.com/a/b",
                "https://github.com/a",
                "https://github.com/a/b/tree/main",
                "https://github.com/a/..",
                "https://github.com.example.org/a/b",
                "https://github.com/a/b?x=1",
            )
        for (address in others) {
            assertNull(address, repositoryAt(address))
        }
    }

    @Test
    fun `reads the companion of the latest release`() {
        val url = "https://github.com/a/b/releases/download/v1.0.10/ucity.companion"
        assertEquals(CompanionRelease(Version(1, 0, 10), url, 5000), parseCompanionRelease(body()))
    }

    @Test
    fun `a release that cannot give a companion is no release`() {
        assertNull(parseCompanionRelease(body(file = "ucity.zip")))
        assertNull(parseCompanionRelease(body(size = 0)))
        assertNull(parseCompanionRelease(body(size = MAX_TOTAL_BYTES + 1L)))
        assertNull(parseCompanionRelease(body(url = "http://github.com/x.companion")))
        assertNull(parseCompanionRelease(body(tag = "latest")))
        assertNull(parseCompanionRelease(body(more = ""","prerelease":true""")))
        assertNull(parseCompanionRelease("garbage"))
    }
}
