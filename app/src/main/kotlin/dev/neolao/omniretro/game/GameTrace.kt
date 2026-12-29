package dev.neolao.omniretro.game

import android.os.SystemClock
import android.util.Log
import dev.neolao.omniretro.report.GameFacts
import dev.neolao.omniretro.report.JournalEvent
import dev.neolao.omniretro.report.JournalStep
import dev.neolao.omniretro.report.JournalWriter
import dev.neolao.omniretro.report.LOGCAT_FORMAT
import dev.neolao.omniretro.report.exceptionFileText
import dev.neolao.omniretro.report.factsText
import dev.neolao.omniretro.report.journalLine
import dev.neolao.omniretro.report.launchHeader
import java.io.File
import java.io.IOException
import java.util.concurrent.Executors

private const val LOG_TAG = "OmniRetro"
private const val FACTS_NAME = "game-facts.properties"
private const val JOURNAL_NAME = "game-journal.log"
private const val RECORDING_NAME = "game-recording.log"
private const val EXCEPTION_NAME = "game-exception.txt"
private const val REPORTED_NAME = "game-crash-report.txt"
private const val ENGINE_LOG_NAME = "game-engine.log"
private const val ENGINE_LOG_KILOBYTES = "1024"
private const val MAX_START_STEPS = 30

/** The files the game process leaves next to the crash marker for the crash report (ADR 069). */
data class GameTraceFiles(
    val facts: File,
    val journal: File,
    val recording: File,
    val exception: File,
    /** Which report was written for the launch, so that no other process of the library writes it again. */
    val reported: File,
    /** With a diagnostic only: the log since the launch, and its older half once it has grown. */
    val engineLog: File,
    val olderEngineLog: File,
) {
    /** The lines of the log a diagnostic kept, in order; empty without one. */
    fun engineLogLines(): List<String> = linesOf(olderEngineLog) + linesOf(engineLog)

    private fun linesOf(file: File): List<String> {
        try {
            return file.readLines()
        } catch (_: IOException) {
            return emptyList()
        }
    }
}

fun gameTraceFiles(dir: File) =
    GameTraceFiles(
        File(dir, FACTS_NAME),
        File(dir, JOURNAL_NAME),
        File(dir, RECORDING_NAME),
        File(dir, EXCEPTION_NAME),
        File(dir, REPORTED_NAME),
        File(dir, ENGINE_LOG_NAME),
        File(dir, "$ENGINE_LOG_NAME.1"),
    )

/**
 * What the game process leaves for the crash report while it lives: its facts, a journal of what was done and, with a
 * performance recording, the seconds measured. The files of the launch before are erased first. Every write is best
 * effort, off the calling thread, in order: a failure is logged and never reaches the game. A [diagnostic] also keeps
 * the log of the process from its start and the first steps of the game.
 */
class GameTrace(
    dir: File,
    val launchId: String,
    val diagnostic: Boolean,
) {
    private val files = gameTraceFiles(dir)
    private val started = SystemClock.elapsedRealtime()
    private val journal = JournalWriter(launchId)
    private val startSteps = mutableListOf<JournalEvent>()

    @Volatile
    private var logKeeper: Process? = null
    private val writer =
        Executors.newSingleThreadExecutor { task -> Thread(task, "game-trace").apply { isDaemon = true } }

    /** Wall clock time of the launch, in milliseconds. */
    val launchedAtMillis = System.currentTimeMillis()

    init {
        liveTrace = this
        submit("start the journal") {
            files.exception.delete()
            files.reported.delete()
            files.facts.delete()
            files.recording.delete()
            files.engineLog.delete()
            files.olderEngineLog.delete()
            files.journal.writeText(launchHeader(launchId))
        }
        if (diagnostic) {
            submit("keep the engine log") { logKeeper = keepEngineLog() }
        }
    }

    /** Android's own tool writes the file: what the engine says last is written even though this process is dying. */
    private fun keepEngineLog(): Process =
        ProcessBuilder(
            "logcat",
            *LOGCAT_FORMAT,
            "-f",
            files.engineLog.path,
            "-r",
            ENGINE_LOG_KILOBYTES,
            "-n",
            "1",
        ).start()

    /** Ends what a diagnostic left running; call it as the game closes. */
    fun close() {
        logKeeper?.destroy()
    }

    /** What the log kept by a diagnostic holds so far, empty without one; reads files. */
    fun engineLogLines(): List<String> {
        if (!diagnostic) {
            return emptyList()
        }
        return files.engineLogLines()
    }

    /** The first things the game did, for the report of a diagnostic; empty without one. Main thread, like [event]. */
    fun startSteps(): List<JournalEvent> = startSteps.toList()

    /** Notes one thing the game did, with the time since the launch. */
    fun event(text: String) {
        val millis = SystemClock.elapsedRealtime() - started
        if (diagnostic && startSteps.size < MAX_START_STEPS) {
            startSteps.add(JournalEvent(millis, text))
        }
        val line = journalLine(millis, text)
        submit("write the journal") { appendToJournal(line) }
    }

    fun writeFacts(facts: GameFacts) {
        val text = factsText(facts)
        submit("write the facts") { replace(files.facts, text) }
    }

    /** Starts the file of a performance recording; [startLines] come from `recordingStartLines`. */
    fun startRecording(startLines: String) {
        submit("start the recording file") { files.recording.writeText(startLines) }
    }

    /** Appends [lines] to the file of the performance recording. */
    fun appendRecording(lines: String) {
        submit("write the recording file") { files.recording.appendText(lines) }
    }

    private fun appendToJournal(line: String) {
        when (val step = journal.add(line)) {
            is JournalStep.Append -> files.journal.appendText(step.line)
            is JournalStep.Rewrite -> replace(files.journal, step.text)
        }
    }

    private fun replace(
        target: File,
        text: String,
    ) {
        val temporary = File(target.path + ".tmp")
        temporary.writeText(text)
        if (!temporary.renameTo(target)) {
            throw IOException("Cannot replace ${target.name}")
        }
    }

    private fun submit(
        what: String,
        work: () -> Unit,
    ) {
        writer.execute {
            try {
                work()
            } catch (failure: Exception) {
                // Whatever goes wrong, a trace for the crash report must never stop the game.
                Log.w(LOG_TAG, "Cannot $what for the crash report", failure)
            }
        }
    }

    /** Writes the exception that is killing the process, on the spot: the process has no time left. */
    private fun writeException(failure: Throwable) {
        try {
            files.exception.writeText(exceptionFileText(launchId, failure))
        } catch (writeFailure: Exception) {
            Log.w(LOG_TAG, "Cannot write the exception for the crash report", writeFailure)
        }
    }

    companion object {
        @Volatile
        private var liveTrace: GameTrace? = null

        private var installed = false

        /** Once per process: an exception no one caught is written down, then the previous handler ends the process as before. */
        fun installExceptionHandler() {
            if (installed) {
                return
            }
            installed = true
            val previous = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, failure ->
                try {
                    liveTrace?.writeException(failure)
                } finally {
                    previous?.uncaughtException(thread, failure)
                }
            }
        }
    }
}
