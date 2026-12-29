package dev.neolao.omniretro.report

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URLDecoder

class IssueLinkTest {
    private val summary =
        "$REPORT_TITLE\n${GAME_PREFIX}Zelda (Nintendo 64)\n${RECORDED_PREFIX}2026-12-28 10:15:30\n\nSpeed\nDuration: 0:12"

    private val text =
        "$summary\n\n$WHOLE_RUN_TITLE\n0:00  60 60\n\n$OPTIONS_TITLE\nResolution (r): 1\n\n" +
            "$CHANGES_TITLE\n0:05  Resolution (r): 1 -> 2\n\n$MESSAGES_TITLE\nW secret\n"

    private fun parts(url: String): Pair<String, String> {
        val query = url.substringAfter("?")
        val title = URLDecoder.decode(query.substringAfter("title=").substringBefore("&body="), "UTF-8")
        val body = URLDecoder.decode(query.substringAfter("&body="), "UTF-8")
        return title to body
    }

    @Test
    fun `cuts the summary before the whole run`() {
        assertEquals(summary, reportSummary(text))
    }

    @Test
    fun `cuts the summary before the options when nothing was measured`() {
        val noRun = "$summary\n\n$OPTIONS_TITLE\nnone\n\n$MESSAGES_TITLE\nnone\n"
        assertEquals(summary, reportSummary(noRun))
    }

    @Test
    fun `builds the new issue address with title and body`() {
        val url = issueUrl("performance-20261228-101530.txt", text)
        assertTrue(
            url.startsWith(
                "https://github.com/OmniRetro/OmniRetro/issues/new?title=Performance%3A%20Zelda%20%28Nintendo%2064%29&body=",
            ),
        )
        val (title, body) = parts(url)
        assertEquals("Performance: Zelda (Nintendo 64)", title)
        assertEquals(
            "What I saw (one short line):\n\n$summary\n\nPlease attach the file performance-20261228-101530.txt to this issue.\n",
            body,
        )
        assertFalse(url.contains(" "))
        assertFalse(url.contains("secret"))
    }

    @Test
    fun `encodes accents and emoji in UTF-8`() {
        val accented = text.replace("Zelda", "Pokémon 🎮")
        val url = issueUrl("performance-20261228-101530.txt", accented)
        assertTrue(url.contains("Performance%3A%20Pok%C3%A9mon%20%F0%9F%8E%AE%20%28Nintendo%2064%29&body="))
        assertEquals("Performance: Pokémon 🎮 (Nintendo 64)", parts(url).first)
    }

    @Test
    fun `stays under 6000 characters with a very long title and keeps the attach sentence`() {
        val long = "é🎮".repeat(5000)
        val bigText = text.replace("Zelda", long)
        val url = issueUrl("performance-20261228-101530.txt", bigText)
        assertTrue(url.length <= 6000)
        assertTrue(url.length > 5900)
        val (title, body) = parts(url)
        assertEquals(100, title.codePointCount(0, title.length))
        assertTrue(body.endsWith("\n\nPlease attach the file performance-20261228-101530.txt to this issue.\n"))
    }

    @Test
    fun `never cuts inside a percent escape or a surrogate pair`() {
        val bigText = text.replace("Duration: 0:12", "Duration: " + "🎮".repeat(3000))
        val url = issueUrl("performance-20261228-101530.txt", bigText)
        assertTrue(url.length <= 6000)
        val body = url.substringAfter("&body=")
        assertTrue(Regex("(?:[A-Za-z0-9\\-_.~]++|%[0-9A-F]{2})*+").matches(body))
        val decoded = URLDecoder.decode(body, "UTF-8")
        assertFalse(decoded.contains('\uFFFD'))
    }

    @Test
    fun `uses a generic title for a text that is not a report`() {
        val url = issueUrl("notes.txt", "hello")
        assertEquals("Performance report", parts(url).first)
        assertTrue(parts(url).second.endsWith("Please attach the file notes.txt to this issue.\n"))
    }

    @Test
    fun `cuts the summary before the changes when nothing else long comes first`() {
        val onlyChanges = "$summary\n\n$CHANGES_TITLE\n0:05  Resolution (r): 1 -> 2\n"
        assertEquals(summary, reportSummary(onlyChanges))
    }

    @Test
    fun `cuts the summary of a real performance report before its long sections and keeps its engine and conditions`() {
        val summary = reportSummary(performanceReportText(samplePerformanceReport))
        assertTrue(summary.contains("Engine\nName: Mupen64Plus-Next"))
        assertTrue(summary.contains("Conditions\nScreen refresh rate: 120.0 Hz"))
        assertTrue(summary.contains("Speed\n"))
        assertFalse(summary.contains(WHOLE_RUN_TITLE))
        assertFalse(summary.contains("Cannot open game"))
    }

    @Test
    fun `cuts the summary of a real crash report after the crashed thread`() {
        val summary = reportSummary(crashReportText(sampleCrashReport))
        assertTrue(summary.contains("What happened\nKind: native crash"))
        assertTrue(summary.contains("Crashed thread\nThread: 4400 GLThread"))
        assertFalse(summary.contains("\n$CRASH_ENGINE_TITLE\n"))
        assertFalse(summary.contains("Library file"))
    }

    @Test
    fun `builds a crash issue with its own title prefix and asks for the file`() {
        val (title, body) = parts(issueUrl("crash-20261229-100500.txt", crashReportText(sampleCrashReport)))
        assertEquals("Crash: Captain Toad (Nintendo Wii U)", title)
        assertTrue(body.contains("#00 pc 000000000009c0a4"))
        assertFalse(body.contains("Library file"))
        assertTrue(body.contains("Please attach the file crash-20261229-100500.txt"))
    }

    @Test
    fun `builds the issue of a real performance report with its speed and conditions`() {
        val (title, body) =
            parts(
                issueUrl("performance-20261228-101530.txt", performanceReportText(samplePerformanceReport)),
            )
        assertEquals("Performance: Zelda (Nintendo 64)", title)
        assertTrue(body.contains("Duration: 0:12"))
        assertTrue(body.contains("Highest thermal status: Light"))
    }
}
