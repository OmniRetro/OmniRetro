package dev.neolao.omniretro.report

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ReportFilesTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val dir get() = File(folder.root, "reports")
    private val files get() = ReportFiles(dir)

    private fun text(
        title: String,
        date: String,
    ) = "$REPORT_TITLE\n$GAME_PREFIX$title\n$RECORDED_PREFIX$date\n\nDevice\n"

    @Test
    fun `names a file from its date`() {
        assertEquals("performance-20261228-101530.txt", performanceReportFileName("20261228-101530"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `refuses a date of another shape`() {
        performanceReportFileName("../x")
    }

    @Test
    fun `writes and reads a file with accents and emoji`() {
        val content = text("Pokémon 🎮 (Game Boy)", "2026-12-28 10:15:30")
        assertEquals(ReportWrite.Written, files.write("performance-20261228-101530.txt", content))
        assertEquals(content, files.read("performance-20261228-101530.txt"))
        assertEquals(listOf("performance-20261228-101530.txt"), dir.list()!!.toList())
    }

    @Test
    fun `replaces a file when written again`() {
        files.write("performance-20261228-101530.txt", "old")
        files.write("performance-20261228-101530.txt", "new")
        assertEquals("new", files.read("performance-20261228-101530.txt"))
    }

    @Test
    fun `keeps the previous version and leaves no temporary file when the rename fails`() {
        val name = "performance-20261228-101530.txt"
        // A folder in place of the file makes the rename fail.
        File(dir, name).mkdirs()
        File(dir, "$name/inside").writeText("x")
        val result = files.write(name, "new")
        assertTrue(result is ReportWrite.Failed)
        assertEquals("x", File(dir, "$name/inside").readText())
        assertEquals(listOf(name), dir.list()!!.toList())
    }

    @Test
    fun `fails when the folder cannot be created`() {
        val blocker = File(folder.root, "reports")
        blocker.writeText("a file where the folder should be")
        assertTrue(files.write("performance-20261228-101530.txt", "x") is ReportWrite.Failed)
        assertEquals("a file where the folder should be", blocker.readText())
    }

    @Test
    fun `refuses a name that could reach another folder`() {
        val outside = File(folder.root, "outside.txt")
        outside.writeText("keep")
        for (name in listOf("../outside.txt", "a/b.txt", "..", ".", "", "a\\b.txt")) {
            assertTrue(name, files.write(name, "x") is ReportWrite.Failed)
            assertNull(name, files.read(name))
            assertFalse(name, files.delete(name))
        }
        assertEquals("keep", outside.readText())
        assertFalse(File(folder.root, "b.txt").exists())
    }

    @Test
    fun `lists newest first with title and date`() {
        files.write("performance-20261228-101530.txt", text("Zelda (Nintendo 64)", "2026-12-28 10:15:30"))
        files.write("performance-20261229-080000.txt", text("Sonic (Mega Drive)", "2026-12-29 08:00:00"))
        File(dir, "performance-20261228-101530.txt").setLastModified(1_000_000L)
        File(dir, "performance-20261229-080000.txt").setLastModified(2_000_000L)
        assertEquals(
            listOf(
                ReportEntry(
                    "performance-20261229-080000.txt",
                    "Sonic (Mega Drive)",
                    "2026-12-29 08:00:00",
                    ReportKind.PERFORMANCE,
                ),
                ReportEntry(
                    "performance-20261228-101530.txt",
                    "Zelda (Nintendo 64)",
                    "2026-12-28 10:15:30",
                    ReportKind.PERFORMANCE,
                ),
            ),
            files.list(),
        )
    }

    @Test
    fun `lists a foreign or short file under its name`() {
        dir.mkdirs()
        File(dir, "notes.txt").writeText("hello\nworld\n")
        File(dir, "empty.txt").writeText("")
        File(dir, "half.txt").writeText("$REPORT_TITLE\n")
        val entries = files.list().associateBy { it.name }
        assertEquals(ReportEntry("notes.txt", "notes.txt", null, ReportKind.OTHER), entries["notes.txt"])
        assertEquals(ReportEntry("empty.txt", "empty.txt", null, ReportKind.OTHER), entries["empty.txt"])
        assertEquals(ReportEntry("half.txt", "half.txt", null, ReportKind.OTHER), entries["half.txt"])
    }

    @Test
    fun `ignores temporary files and folders`() {
        dir.mkdirs()
        File(dir, "performance-20261228-101530.txt.tmp").writeText("half")
        File(dir, "sub").mkdirs()
        assertEquals(emptyList<ReportEntry>(), files.list())
    }

    @Test
    fun `lists nothing when the folder does not exist`() {
        assertEquals(emptyList<ReportEntry>(), files.list())
    }

    @Test
    fun `reads null when the file is gone`() {
        assertNull(files.read("performance-20261228-101530.txt"))
    }

    @Test
    fun `deletes a file and an absent one is gone`() {
        files.write("performance-20261228-101530.txt", "x")
        assertTrue(files.delete("performance-20261228-101530.txt"))
        assertFalse(File(dir, "performance-20261228-101530.txt").exists())
        assertTrue(files.delete("performance-20261228-101530.txt"))
    }

    @Test
    fun `reports a file that cannot be deleted`() {
        File(dir, "full").mkdirs()
        File(dir, "full/inside").writeText("x")
        assertFalse(files.delete("full"))
    }

    @Test
    fun `lists a crash report as a crash`() {
        files.write(
            "crash-20261229-100500.txt",
            "$CRASH_REPORT_TITLE\n${GAME_PREFIX}Zelda (Nintendo 64)\n${STOPPED_PREFIX}2026-12-29 10:05:00\n",
        )
        assertEquals(
            listOf(
                ReportEntry(
                    "crash-20261229-100500.txt",
                    "Zelda (Nintendo 64)",
                    "2026-12-29 10:05:00",
                    ReportKind.CRASH,
                ),
            ),
            files.list(),
        )
    }

    @Test
    fun `deletes the crash reports past the twenty newest and keeps the performance reports`() {
        for (day in 1..23) {
            files.write(crashReportFileName("202612%02d-101500".format(day)), "x")
        }
        files.write(performanceReportFileName("20200101-000000"), "x")
        files.deleteOldCrashReports()
        val expected =
            (4..23).map { crashReportFileName("202612%02d-101500".format(it)) } +
                performanceReportFileName("20200101-000000")
        assertEquals(expected.sorted(), files.list().map { it.name }.sorted())
    }
}
