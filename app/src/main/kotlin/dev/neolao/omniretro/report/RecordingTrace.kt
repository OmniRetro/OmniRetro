package dev.neolao.omniretro.report

/** How often, in seconds, the game process hands the seconds measured by a performance recording to its file, but at the start of a diagnostic. */
const val RECORDING_TRACE_SECONDS = 10

private const val CLOSELY_TRACED_SECONDS = 60

/** A [diagnostic] hands each second over at first: a game that stops at its start leaves nothing else. */
fun secondsBetweenTraces(
    measured: Int,
    diagnostic: Boolean,
): Int {
    if (diagnostic && measured < CLOSELY_TRACED_SECONDS) {
        return 1
    }
    return RECORDING_TRACE_SECONDS
}

private const val START_TAG = "start"
private const val SAMPLE_TAG = "S"
private const val CHANGE_TAG = "C"
private const val CONDITIONS_TAG = "T"
private const val END_TAG = "end"
private const val NONE = "-"

/** The line that tells the recording was stopped by the player. */
const val RECORDING_END_LINE = "$END_TAG\n"

/**
 * What a performance recording measured, as the crash report knows it: the game process writes the seconds measured
 * to a small file as it goes (ADR 069), so that a crash loses at most the last few of them.
 */
data class RecordingTrace(
    val startedAt: String,
    val fileName: String,
    val batteryStart: Float?,
    val batteryLast: Float?,
    val highestThermalStatus: String?,
    val samples: List<SpeedSample>,
    val changes: List<SettingChange>,
    val stopped: Boolean,
)

/** The beginning of the file of the launch [launchId]: the recording that starts at [startedAt] and its report [fileName]. */
fun recordingStartLines(
    launchId: String,
    startedAt: String,
    fileName: String,
    batteryStart: Float?,
): String = launchHeader(launchId) + fields(START_TAG, startedAt, fileName, optionalText(batteryStart))

/** The seconds and changes measured since the last batch, and the conditions now; one write appends them all. */
fun recordingProgressLines(
    samples: List<SpeedSample>,
    changes: List<SettingChange>,
    battery: Float?,
    highestThermalStatus: String?,
): String {
    val text = StringBuilder()
    for (sample in samples) {
        text.append(
            fields(SAMPLE_TAG, sample.second.toString(), sample.imagesPerSecond.toString(), flag(sample.fastForward)),
        )
    }
    for (change in changes) {
        text.append(fields(CHANGE_TAG, change.second.toString(), change.name, change.from, change.to))
    }
    text.append(fields(CONDITIONS_TAG, optionalText(battery), optionalText(highestThermalStatus)))
    return text.toString()
}

private fun fields(vararg values: String): String = values.joinToString("\t") { onOneLine(it) } + "\n"

private fun optionalText(value: Any?): String {
    if (value == null) {
        return NONE
    }
    return value.toString()
}

private fun flag(on: Boolean): String {
    if (on) {
        return "1"
    }
    return "0"
}

/** The recording of [text] when it is that of the launch [launchId] and has its start line, else null. A cut last line is left out. */
fun parseRecordingTrace(
    text: String,
    launchId: String,
): RecordingTrace? {
    val lines = launchLines(text, launchId) ?: return null
    var started: RecordingTrace? = null
    var batteryLast: Float? = null
    var thermal: String? = null
    var stopped = false
    val samples = mutableListOf<SpeedSample>()
    val changes = mutableListOf<SettingChange>()
    for (line in lines) {
        val parts = line.split('\t')
        when (parts[0]) {
            START_TAG -> started = startOf(parts) ?: started
            SAMPLE_TAG -> sampleOf(parts)?.let { samples.add(it) }
            CHANGE_TAG -> changeOf(parts)?.let { changes.add(it) }
            CONDITIONS_TAG ->
                if (parts.size == 3) {
                    batteryLast = parts[1].toFloatOrNull()
                    thermal = parts[2].takeIf { it != NONE }
                }
            END_TAG -> stopped = true
        }
    }
    val trace = started ?: return null
    return trace.copy(
        batteryLast = batteryLast,
        highestThermalStatus = thermal,
        samples = samples,
        changes = changes,
        stopped = stopped,
    )
}

private fun startOf(parts: List<String>): RecordingTrace? {
    if (parts.size != 4) {
        return null
    }
    return RecordingTrace(parts[1], parts[2], parts[3].toFloatOrNull(), null, null, emptyList(), emptyList(), false)
}

private fun sampleOf(parts: List<String>): SpeedSample? {
    if (parts.size != 4) {
        return null
    }
    val second = parts[1].toIntOrNull() ?: return null
    val speed = parts[2].toIntOrNull() ?: return null
    return SpeedSample(second, speed, parts[3] == "1")
}

private fun changeOf(parts: List<String>): SettingChange? {
    if (parts.size != 5) {
        return null
    }
    val second = parts[1].toIntOrNull() ?: return null
    return SettingChange(second, parts[2], parts[3], parts[4])
}
