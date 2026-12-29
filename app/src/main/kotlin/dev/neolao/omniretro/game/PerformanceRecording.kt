package dev.neolao.omniretro.game

import android.content.Context
import android.os.Process
import dev.neolao.omniretro.options.CoreOption
import dev.neolao.omniretro.report.Conditions
import dev.neolao.omniretro.report.GameInfo
import dev.neolao.omniretro.report.PerformanceReport
import dev.neolao.omniretro.report.RECORDING_END_LINE
import dev.neolao.omniretro.report.ReportFiles
import dev.neolao.omniretro.report.ReportWrite
import dev.neolao.omniretro.report.diagnosticMessages
import dev.neolao.omniretro.report.fileStamp
import dev.neolao.omniretro.report.performanceReportFileName
import dev.neolao.omniretro.report.performanceReportText
import dev.neolao.omniretro.report.readableDate
import dev.neolao.omniretro.report.recordingProgressLines
import dev.neolao.omniretro.report.recordingStartLines
import dev.neolao.omniretro.report.reportsDirOf
import dev.neolao.omniretro.report.secondsBetweenTraces
import dev.neolao.omniretro.rom.graphicsApiInUse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What the core said about itself the last time it was asked; null for what it never said. */
private data class CoreReading(
    val name: String? = null,
    val version: String? = null,
    val graphicsApi: String? = null,
    val framesPerSecond: Double? = null,
    val declared: List<CoreOption> = emptyList(),
    val current: Map<String, String> = emptyMap(),
)

/**
 * One performance recording of a game (ADR 066): the seconds measured, the settings that changed meanwhile, and the
 * report file written again each time the game stops running. Everything but the file work runs on the main thread.
 */
class PerformanceRecording private constructor(
    private val context: Context,
    private val session: CoreSession,
    private val system: String,
    private val gameTitle: String,
    private val trace: GameTrace,
) {
    private val startedAtMillis = System.currentTimeMillis()
    private val fileName = performanceReportFileName(fileStamp(startedAtMillis))
    private val files = ReportFiles(reportsDirOf(context.filesDir))
    private val log = SpeedLog()
    private val changes = SettingsChangeLog()
    private val thermal = HighestThermalStatus()
    private val batteryStartCelsius = batteryCelsius(context)
    private val device = deviceInfo(context)
    private val console = englishSystemName(context, system)
    private val writes = ReportWrites()
    private var reading = CoreReading()
    private var tracedSamples = 0
    private var tracedChanges = 0

    /**
     * Measuring starts again, at the first second of play or after a pause: the settings are looked at, so that a change
     * made meanwhile is dated right.
     */
    suspend fun startMeasuring(
        picture: String,
        fastForward: Boolean,
    ) {
        log.begin(fastForward)
        readCore()
        lookAtSettings(picture)
    }

    /** One more second played; null when the core gave no speed for it. */
    fun addSample(
        imagesPerSecond: Int?,
        fastForwardAtEnd: Boolean,
    ) {
        log.add(imagesPerSecond, fastForwardAtEnd)
        recordThermalStatus()
        if (log.secondCount - tracedSamples >= secondsBetweenTraces(log.secondCount)) {
            traceProgress()
        }
    }

    /**
     * Writes the report as it stands, the file work off the main thread; null when the recording has [end]ed. With
     * [askCore] false the core is not asked, which an engine that failed cannot answer: the last reading is used.
     */
    suspend fun write(
        picture: String,
        rewindOn: Boolean,
        askCore: Boolean,
    ): ReportWrite? =
        writes.write {
            if (askCore) {
                readCore()
            }
            lookAtSettings(picture)
            recordThermalStatus()
            val report = report(picture, rewindOn, engineMessagesNow())
            withContext(Dispatchers.IO) { files.write(fileName, performanceReportText(report)) }
        }

    /** Waits for the write in progress; no write follows. Whether the last write succeeded. */
    suspend fun end(): Boolean {
        traceProgress()
        trace.appendRecording(RECORDING_END_LINE)
        return writes.end()
    }

    /** Hands the seconds and changes measured since the last time to the crash report's file, and the conditions now. */
    private fun traceProgress() {
        val samples = log.samples
        val seen = changes.changes
        trace.appendRecording(
            recordingProgressLines(
                samples.drop(tracedSamples),
                seen.drop(tracedChanges),
                batteryCelsius(context),
                thermal.name(),
            ),
        )
        tracedSamples = samples.size
        tracedChanges = seen.size
    }

    private fun startTrace() {
        trace.startRecording(
            recordingStartLines(trace.launchId, readableDate(startedAtMillis), fileName, batteryStartCelsius),
        )
    }

    /** With a diagnostic, everything the engine said since the launch; else what the log of the device still holds. */
    private suspend fun engineMessagesNow(): List<String> {
        val kept = withContext(Dispatchers.IO) { trace.engineLogLines() }
        if (kept.isEmpty()) {
            return engineLog()
        }
        return diagnosticMessages(kept, Process.myPid())
    }

    private fun report(
        picture: String,
        rewindOn: Boolean,
        engineMessages: List<String>,
    ): PerformanceReport {
        val game =
            GameInfo(
                gameTitle,
                console,
                reading.name,
                reading.version,
                reading.graphicsApi,
                reading.framesPerSecond,
            )
        val conditions =
            Conditions(
                screenRefreshRateHz = screenRefreshRateHz(context),
                picture = picture,
                rewindOn = rewindOn,
                batterySaverOn = batterySaverOn(context),
                batteryStartCelsius = batteryStartCelsius,
                batteryEndCelsius = batteryCelsius(context),
                highestThermalStatus = thermal.name(),
            )
        return PerformanceReport(
            readableDate(startedAtMillis),
            device,
            game,
            conditions,
            log.samples,
            changedOptions(reading.declared, reading.current),
            changes.changes,
            engineMessages,
            trace.startSteps(),
        )
    }

    /** Asks the core again; what it does not answer keeps its last reading. */
    private suspend fun readCore() {
        var next = reading
        val facts = session.coreFacts()
        if (facts != null) {
            next =
                next.copy(
                    name = facts.name,
                    version = facts.version,
                    framesPerSecond = facts.framesPerSecond.takeIf { it > 0 },
                )
        }
        val vulkanActive = session.isVulkanActive()
        if (vulkanActive != null) {
            next = next.copy(graphicsApi = graphicsApiInUse(vulkanActive).label)
        }
        val variables = session.variables()
        if (variables.isNotEmpty()) {
            next = next.copy(declared = declaredOptions(variables), current = currentValues(variables))
        }
        reading = next
    }

    private fun lookAtSettings(picture: String) {
        changes.look(log.secondCount, trackedSettings(reading.declared, reading.current, picture))
    }

    private fun recordThermalStatus() {
        val status = thermalStatus(context)
        if (status != null) {
            thermal.record(status)
        }
    }

    companion object {
        /** Starts a recording of [gameTitle], reading the core now: call it while the core is idle or still loading. */
        suspend fun start(
            context: Context,
            session: CoreSession,
            system: String,
            gameTitle: String,
            trace: GameTrace,
        ): PerformanceRecording {
            val recording =
                PerformanceRecording(context.applicationContext, session, system, gameTitle, trace)
            recording.startTrace()
            recording.readCore()
            return recording
        }
    }
}
