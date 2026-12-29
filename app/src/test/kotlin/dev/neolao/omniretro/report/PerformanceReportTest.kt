package dev.neolao.omniretro.report

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PerformanceReportTest {
    private val device = DeviceInfo("0.24.0", "Pixel 9a", "Tensor G4", "16 (API 36)", "64-bit")
    private val game = GameInfo("Zelda", "Nintendo 64", "Mupen64Plus-Next", "2.6", "OpenGL ES 3", 60.0)
    private val conditions = Conditions(120f, "Sharp", true, false, 30.5f, 36f, "Light")

    private fun report(
        samples: List<SpeedSample> = emptyList(),
        game: GameInfo = this.game,
        device: DeviceInfo = this.device,
        conditions: Conditions = this.conditions,
        options: List<ChangedOption> = emptyList(),
        changes: List<SettingChange> = emptyList(),
        messages: List<String> = emptyList(),
    ) = PerformanceReport("2026-12-28 10:15:30", device, game, conditions, samples, options, changes, messages)

    private fun run(vararg values: Int) = values.mapIndexed { second, value -> SpeedSample(second, value, false) }

    @Test
    fun `tells the steps of the start of a diagnostic after the engine`() {
        val report = report(samples = run(60))
        val started = listOf(JournalEvent(412, "Game loaded"), JournalEvent(12_100, "First image"))
        val text = performanceReportText(report.copy(startSteps = started))
        val section = "Start of the game\n    0.4 s  Game loaded\n   12.1 s  First image"
        assertTrue(text.contains("\n\n$section\n\nConditions\n"))
    }

    @Test
    fun `has no section for the start without a diagnostic`() {
        assertFalse(performanceReportText(report(samples = run(60))).contains("Start of the game"))
    }

    @Test
    fun `writes the whole report`() {
        val samples = run(60, 60, 59, 60, 60, 60, 60, 60, 60, 60, 41) + SpeedSample(11, 60, true)
        val text =
            performanceReportText(
                report(
                    samples = samples,
                    options = listOf(ChangedOption("Resolution", "mupen_res", "640x480")),
                    changes = listOf(SettingChange(83, "Resolution (mupen_res)", "320x240", "640x480")),
                    messages = listOf("E Cannot open <folder>/zelda.z64", "W slow (x3)"),
                ),
            )
        val expected =
            """
            OmniRetro performance report
            Game: Zelda (Nintendo 64)
            Recorded: 2026-12-28 10:15:30

            Device
            App version: 0.24.0
            Model: Pixel 9a
            Chip: Tensor G4
            Android: 16 (API 36)
            Process: 64-bit

            Engine
            Name: Mupen64Plus-Next
            Version: 2.6
            Graphics API: OpenGL ES 3

            Conditions
            Screen refresh rate: 120.0 Hz
            Picture: Sharp
            Rewind: on
            Battery saver: off
            Battery temperature at start: 30.5 °C
            Battery temperature at end: 36.0 °C
            Highest thermal status: Light

            Speed
            Images are the new images the engine gives, so a game that draws 30 images per second can show 30 at full speed.
            Duration: 0:12
            Average: 58.2 images per second
            Fast forward seconds, left out of the average and the slowest: 1
            Usual speed (median): 60 images per second
            Seconds under 80 % of the usual speed: 1 of 11
            Frame rate announced by the engine: 60.0 per second
            Slowest seconds:
            0:10  41
            0:02  59
            0:00  60
            0:01  60
            0:03  60

            Whole run
            0:00  60 60 59 60 60 60 60 60 60 60
            0:10  41 60x

            Options changed from the defaults (values at the end)
            Resolution (mupen_res): 640x480

            Changed while recording
            1:23  Resolution (mupen_res): 320x240 -> 640x480

            Engine messages
            E Cannot open <folder>/zelda.z64
            W slow (x3)

            """.trimIndent()
        assertEquals(expected, text)
    }

    @Test
    fun `says nothing was measured without sample`() {
        val text = performanceReportText(report())
        assertTrue(text.contains("Speed\nImages are"))
        assertTrue(
            text.contains(
                "Nothing was measured.\n\nOptions changed from the defaults (values at the end)\nnone\n\n" +
                    "Changed while recording\nnone\n\nEngine messages\nnone\n",
            ),
        )
        assertFalse(text.contains(WHOLE_RUN_TITLE))
    }

    @Test
    fun `writes unknown for missing facts`() {
        val text =
            performanceReportText(
                report(
                    samples = run(30),
                    device = device.copy(chip = null),
                    game = game.copy(announcedFramesPerSecond = null),
                    conditions =
                        conditions.copy(
                            batteryStartCelsius = null,
                            batteryEndCelsius = null,
                            highestThermalStatus = null,
                        ),
                ),
            )
        assertTrue(text.contains("Chip: unknown\n"))
        assertTrue(text.contains("Battery temperature at start: unknown\n"))
        assertTrue(text.contains("Battery temperature at end: unknown\n"))
        assertTrue(text.contains("Highest thermal status: unknown\n"))
        assertTrue(text.contains("Frame rate announced by the engine: unknown\n"))
    }

    @Test
    fun `leaves fast forward out of the average and the slowest`() {
        val text = performanceReportText(report(samples = listOf(SpeedSample(0, 60, false), SpeedSample(1, 5, true))))
        assertTrue(text.contains("Average: 60.0 images per second\n"))
        assertTrue(text.contains("Slowest seconds:\n0:00  60\n\nWhole run\n0:00  60 5x\n"))
    }

    @Test
    fun `writes unknown average when every sample is fast forward`() {
        val text = performanceReportText(report(samples = listOf(SpeedSample(0, 200, true))))
        assertTrue(text.contains("Average: unknown\n"))
        assertTrue(text.contains("Usual speed (median): unknown\nSeconds under 80 % of the usual speed: unknown\n"))
    }

    @Test
    fun `counts a second at 80 percent of the usual speed as not slow`() {
        val text = performanceReportText(report(samples = run(50, 40, 39, 50, 50)))
        assertTrue(text.contains("Seconds under 80 % of the usual speed: 1 of 5\n"))
    }

    @Test
    fun `finds no slow second in a game that steadily draws 30 images per second`() {
        val text = performanceReportText(report(samples = run(30, 30, 29, 30)))
        assertTrue(text.contains("Usual speed (median): 30 images per second\n"))
        assertTrue(text.contains("Seconds under 80 % of the usual speed: 0 of 4\n"))
    }

    @Test
    fun `writes minutes and seconds of a long run`() {
        val samples = listOf(SpeedSample(0, 60, false), SpeedSample(3724, 10, false))
        val text = performanceReportText(report(samples = samples))
        assertTrue(text.contains("Duration: 62:05\n"))
        assertTrue(text.contains("\n62:04  10\n"))
    }

    @Test
    fun `keeps only the five slowest seconds`() {
        val text = performanceReportText(report(samples = run(10, 20, 30, 40, 50, 60, 1)))
        assertTrue(text.contains("Slowest seconds:\n0:06  1\n0:00  10\n0:01  20\n0:02  30\n0:03  40\n\n"))
    }

    @Test
    fun `cuts the whole run ten seconds per line`() {
        val text = performanceReportText(report(samples = run(*IntArray(21) { 60 })))
        assertTrue(text.contains("0:10  60 60 60 60 60 60 60 60 60 60\n0:20  60\n"))
    }

    @Test
    fun `flattens line breaks and keeps accents and emoji`() {
        val text =
            performanceReportText(
                report(
                    game = game.copy(title = "Pokémon\nRouge 🎮\u0007", console = "Game\r\nBoy"),
                    options = listOf(ChangedOption("A\nB", "k\ty", "v\u0000w")),
                ),
            )
        assertTrue(text.contains("\nGame: Pokémon Rouge 🎮  (Game  Boy)\nRecorded:"))
        assertTrue(text.contains("A B (k y): v w\n"))
    }

    @Test
    fun `hides paths in option values`() {
        val text =
            performanceReportText(
                report(options = listOf(ChangedOption("Folder", "dir", "/storage/emulated/0/My Roms/game.iso"))),
            )
        assertTrue(text.contains("Folder (dir): <folder>/game.iso\n"))
        assertFalse(text.contains("My Roms"))
    }

    @Test
    fun `hides paths in the names and values of the changes`() {
        val change =
            SettingChange(5, "Folder\n(/storage/My Roms/dir)", "/storage/My Roms/a.iso", "/sdcard/Alice Private")
        val text = performanceReportText(report(changes = listOf(change)))
        assertTrue(text.contains("0:05  Folder (<folder>): <folder>/a.iso -> <folder>\n"))
        assertFalse(text.contains("My Roms"))
        assertFalse(text.contains("Alice"))
    }

    @Test
    fun `hides a path or an address in the game title`() {
        val text =
            performanceReportText(report(game = game.copy(title = "/storage/emulated/0/Alice Private/zelda.z64")))
        assertTrue(text.contains("\nGame: <folder>/zelda.z64 (Nintendo 64)\n"))
        assertFalse(text.contains("Alice"))
    }

    @Test
    fun `writes unknown for the engine facts the core did not give`() {
        val text =
            performanceReportText(report(game = game.copy(engineName = null, engineVersion = null, graphicsApi = null)))
        assertTrue(text.contains("Name: unknown\nVersion: unknown\nGraphics API: unknown\n"))
    }

    @Test
    fun `reads the game and the date from the header lines`() {
        val lines = performanceReportText(report()).lines()
        assertEquals(
            ReportHeader("Zelda (Nintendo 64)", "2026-12-28 10:15:30", ReportKind.PERFORMANCE),
            reportHeader(lines),
        )
    }

    @Test
    fun `reads no header from lines that are not a report`() {
        assertNull(reportHeader(listOf("hello", "world", "again")))
        assertNull(reportHeader(listOf(REPORT_TITLE)))
        assertNull(reportHeader(listOf(REPORT_TITLE, "${GAME_PREFIX}x", "no date")))
        assertNull(reportHeader(emptyList()))
    }

    @Test
    fun `ends with one newline`() {
        val text = performanceReportText(report(messages = listOf("W x")))
        assertTrue(text.endsWith("W x\n"))
        assertFalse(text.endsWith("\n\n"))
    }

    @Test
    fun `reads the header of a crash report`() {
        val lines =
            listOf(CRASH_REPORT_TITLE, "${GAME_PREFIX}Zelda (Nintendo 64)", "${STOPPED_PREFIX}2026-12-29 10:05:00")
        assertEquals(ReportHeader("Zelda (Nintendo 64)", "2026-12-29 10:05:00", ReportKind.CRASH), reportHeader(lines))
    }

    @Test
    fun `refuses a crash report whose date line is a performance one`() {
        assertNull(reportHeader(listOf(CRASH_REPORT_TITLE, "${GAME_PREFIX}x", "${RECORDED_PREFIX}y")))
    }
}
