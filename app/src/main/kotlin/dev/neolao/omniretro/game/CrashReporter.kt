package dev.neolao.omniretro.game

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.util.Log
import dev.neolao.omniretro.report.CrashReport
import dev.neolao.omniretro.report.DeviceState
import dev.neolao.omniretro.report.ExitDetails
import dev.neolao.omniretro.report.ExitRecord
import dev.neolao.omniretro.report.GameFacts
import dev.neolao.omniretro.report.ReportFiles
import dev.neolao.omniretro.report.ReportWrite
import dev.neolao.omniretro.report.StopKind
import dev.neolao.omniretro.report.Tombstone
import dev.neolao.omniretro.report.WrittenCrashReport
import dev.neolao.omniretro.report.crashEngineMessages
import dev.neolao.omniretro.report.crashReportFileName
import dev.neolao.omniretro.report.crashReportText
import dev.neolao.omniretro.report.diagnosticMessages
import dev.neolao.omniretro.report.exitReasonName
import dev.neolao.omniretro.report.fileStamp
import dev.neolao.omniretro.report.importanceName
import dev.neolao.omniretro.report.parseExceptionFile
import dev.neolao.omniretro.report.parseFacts
import dev.neolao.omniretro.report.parseJournal
import dev.neolao.omniretro.report.parseRecordingTrace
import dev.neolao.omniretro.report.parseWrittenReport
import dev.neolao.omniretro.report.playedTimeOf
import dev.neolao.omniretro.report.readableDate
import dev.neolao.omniretro.report.reportsDirOf
import dev.neolao.omniretro.report.stopKindOf
import dev.neolao.omniretro.report.tombstoneEngineMessages
import dev.neolao.omniretro.report.writtenReportText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException
import java.util.Locale

private const val LOG_TAG = "OmniRetro"
private const val BYTES_PER_MEGABYTE = 1024L * 1024L

/** What the game process left for one launch, read as text: small files, read at once before a new game erases them. */
private class Evidence(
    val facts: String?,
    val journal: String?,
    val recording: String?,
    val exception: String?,
    /** The log a diagnostic kept, empty without one. */
    val engineLog: List<String>,
)

private fun readEvidence(files: GameTraceFiles) =
    Evidence(
        textOrNull(files.facts),
        textOrNull(files.journal),
        textOrNull(files.recording),
        textOrNull(files.exception),
        files.engineLogLines(),
    )

private fun textOrNull(file: File): String? {
    try {
        return file.readText()
    } catch (_: IOException) {
        return null
    }
}

/**
 * Writes the crash report of a game that stopped unexpectedly, the first time the library sees it (ADR 069). The files of
 * the game process are read at once, so that a game started again may erase them; the rest is done off the main thread.
 * One report per launch, even when the library process is started again: the report written is remembered on disk.
 */
class CrashReporter(
    private val context: Context,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val reportedLaunchIds = mutableSetOf<String>()
    private val files = gameTraceFiles(context.filesDir)
    private val reader = ExitReader(context)
    private val lastReportFlow = MutableStateFlow<WrittenCrashReport?>(null)

    val lastReport: StateFlow<WrittenCrashReport?> get() = lastReportFlow

    /** Drops the last report when its file is gone: the player may have deleted it. */
    fun forgetDeleted() {
        val last = lastReportFlow.value
        if (last != null && !File(reportsDirOf(context.filesDir), last.fileName).exists()) {
            lastReportFlow.value = null
        }
    }

    /** Starts the report of [marker]'s launch unless it was already written or started; call it from the main thread. */
    fun report(marker: CrashMarker) {
        if (!reportedLaunchIds.add(marker.launchId)) {
            return
        }
        val earlier = writtenEarlier(marker.launchId)
        if (earlier != null) {
            lastReportFlow.value = earlier
            return
        }
        val evidence = readEvidence(files)
        scope.launch {
            try {
                write(marker, evidence)
            } catch (failure: Exception) {
                // Whatever the trace holds, the report of a crash must never stop the library too.
                Log.w(LOG_TAG, "Cannot write the crash report of ${marker.saveBaseName}", failure)
            }
        }
    }

    /** The report an earlier process of the library wrote for [launchId], when its file is still there. */
    private fun writtenEarlier(launchId: String): WrittenCrashReport? {
        val text = textOrNull(files.reported) ?: return null
        val written = parseWrittenReport(text, launchId) ?: return null
        if (!File(reportsDirOf(context.filesDir), written.fileName).exists()) {
            return null
        }
        return written
    }

    private suspend fun write(
        marker: CrashMarker,
        evidence: Evidence,
    ) {
        val launchId = marker.launchId
        val facts = evidence.facts?.let { parseFacts(it, launchId) }
        val exceptionTrace = evidence.exception?.let { parseExceptionFile(it, launchId) }
        val journal = evidence.journal?.let { parseJournal(it, launchId) }
        val recording = evidence.recording?.let { parseRecordingTrace(it, launchId) }
        val gaps = mutableListOf<String>()
        val exit = reader.awaitLatest(marker.pid, facts?.launchedAtMillis ?: 0L, gaps)
        val kind = stopKindOf(exit?.reason, exceptionTrace != null)
        val tombstone = nativeTraceOf(kind, exit, gaps)
        val frozenThreads = frozenThreadsOf(kind, exit, gaps)
        val reports = ReportFiles(reportsDirOf(context.filesDir))
        val stoppedAtMillis = exit?.timestamp
        val writtenAtMillis = System.currentTimeMillis()
        val report =
            CrashReport(
                stoppedAt = stoppedAtMillis?.let { readableDate(it) },
                writtenAt = readableDate(writtenAtMillis),
                title = marker.shownName,
                console = englishSystemName(context, marker.system),
                kind = kind,
                exit = exit?.let { exitDetails(it) },
                played = playedTimeOf(facts?.launchedAtMillis, stoppedAtMillis, journal),
                tombstone = tombstone,
                frozenThreads = frozenThreads,
                exceptionTrace = exceptionTrace,
                gaps = gaps + missingFacts(facts, evidence),
                facts = facts,
                device = deviceInfo(context),
                deviceState = deviceState(context),
                journal = journal,
                recording = recording,
                recordingReportWritten = recording != null && reports.read(recording.fileName) != null,
                engineMessages = engineMessagesOf(marker.pid, evidence.engineLog, tombstone),
            )
        val nameMillis = stoppedAtMillis ?: writtenAtMillis
        val name = crashReportFileName(fileStamp(nameMillis))
        val result = reports.write(name, crashReportText(report))
        if (result is ReportWrite.Failed) {
            // The player is not told: the message has already been read and there is nothing to offer in its place.
            Log.w(LOG_TAG, "Cannot write the crash report", result.cause)
            return
        }
        reports.deleteOldCrashReports()
        val written = WrittenCrashReport(launchId, name)
        remember(written)
        lastReportFlow.value = written
    }

    /** Remembers on disk that [written] was written, best effort: without it another process may write the report again. */
    private fun remember(written: WrittenCrashReport) {
        try {
            files.reported.writeText(writtenReportText(written))
        } catch (failure: IOException) {
            Log.w(LOG_TAG, "Cannot remember the crash report", failure)
        }
    }

    private fun nativeTraceOf(
        kind: StopKind,
        exit: ExitRecord?,
        gaps: MutableList<String>,
    ): Tombstone? {
        if (kind != StopKind.NATIVE || exit == null) {
            return null
        }
        return reader.nativeTrace(exit, gaps)
    }

    private fun frozenThreadsOf(
        kind: StopKind,
        exit: ExitRecord?,
        gaps: MutableList<String>,
    ): List<List<String>> {
        if (kind != StopKind.FROZEN || exit == null) {
            return emptyList()
        }
        return reader.frozenThreads(exit, gaps)
    }

    private fun missingFacts(
        facts: GameFacts?,
        evidence: Evidence,
    ): List<String> {
        val gaps = mutableListOf<String>()
        if (facts == null) {
            gaps.add("The game left no facts for this launch (it stopped before the first image or the file is gone).")
        }
        if (evidence.journal == null) {
            gaps.add("The game left no journal for this launch.")
        }
        return gaps
    }

    private fun exitDetails(exit: ExitRecord) =
        ExitDetails(exitReasonName(exit.reason), exit.description, importanceName(exit.importance), exit.pss, exit.rss)

    private suspend fun engineMessagesOf(
        pid: Int,
        keptLog: List<String>,
        tombstone: Tombstone?,
    ): List<String> {
        val kept = diagnosticMessages(keptLog, pid)
        if (kept.isNotEmpty()) {
            return kept
        }
        val lines = logLines()
        if (lines != null) {
            val fromDevice = crashEngineMessages(lines, pid)
            if (fromDevice.isNotEmpty()) {
                return fromDevice
            }
        }
        return tombstoneEngineMessages(tombstone?.logs.orEmpty(), pid)
    }

    private fun deviceState(context: Context): DeviceState {
        val memory = ActivityManager.MemoryInfo()
        context.getSystemService(ActivityManager::class.java).getMemoryInfo(memory)
        val thermal = thermalStatus(context)
        return DeviceState(
            securityPatch = Build.VERSION.SECURITY_PATCH,
            buildFingerprint = Build.FINGERPRINT,
            abis = Build.SUPPORTED_ABIS.toList(),
            totalMemoryMb = memory.totalMem / BYTES_PER_MEGABYTE,
            freeMemoryMb = memory.availMem / BYTES_PER_MEGABYTE,
            lowMemory = memory.lowMemory,
            freeStorageMb = context.filesDir.usableSpace / BYTES_PER_MEGABYTE,
            batteryCelsius = batteryCelsius(context),
            thermalStatus = thermal?.let { thermalStatusName(it) },
            locale = Locale.getDefault().toLanguageTag(),
        )
    }
}
