package dev.neolao.omniretro.report

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CrashReportTest {
    private val report = sampleCrashReport
    private val tombstone = report.tombstone!!
    private val recording = report.recording!!
    private val text = crashReportText(report)

    private fun titlesIn(text: String): List<String> {
        val titles =
            listOf(
                "What happened",
                "Crashed thread",
                "Engine",
                "Device",
                "Last things done",
                "Performance recording",
                OPTIONS_TITLE,
                "Engine messages",
                "Registers of the crashed thread",
                "Other threads",
                "Libraries",
            )
        return text.lines().filter { line -> titles.any { line == it } }
    }

    @Test
    fun `starts with the header and lists the sections in order`() {
        assertEquals(
            listOf(
                "OmniRetro crash report",
                "Game: Captain Toad (Nintendo Wii U)",
                "Stopped: 2026-12-29 10:05:00 +0100",
            ),
            text.lines().take(3),
        )
        assertEquals(
            listOf(
                "What happened",
                "Crashed thread",
                "Engine",
                "Device",
                "Last things done",
                "Performance recording",
                OPTIONS_TITLE,
                "Engine messages",
                "Registers of the crashed thread",
                "Other threads",
                "Libraries",
            ),
            titlesIn(text),
        )
    }

    @Test
    fun `tells what happened`() {
        assertTrue(text.contains("Kind: native crash"))
        assertTrue(text.contains("Android reason: native crash"))
        assertTrue(text.contains("Signal: 11 SIGSEGV, code 1 SEGV_MAPERR, fault address 0x20"))
        assertTrue(text.contains("Causes:\n  null pointer dereference"))
        assertTrue(text.contains("state: loading"))
        assertTrue(text.contains("Time since the launch: 2:05"))
        assertTrue(text.contains("Memory at the end: pss 488 MB, rss 781 MB"))
        assertTrue(text.contains("App on screen: foreground"))
    }

    @Test
    fun `writes frames by field, keeping function names readable and the file name only`() {
        assertTrue(text.contains("#00 pc 000000000009c0a4 libc.so (std::operator/(int)+28) (BuildId: abc123)"))
        assertTrue(text.contains("#01 pc 0000000000001f00 <unknown>"))
        assertTrue(text.contains("Abort message: Abort at <folder>/secret.gba"))
        assertFalse(text.contains("/apex/"))
    }

    @Test
    fun `limits the other threads and their frames`() {
        val others = text.substringAfter("\nOther threads\n").substringBefore("\n\nLibraries")
        assertEquals(60, others.lines().count { it.startsWith("Thread: ") })
        assertTrue(others.contains("12 more frames left out") || others.contains("8 more frames"))
        assertTrue(others.contains("10 more threads left out"))
    }

    @Test
    fun `lists the libraries named in the backtraces with their build id`() {
        val libraries = text.substringAfter("\nLibraries\n")
        assertTrue(libraries.contains("libc.so: abc123"))
        assertTrue(libraries.contains("lib1.so: id1"))
    }

    @Test
    fun `holds the engine, the device and the journal`() {
        assertTrue(text.contains("Name: Dolphin"))
        assertTrue(text.contains("Library file: libdolphin_libretro_android.so"))
        assertTrue(text.contains("Graphics API in use: Vulkan (chosen: Vulkan)"))
        assertTrue(text.contains("Android security patch: 2026-12-05"))
        assertTrue(text.contains("Build fingerprint: google/tegu/tegu:16/BP1A/123:user/release-keys"))
        assertTrue(text.contains("Supported ABIs: arm64-v8a, armeabi-v7a"))
        assertTrue(text.contains("Low memory: no"))
        assertTrue(text.contains("Locale: fr-FR"))
        assertTrue(text.contains("0:00  Game loaded\n0:03  First image"))
        assertTrue(text.contains("Resolution (res): 2x"))
    }

    @Test
    fun `holds the performance recording with the same speed lines as a performance report`() {
        val section = text.substringAfter("\nPerformance recording\n").substringBefore("\n\nOptions changed")
        assertTrue(section.contains("Status: still running at the stop"))
        assertTrue(section.contains("Performance report file: performance-20261229-100000.txt (written)"))
        assertTrue(section.contains("Battery temperature at start: 30.0 °C"))
        assertTrue(section.contains("Last known battery temperature: 35.0 °C"))
        assertTrue(section.contains("Highest thermal status: moderate"))
        assertTrue(section.contains("Duration: 0:30"))
        assertTrue(section.contains("Whole run"))
        assertTrue(section.contains("Changed while recording"))
        assertTrue(section.contains("0:05  Picture: a -> b"))
    }

    @Test
    fun `says when no recording was running or when it was stopped`() {
        assertTrue(crashReportText(report.copy(recording = null)).contains("No performance recording was running."))
        val stopped =
            crashReportText(report.copy(recording = recording.copy(stopped = true), recordingReportWritten = false))
        assertTrue(stopped.contains("Status: stopped before the stop"))
        assertTrue(stopped.contains("Performance report file: performance-20261229-100000.txt (not written)"))
    }

    @Test
    fun `keeps the end of a very long recording`() {
        val long = recording.copy(samples = (0 until 5000).map { SpeedSample(it, 60, false) })
        val section = crashReportText(report.copy(recording = long))
        assertTrue(section.contains("Duration: 83:20"))
        assertTrue(section.contains("first 3200 seconds left out"))
    }

    @Test
    fun `says what is missing instead of leaving a section empty`() {
        val bare =
            report.copy(
                kind = StopKind.UNKNOWN,
                exit = null,
                played = null,
                tombstone = null,
                facts = null,
                journal = null,
                recording = null,
                gaps = listOf("Android keeps no record of why a process stopped before Android 11."),
                engineMessages = emptyList(),
            )
        val bareText = crashReportText(bare)
        assertTrue(bareText.contains("Kind: unknown"))
        assertTrue(bareText.contains("Android keeps no record of why a process stopped before Android 11."))
        assertTrue(bareText.contains("Name: unknown"))
        assertTrue(bareText.contains("Time since the launch: unknown"))
        assertTrue(bareText.contains("Crashed thread\nnone: no trace of the stop was available"))
        assertTrue(bareText.contains("Last things done\nnone: no journal was found for this launch"))
        assertTrue(bareText.contains("Engine messages\nnone"))
    }

    @Test
    fun `shows the stack trace of a Kotlin exception and the main thread of a frozen app`() {
        val exception =
            crashReportText(
                report.copy(
                    kind = StopKind.EXCEPTION,
                    tombstone = null,
                    exceptionTrace = "java.lang.Boom: x\n\tat a.B.c(B.kt:1)\nCaused by: y",
                ),
            )
        assertTrue(exception.contains("Crashed thread\njava.lang.Boom: x\n\tat a.B.c(B.kt:1)\nCaused by: y"))
        val frozen =
            crashReportText(
                report.copy(
                    kind = StopKind.FROZEN,
                    tombstone = null,
                    frozenThreads = listOf(listOf("\"main\" prio=5", "  at a.B.c(B.kt:1)")),
                ),
            )
        assertTrue(frozen.contains("Crashed thread\n\"main\" prio=5\n  at a.B.c(B.kt:1)"))
    }

    @Test
    fun `never cuts what happened, the crashed thread and the engine, and cuts the others to the limit`() {
        val huge =
            report.copy(
                engineMessages = (1..30_000).map { "I Libretro Core: a rather long line of log number $it" },
            )
        val cut = crashReportText(huge)
        assertTrue(cut.length <= CRASH_REPORT_LIMIT + 2_000)
        assertTrue(cut.contains("#00 pc 000000000009c0a4"))
        assertTrue(cut.contains("Library file: libdolphin_libretro_android.so"))
        assertTrue(cut.contains("left out"))
    }

    @Test
    fun `never holds what must stay private`() {
        val forbidden = listOf("content://", "selinux", "untrusted_app", "/storage/emulated", "Cmd line")
        for (word in forbidden) {
            assertFalse(word, text.contains(word))
        }
    }

    @Test
    fun `names the importances in words`() {
        assertEquals("foreground", importanceName(100))
        assertEquals("cached", importanceName(400))
        assertEquals("importance 7", importanceName(7))
    }

    @Test
    fun `says the stop is unknown, and when the report was written, when Android gave no record`() {
        val noRecord =
            crashReportText(report.copy(stoppedAt = null, exit = null, played = PlayedTime(95_000, atLeast = true)))
        assertEquals("Stopped: unknown (report written 2026-12-29 10:06:00 +0100)", noRecord.lines()[2])
        assertTrue(noRecord.contains("Time since the launch: at least 1:35"))
    }

    @Test
    fun `says unknown for a memory Android did not measure`() {
        val unmeasured = crashReportText(report.copy(exit = report.exit!!.copy(pssKb = 0, rssKb = 0)))
        assertTrue(unmeasured.contains("Memory at the end: pss unknown, rss unknown"))
    }

    @Test
    fun `writes an address as unsigned`() {
        val wide = tombstone.crashedThread!!.copy(frames = listOf(TombstoneFrame(-1L, "f", 0, "libx.so", "")))
        val text = crashReportText(report.copy(tombstone = tombstone.copy(crashedThread = wide)))
        assertTrue(text.contains("#00 pc ffffffffffffffff libx.so (f+0)"))
    }
}
