package dev.neolao.omniretro.report

const val CRASH_REPORT_TITLE = "OmniRetro crash report"
const val STOPPED_PREFIX = "Stopped: "
private const val STOPPED_UNKNOWN_START = "unknown (report written "
const val CRASH_ENGINE_TITLE = "Engine"

/** The length of a crash report, past which what is not essential is cut. */
const val CRASH_REPORT_LIMIT = 200_000

private const val WHAT_HAPPENED_TITLE = "What happened"
private const val CRASHED_THREAD_TITLE = "Crashed thread"
private const val DEVICE_TITLE = "Device"
private const val JOURNAL_TITLE = "Last things done"
private const val RECORDING_TITLE = "Performance recording"
private const val REGISTERS_TITLE = "Registers of the crashed thread"
private const val OTHER_THREADS_TITLE = "Other threads"
private const val LIBRARIES_TITLE = "Libraries"
private const val MAX_OTHER_THREADS = 60
private const val MAX_FRAMES_PER_OTHER_THREAD = 12
private const val MAX_TRACE_LINES = 300
private const val REGISTERS_PER_LINE = 4
private const val RECORDING_KEPT_SECONDS = 1800
private const val KILOBYTES_PER_MEGABYTE = 1024
private const val CUT_LINE_ROOM = 60
private val FRAME_FILE_FOLDERS = Regex(""".*/""")

/** What Android recorded of the end of the game process. The texts are those of the report. */
data class ExitDetails(
    val reason: String,
    val description: String?,
    val importance: String,
    val pssKb: Long,
    val rssKb: Long,
)

/** The state of the device when the report was written, which only a crash report tells. */
data class DeviceState(
    val securityPatch: String?,
    val buildFingerprint: String?,
    val abis: List<String>,
    val totalMemoryMb: Long?,
    val freeMemoryMb: Long?,
    val lowMemory: Boolean?,
    val freeStorageMb: Long?,
    val batteryCelsius: Float?,
    val thermalStatus: String?,
    val locale: String,
)

/**
 * Everything a crash report tells. [gaps] says what is missing and why. A fact that is not known is null: the report
 * says "unknown". [journal] is null when no journal of the launch was found, [recording] null without a performance
 * recording, [recordingReportWritten] telling whether its performance report file exists.
 */
data class CrashReport(
    val stoppedAt: String?,
    val writtenAt: String,
    val title: String,
    val console: String,
    val kind: StopKind,
    val exit: ExitDetails?,
    val played: PlayedTime?,
    val tombstone: Tombstone?,
    val frozenThreads: List<List<String>>,
    val exceptionTrace: String?,
    val gaps: List<String>,
    val facts: GameFacts?,
    val device: DeviceInfo,
    val deviceState: DeviceState,
    val journal: List<JournalEvent>?,
    val recording: RecordingTrace?,
    val recordingReportWritten: Boolean,
    val engineMessages: List<String>,
)

/** Android's name for the importance code of a process: how much the player saw it. */
fun importanceName(importance: Int): String =
    when (importance) {
        100 -> "foreground"
        125 -> "foreground service"
        200 -> "visible"
        230 -> "perceptible"
        300 -> "service"
        400 -> "cached"
        else -> "importance $importance"
    }

/** How many threads of a frozen app are kept. */
const val FROZEN_THREAD_LIMIT = 30

/**
 * The report as plain English text: sections separated by a blank line. What happened, the crashed thread and the engine
 * are never cut; the other sections are cut, the last ones first, when the text would pass [CRASH_REPORT_LIMIT].
 */
fun crashReportText(report: CrashReport): String {
    val essential = listOf(headerLines(report), happenedLines(report), crashedThreadLines(report), engineLines(report))
    val cuttable =
        listOf(
            deviceSection(report),
            journalLines(report.journal),
            recordingLines(report),
            optionsLines(report),
            messageLines(report.engineMessages),
            registerLines(report.tombstone),
            otherThreadLines(report.tombstone),
            libraryLines(report.tombstone),
        )
    val sections = essential.toMutableList()
    var room = CRASH_REPORT_LIMIT - essential.sumOf { sectionLength(it) }
    for (section in cuttable) {
        val kept = cutToRoom(section, room)
        room -= sectionLength(kept)
        sections.add(kept)
    }
    return sections.joinToString("\n\n") { it.joinToString("\n") } + "\n"
}

private fun sectionLength(section: List<String>): Int = section.sumOf { it.length + 1 } + 1

/** [section] without its last lines when it does not fit in [room]; the title stays and a line tells what was left out. */
private fun cutToRoom(
    section: List<String>,
    room: Int,
): List<String> {
    if (sectionLength(section) <= room) {
        return section
    }
    val kept = mutableListOf(section.first())
    var used = sectionLength(kept) + CUT_LINE_ROOM
    for (line in section.drop(1)) {
        if (used + line.length + 1 > room) {
            break
        }
        kept.add(line)
        used += line.length + 1
    }
    kept.add("... ${section.size - kept.size} lines left out ...")
    return kept
}

private fun headerLines(report: CrashReport) =
    listOf(
        CRASH_REPORT_TITLE,
        "$GAME_PREFIX${safeText(report.title)} (${onOneLine(report.console)})",
        stoppedLine(report.stoppedAt, report.writtenAt),
    )

/** The line of the date of the stop; with no exit record the stop is not known, only when the report was written. */
private fun stoppedLine(
    stoppedAt: String?,
    writtenAt: String,
): String {
    if (stoppedAt == null) {
        return "$STOPPED_PREFIX$STOPPED_UNKNOWN_START${onOneLine(writtenAt)})"
    }
    return "$STOPPED_PREFIX${onOneLine(stoppedAt)}"
}

/** The date of a `Stopped:` line text: the stop, or when the report was written when the stop is not known. */
internal fun stoppedDateOf(text: String): String {
    if (text.startsWith(STOPPED_UNKNOWN_START) && text.endsWith(")")) {
        return text.removePrefix(STOPPED_UNKNOWN_START).removeSuffix(")")
    }
    return text
}

private fun happenedLines(report: CrashReport): List<String> {
    val lines = mutableListOf(WHAT_HAPPENED_TITLE, "Kind: ${report.kind.text}")
    val exit = report.exit
    lines += "Android reason: ${orUnknown(exit?.reason)}"
    if (exit?.description != null) {
        lines += "Android description: ${safeText(exit.description)}"
    }
    val tombstone = report.tombstone
    if (report.kind == StopKind.NATIVE || tombstone != null) {
        lines += signalLine(tombstone)
    }
    if (tombstone?.abortMessage != null) {
        lines += "Abort message: ${safeText(tombstone.abortMessage)}"
    }
    if (tombstone != null && tombstone.causes.isNotEmpty()) {
        lines += "Causes:"
        lines += tombstone.causes.map { "  ${safeText(it)}" }
    }
    if (tombstone != null && tombstone.crashDetails.isNotEmpty()) {
        lines += "Crash details:"
        lines += tombstone.crashDetails.map { "  ${safeText(it.first)}: ${safeText(it.second)}" }
    }
    lines += "Time since the launch: ${playedText(report.played)}"
    lines += "App on screen: ${orUnknown(exit?.importance)}"
    lines += "Memory at the end: ${memoryText(exit)}"
    lines += report.gaps.map { "Missing: ${onOneLine(it)}" }
    return lines
}

private fun signalLine(tombstone: Tombstone?): String {
    if (tombstone?.signalName == null) {
        return "Signal: $UNKNOWN"
    }
    var line = "Signal: ${tombstone.signalNumber ?: UNKNOWN} ${onOneLine(tombstone.signalName)}"
    if (tombstone.signalCode != null) {
        line += ", code ${tombstone.signalCode} ${orEmpty(tombstone.signalCodeName)}".trimEnd()
    }
    if (tombstone.faultAddress != null) {
        line += ", fault address 0x${tombstone.faultAddress.toULong().toString(16)}"
    }
    return line
}

private fun orEmpty(text: String?): String = onOneLine(text.orEmpty())

private fun playedText(played: PlayedTime?): String {
    if (played == null) {
        return UNKNOWN
    }
    val time = clock((played.millis / 1000).toInt())
    if (played.atLeast) {
        return "at least $time"
    }
    return time
}

private fun memoryText(exit: ExitDetails?): String {
    if (exit == null) {
        return UNKNOWN
    }
    return "pss ${memorySize(exit.pssKb)}, rss ${memorySize(exit.rssKb)}"
}

/** Android gives 0 when it did not measure the memory of the process. */
private fun memorySize(kilobytes: Long): String {
    if (kilobytes == 0L) {
        return UNKNOWN
    }
    return "${kilobytes / KILOBYTES_PER_MEGABYTE} MB"
}

private fun crashedThreadLines(report: CrashReport): List<String> {
    val tombstone = report.tombstone
    val crashed = tombstone?.crashedThread
    if (crashed != null) {
        return listOf(CRASHED_THREAD_TITLE) + threadLines(crashed, tombstone.architecture, Int.MAX_VALUE) +
            cutNote(tombstone)
    }
    if (report.exceptionTrace != null) {
        return listOf(CRASHED_THREAD_TITLE) + traceLines(report.exceptionTrace)
    }
    if (report.frozenThreads.isNotEmpty()) {
        return listOf(CRASHED_THREAD_TITLE) + report.frozenThreads.flatten()
    }
    return listOf(CRASHED_THREAD_TITLE, "none: no trace of the stop was available")
}

private fun addressDigitsOf(architecture: Architecture?): Int =
    architecture?.addressDigits ?: Architecture.ARM64.addressDigits

private fun cutNote(tombstone: Tombstone): List<String> {
    if (tombstone.complete) {
        return emptyList()
    }
    return listOf("The trace was cut: what could be read is shown.")
}

private fun traceLines(trace: String): List<String> {
    val lines = trace.lines().map { hidePathsAndAddresses(it.filter { c -> !c.isISOControl() || c == '\t' }) }
    if (lines.size <= MAX_TRACE_LINES) {
        return lines
    }
    return lines.take(MAX_TRACE_LINES) + "... ${lines.size - MAX_TRACE_LINES} more lines left out ..."
}

private fun threadLines(
    thread: TombstoneThread,
    architecture: Architecture?,
    maxFrames: Int,
): List<String> {
    val lines = mutableListOf("Thread: ${thread.id} ${safeText(thread.name)}")
    lines += thread.notes.map { "Note: ${safeText(it)}" }
    lines += thread.frames.take(maxFrames).mapIndexed { index, frame -> frameText(index, frame, architecture) }
    if (thread.frames.size > maxFrames) {
        lines += "... ${thread.frames.size - maxFrames} more frames left out ..."
    }
    return lines
}

/** One frame by its fields: the file by its name only, the function as the tombstone gives it. */
private fun frameText(
    index: Int,
    frame: TombstoneFrame,
    architecture: Architecture?,
): String {
    val width = addressDigitsOf(architecture)
    val file = fileNameOf(frame)
    var line = "#${index.toString().padStart(2, '0')} pc ${hexadecimal(frame.relativePc, width)} $file"
    if (frame.functionName.isNotEmpty()) {
        line += " (${onOneLine(frame.functionName)}+${frame.functionOffset})"
    }
    if (frame.buildId.isNotEmpty()) {
        line += " (BuildId: ${onOneLine(frame.buildId)})"
    }
    return line
}

/** [value] as Android prints an address: unsigned, at least [width] digits. */
private fun hexadecimal(
    value: Long,
    width: Int,
): String = value.toULong().toString(16).padStart(width, '0')

private fun fileNameOf(frame: TombstoneFrame): String {
    val name = onOneLine(frame.fileName).replace(FRAME_FILE_FOLDERS, "")
    if (name.isEmpty()) {
        return "<unknown>"
    }
    return name
}

private fun engineLines(report: CrashReport): List<String> {
    val facts = report.facts
    val used = orUnknown(facts?.graphicsApiUsed)
    return listOf(
        CRASH_ENGINE_TITLE,
        "Name: ${orUnknown(facts?.engineName)}",
        "Version: ${orUnknown(facts?.engineVersion)}",
        "Library file: ${orUnknown(facts?.libraryFile)}",
        "Graphics API in use: $used (chosen: ${orUnknown(facts?.graphicsApiChosen)})",
        "Picture: ${orUnknown(facts?.picture)}",
        "Rewind: ${rewindText(facts?.rewindOn)}",
        "Screen refresh rate: ${hertzText(facts?.refreshRateHz)}",
    )
}

private fun rewindText(on: Boolean?): String {
    if (on == null) {
        return UNKNOWN
    }
    return onOff(on)
}

private fun hertzText(hertz: Float?): String {
    if (hertz == null) {
        return UNKNOWN
    }
    return decimal(hertz.toDouble()) + " Hz"
}

private fun deviceSection(report: CrashReport): List<String> {
    val machine = report.deviceState
    val lines = deviceLines(report.device).toMutableList()
    lines += "Android security patch: ${orUnknown(machine.securityPatch)}"
    lines += "Build fingerprint: ${orUnknown(machine.buildFingerprint)}"
    lines += "Supported ABIs: ${onOneLine(machine.abis.joinToString(", "))}"
    lines += "Total memory: ${megabytesText(machine.totalMemoryMb)}"
    lines += "Free memory when the report was written: ${megabytesText(machine.freeMemoryMb)}"
    lines += "Low memory: ${yesNoText(machine.lowMemory)}"
    lines += "Free storage of the app: ${megabytesText(machine.freeStorageMb)}"
    lines += "Battery temperature when the report was written: ${celsius(machine.batteryCelsius)}"
    lines += "Thermal status when the report was written: ${orUnknown(machine.thermalStatus)}"
    lines += "Locale: ${onOneLine(machine.locale)}"
    return lines
}

private fun megabytesText(megabytes: Long?): String {
    if (megabytes == null) {
        return UNKNOWN
    }
    return "$megabytes MB"
}

private fun yesNoText(value: Boolean?): String {
    if (value == null) {
        return UNKNOWN
    }
    if (value) {
        return "yes"
    }
    return "no"
}

private fun journalLines(journal: List<JournalEvent>?): List<String> {
    if (journal == null) {
        return listOf(JOURNAL_TITLE, "none: no journal was found for this launch")
    }
    if (journal.isEmpty()) {
        return listOf(JOURNAL_TITLE, "none: nothing was done yet")
    }
    return listOf(JOURNAL_TITLE) + journal.map { "${clock((it.millis / 1000).toInt())}  ${safeText(it.text)}" }
}

private fun recordingLines(report: CrashReport): List<String> {
    val recording = report.recording
    if (recording == null) {
        return listOf(RECORDING_TITLE, "No performance recording was running.")
    }
    val kept = recording.samples.takeLast(RECORDING_KEPT_SECONDS)
    val lines = mutableListOf(RECORDING_TITLE)
    lines += "Status: ${recordingStatus(recording)}"
    lines += "Started: ${onOneLine(recording.startedAt)}"
    lines += "Performance report file: ${safeText(recording.fileName)} (${writtenText(report.recordingReportWritten)})"
    lines += "Battery temperature at start: ${celsius(recording.batteryStart)}"
    lines += "Last known battery temperature: ${celsius(recording.batteryLast)}"
    lines += "Highest thermal status: ${orUnknown(recording.highestThermalStatus)}"
    lines += "The last $RECORDING_TRACE_SECONDS seconds before the stop may be missing from what follows."
    if (kept.size < recording.samples.size) {
        val left = recording.samples.size - kept.size
        lines += "Only the last $RECORDING_KEPT_SECONDS seconds are shown: the first $left seconds left out."
    }
    lines += ""
    lines += speedLines(kept, report.facts?.announcedFramesPerSecond)
    if (kept.isNotEmpty()) {
        lines += ""
        lines += wholeRunLines(kept)
    }
    lines += ""
    lines += changeLines(recording.changes)
    return lines
}

private fun recordingStatus(recording: RecordingTrace): String {
    if (recording.stopped) {
        return "stopped before the stop"
    }
    return "still running at the stop"
}

private fun writtenText(written: Boolean): String {
    if (written) {
        return "written"
    }
    return "not written"
}

private fun optionsLines(report: CrashReport): List<String> {
    val facts = report.facts
    if (facts == null) {
        return listOf(OPTIONS_TITLE, "none: the game left no facts for this launch")
    }
    return optionLines(facts.options)
}

private fun registerLines(tombstone: Tombstone?): List<String> {
    val registers = tombstone?.crashedThread?.registers.orEmpty()
    if (registers.isEmpty()) {
        return listOf(REGISTERS_TITLE, "none: the trace holds none")
    }
    val width = addressDigitsOf(tombstone?.architecture)
    val rows =
        registers.chunked(REGISTERS_PER_LINE).map { row ->
            row.joinToString("  ") { (name, value) -> "${onOneLine(name)} ${hexadecimal(value, width)}" }
        }
    return listOf(REGISTERS_TITLE) + rows
}

private fun otherThreadLines(tombstone: Tombstone?): List<String> {
    val threads = tombstone?.otherThreads.orEmpty()
    if (threads.isEmpty()) {
        return listOf(OTHER_THREADS_TITLE, "none: the trace holds none")
    }
    val lines = mutableListOf(OTHER_THREADS_TITLE)
    for (thread in threads.take(MAX_OTHER_THREADS)) {
        lines += threadLines(thread, tombstone?.architecture, MAX_FRAMES_PER_OTHER_THREAD)
    }
    if (threads.size > MAX_OTHER_THREADS) {
        lines += "... ${threads.size - MAX_OTHER_THREADS} more threads left out ..."
    }
    return lines
}

/** The files named in the backtraces that are shown, with their build id. */
private fun libraryLines(tombstone: Tombstone?): List<String> {
    if (tombstone == null) {
        return listOf(LIBRARIES_TITLE, "none: no trace of the stop was available")
    }
    val shown =
        listOfNotNull(tombstone.crashedThread).flatMap { it.frames } +
            tombstone.otherThreads
                .take(MAX_OTHER_THREADS)
                .flatMap { it.frames.take(MAX_FRAMES_PER_OTHER_THREAD) }
    val libraries = sortedSetOf<String>()
    for (frame in shown) {
        val name = fileNameOf(frame)
        if (name != "<unknown>") {
            libraries.add("$name: ${orUnknownId(frame.buildId)}")
        }
    }
    if (libraries.isEmpty()) {
        return listOf(LIBRARIES_TITLE, "none")
    }
    return listOf(LIBRARIES_TITLE) + libraries
}

private fun orUnknownId(buildId: String): String {
    if (buildId.isEmpty()) {
        return UNKNOWN
    }
    return onOneLine(buildId)
}
