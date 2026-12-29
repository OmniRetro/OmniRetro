package dev.neolao.omniretro.report

const val REPORT_TITLE = "OmniRetro performance report"
const val GAME_PREFIX = "Game: "
const val RECORDED_PREFIX = "Recorded: "
private const val SPEED_TITLE = "Speed"
const val WHOLE_RUN_TITLE = "Whole run"
const val OPTIONS_TITLE = "Options changed from the defaults (values at the end)"
const val CHANGES_TITLE = "Changed while recording"
const val MESSAGES_TITLE = "Engine messages"

private const val SLOW_PERCENT_OF_USUAL = 80
private const val SLOWEST_COUNT = 5
private const val SAMPLES_PER_LINE = 10

/** One reading of the speed: [second] counts the time played while recording, pauses excluded. */
data class SpeedSample(
    val second: Int,
    val imagesPerSecond: Int,
    val fastForward: Boolean,
)

data class DeviceInfo(
    val appVersion: String,
    val model: String,
    val chip: String?,
    val androidVersion: String,
    val processKind: String,
)

data class GameInfo(
    val title: String,
    val console: String,
    val engineName: String?,
    val engineVersion: String?,
    val graphicsApi: String?,
    val announcedFramesPerSecond: Double?,
)

data class Conditions(
    val screenRefreshRateHz: Float,
    val picture: String,
    val rewindOn: Boolean,
    val batterySaverOn: Boolean,
    val batteryStartCelsius: Float?,
    val batteryEndCelsius: Float?,
    val highestThermalStatus: String?,
)

data class ChangedOption(
    val label: String,
    val key: String,
    val value: String,
)

/** A setting that changed while recording: at [second] of play, [name] went from [from] to [to]. */
data class SettingChange(
    val second: Int,
    val name: String,
    val from: String,
    val to: String,
)

/** The game line and the date of a report, as they are written in its first lines. */
data class ReportHeader(
    val game: String,
    val date: String,
    val kind: ReportKind,
)

/** The header of the report whose first [lines] are given; null when they are not those of a report of ours. */
fun reportHeader(lines: List<String>): ReportHeader? {
    val game = lines.getOrNull(1)
    val date = lines.getOrNull(2)
    if (game == null || date == null || !game.startsWith(GAME_PREFIX)) {
        return null
    }
    if (lines.first() == REPORT_TITLE && date.startsWith(RECORDED_PREFIX)) {
        return ReportHeader(game.removePrefix(GAME_PREFIX), date.removePrefix(RECORDED_PREFIX), ReportKind.PERFORMANCE)
    }
    if (lines.first() == CRASH_REPORT_TITLE && date.startsWith(STOPPED_PREFIX)) {
        return ReportHeader(
            game.removePrefix(GAME_PREFIX),
            stoppedDateOf(date.removePrefix(STOPPED_PREFIX)),
            ReportKind.CRASH,
        )
    }
    return null
}

/**
 * [startedAt] is already formatted by the caller; [engineMessages] come from [engineMessages], or from
 * [diagnosticMessages] with a diagnostic, which alone has [startSteps]: what the game did since its launch.
 */
data class PerformanceReport(
    val startedAt: String,
    val device: DeviceInfo,
    val game: GameInfo,
    val conditions: Conditions,
    val samples: List<SpeedSample>,
    val options: List<ChangedOption>,
    val changes: List<SettingChange>,
    val engineMessages: List<String>,
    val startSteps: List<JournalEvent> = emptyList(),
)

/** The report as plain English text: sections separated by a blank line, one fact per line. */
fun performanceReportText(report: PerformanceReport): String {
    val sections = mutableListOf<List<String>>()
    sections.add(headerLines(report))
    sections.add(deviceLines(report.device))
    sections.add(engineLines(report.game))
    if (report.startSteps.isNotEmpty()) {
        sections.add(startLines(report.startSteps))
    }
    sections.add(conditionLines(report.conditions))
    sections.add(speedLines(report.samples, report.game.announcedFramesPerSecond))
    if (report.samples.isNotEmpty()) {
        sections.add(wholeRunLines(report.samples))
    }
    sections.add(optionLines(report.options))
    sections.add(changeLines(report.changes))
    sections.add(messageLines(report.engineMessages))
    return sections.joinToString("\n\n") { it.joinToString("\n") } + "\n"
}

private fun headerLines(report: PerformanceReport) =
    listOf(
        REPORT_TITLE,
        "$GAME_PREFIX${safeText(report.game.title)} (${onOneLine(report.game.console)})",
        "$RECORDED_PREFIX${onOneLine(report.startedAt)}",
    )

internal fun deviceLines(device: DeviceInfo) =
    listOf(
        "Device",
        "App version: ${onOneLine(device.appVersion)}",
        "Model: ${onOneLine(device.model)}",
        "Chip: ${orUnknown(device.chip)}",
        "Android: ${onOneLine(device.androidVersion)}",
        "Process: ${onOneLine(device.processKind)}",
    )

private fun engineLines(game: GameInfo) =
    listOf(
        "Engine",
        "Name: ${orUnknown(game.engineName)}",
        "Version: ${orUnknown(game.engineVersion)}",
        "Graphics API: ${orUnknown(game.graphicsApi)}",
    )

private fun startLines(steps: List<JournalEvent>): List<String> =
    listOf("Start of the game") + steps.map { "${decimal(it.millis / 1000.0).padStart(7)} s  ${safeText(it.text)}" }

private fun conditionLines(conditions: Conditions) =
    listOf(
        "Conditions",
        "Screen refresh rate: ${decimal(conditions.screenRefreshRateHz.toDouble())} Hz",
        "Picture: ${onOneLine(conditions.picture)}",
        "Rewind: ${onOff(conditions.rewindOn)}",
        "Battery saver: ${onOff(conditions.batterySaverOn)}",
        "Battery temperature at start: ${celsius(conditions.batteryStartCelsius)}",
        "Battery temperature at end: ${celsius(conditions.batteryEndCelsius)}",
        "Highest thermal status: ${orUnknown(conditions.highestThermalStatus)}",
    )

internal fun speedLines(
    samples: List<SpeedSample>,
    announcedFramesPerSecond: Double?,
): List<String> {
    val explanation =
        "Images are the new images the engine gives, so a game that draws 30 images per second can show 30 at full speed."
    if (samples.isEmpty()) {
        return listOf(SPEED_TITLE, explanation, "Nothing was measured.")
    }
    val counted = samples.filter { !it.fastForward }
    val lines = mutableListOf(SPEED_TITLE, explanation)
    lines += "Duration: ${clock(samples.maxOf { it.second } + 1)}"
    lines += "Average: ${averageText(counted)}"
    val fastForwardCount = samples.size - counted.size
    if (fastForwardCount > 0) {
        lines += "Fast forward seconds, left out of the average and the slowest: $fastForwardCount"
    }
    val usual = usualSpeed(counted)
    if (usual == null) {
        lines += "Usual speed (median): $UNKNOWN"
        lines += "Seconds under $SLOW_PERCENT_OF_USUAL % of the usual speed: $UNKNOWN"
    } else {
        val slow = counted.count { it.imagesPerSecond * 100 < usual * SLOW_PERCENT_OF_USUAL }
        lines += "Usual speed (median): $usual images per second"
        lines += "Seconds under $SLOW_PERCENT_OF_USUAL % of the usual speed: $slow of ${counted.size}"
    }
    lines += "Frame rate announced by the engine: ${announcedText(announcedFramesPerSecond)}"
    lines += "Slowest seconds:"
    lines += slowestLines(counted)
    return lines
}

private fun averageText(counted: List<SpeedSample>): String {
    if (counted.isEmpty()) {
        return UNKNOWN
    }
    return decimal(counted.sumOf { it.imagesPerSecond }.toDouble() / counted.size) + " images per second"
}

/** The median: a game that draws 30 images per second is not slow at 30, whatever rate its engine announces. */
private fun usualSpeed(counted: List<SpeedSample>): Int? {
    if (counted.isEmpty()) {
        return null
    }
    return counted.map { it.imagesPerSecond }.sorted()[counted.size / 2]
}

private fun announcedText(framesPerSecond: Double?): String {
    if (framesPerSecond == null) {
        return UNKNOWN
    }
    return decimal(framesPerSecond) + " per second"
}

private fun slowestLines(counted: List<SpeedSample>): List<String> {
    if (counted.isEmpty()) {
        return listOf("none")
    }
    val slowest = counted.sortedWith(compareBy({ it.imagesPerSecond }, { it.second })).take(SLOWEST_COUNT)
    return slowest.map { "${clock(it.second)}  ${it.imagesPerSecond}" }
}

internal fun wholeRunLines(samples: List<SpeedSample>): List<String> {
    val ordered = samples.sortedBy { it.second }
    val lines =
        ordered.chunked(SAMPLES_PER_LINE).map { line ->
            val values = line.joinToString(" ") { sampleText(it) }
            "${clock(line.first().second)}  $values"
        }
    return listOf(WHOLE_RUN_TITLE) + lines
}

private fun sampleText(sample: SpeedSample): String {
    if (sample.fastForward) {
        return "${sample.imagesPerSecond}x"
    }
    return sample.imagesPerSecond.toString()
}

internal fun optionLines(options: List<ChangedOption>): List<String> {
    if (options.isEmpty()) {
        return listOf(OPTIONS_TITLE, "none")
    }
    val lines =
        options.map {
            "${safeText(it.label)} (${safeText(it.key)}): ${safeText(it.value)}"
        }
    return listOf(OPTIONS_TITLE) + lines
}

internal fun changeLines(changes: List<SettingChange>): List<String> {
    if (changes.isEmpty()) {
        return listOf(CHANGES_TITLE, "none")
    }
    val lines =
        changes.map {
            "${clock(it.second)}  ${safeText(it.name)}: ${safeText(it.from)} -> ${safeText(it.to)}"
        }
    return listOf(CHANGES_TITLE) + lines
}

internal fun messageLines(messages: List<String>): List<String> {
    if (messages.isEmpty()) {
        return listOf(MESSAGES_TITLE, "none")
    }
    return listOf(MESSAGES_TITLE) + messages.map { onOneLine(it) }
}
