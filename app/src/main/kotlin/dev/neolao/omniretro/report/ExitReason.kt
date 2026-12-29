package dev.neolao.omniretro.report

import java.io.InputStream

/** What stopped the game, as far as it is known. */
enum class StopKind(
    val text: String,
) {
    NATIVE("native crash"),
    EXCEPTION("Kotlin exception"),
    FROZEN("frozen"),
    ENDED("ended by itself"),
    KILLED("killed by a signal"),
    OUT_OF_MEMORY("killed for lack of memory"),
    UNKNOWN("unknown"),
}

/**
 * The exit reasons of Android (`ApplicationExitInfo`) that mean a game in sight stopped unexpectedly. The first three are
 * also those of a normal end, which a game never leaves with its crash marker.
 */
enum class ExitReason(
    val code: Int,
    val androidName: String,
    val stopKind: StopKind,
) {
    EXIT_SELF(1, "the process ended by itself", StopKind.ENDED),
    SIGNALED(2, "killed by a signal", StopKind.KILLED),
    LOW_MEMORY(3, "killed by Android for lack of memory", StopKind.OUT_OF_MEMORY),
    CRASH(4, "Java exception", StopKind.EXCEPTION),
    CRASH_NATIVE(5, "native crash", StopKind.NATIVE),
    ANR(6, "application not responding", StopKind.FROZEN),
}

/** The unexpected stop that [code] stands for; null for any other reason (a force stop, an update of the app). */
fun exitReasonOf(code: Int): ExitReason? = ExitReason.entries.firstOrNull { it.code == code }

fun exitReasonName(code: Int): String {
    val reason = exitReasonOf(code)
    if (reason == null) {
        return "reason $code"
    }
    return reason.androidName
}

/** [reason] is Android's exit reason, null when it is not known; an exception file found tells an exception either way. */
fun stopKindOf(
    reason: Int?,
    exceptionFound: Boolean,
): StopKind {
    if (reason == null && exceptionFound) {
        return StopKind.EXCEPTION
    }
    if (reason == null) {
        return StopKind.UNKNOWN
    }
    return exitReasonOf(reason)?.stopKind ?: StopKind.UNKNOWN
}

/** What Android recorded of the end of a process; [openTrace] opens the trace of the stop, null when Android kept none. */
class ExitRecord(
    val pid: Int,
    val processName: String,
    val reason: Int,
    val description: String?,
    val importance: Int,
    val timestamp: Long,
    val pss: Long,
    val rss: Long,
    val openTrace: () -> InputStream?,
)

/**
 * The record of the game process [pid] among [records]: a process whose name ends with [processSuffix], not ended before
 * [notBefore] (a pid is reused), the newest.
 */
fun latestGameExit(
    records: List<ExitRecord>,
    processSuffix: String,
    pid: Int,
    notBefore: Long,
): ExitRecord? =
    records
        .filter { it.pid == pid && it.processName.endsWith(processSuffix) && it.timestamp >= notBefore }
        .maxByOrNull { it.timestamp }
