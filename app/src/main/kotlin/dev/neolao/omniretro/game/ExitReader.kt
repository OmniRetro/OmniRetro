package dev.neolao.omniretro.game

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import dev.neolao.omniretro.report.ExitRecord
import dev.neolao.omniretro.report.FROZEN_THREAD_LIMIT
import dev.neolao.omniretro.report.Tombstone
import dev.neolao.omniretro.report.anrThreadsOf
import dev.neolao.omniretro.report.latestGameExit
import dev.neolao.omniretro.report.readTombstone
import kotlinx.coroutines.delay
import java.io.IOException

private const val LOG_TAG = "OmniRetro"
private const val EXIT_WAIT_MILLIS = 3_000L
private const val EXIT_POLL_MILLIS = 250L

/** Reads what Android recorded of the end of the game process (ADR 069): the exit record and the trace of the stop. */
class ExitReader(
    private val context: Context,
) {
    /**
     * The latest record of the game process [pid], waiting for it 3 seconds at most as it may come a moment after the
     * return to the library. Null with a gap told before Android 11, which keeps none, or when none comes.
     */
    suspend fun awaitLatest(
        pid: Int,
        launchedAtMillis: Long,
        gaps: MutableList<String>,
    ): ExitRecord? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            gaps.add("Android keeps no record of why a process stopped before Android 11.")
            return null
        }
        if (pid == 0) {
            gaps.add("The game process is not known: the launch was recorded by an older version.")
            return null
        }
        var waited = 0L
        while (true) {
            val exit = latestGameExit(recordsOf(pid), GAME_PROCESS, pid, launchedAtMillis)
            if (exit != null) {
                return exit
            }
            if (waited >= EXIT_WAIT_MILLIS) {
                gaps.add("Android gave no record of the stop within ${EXIT_WAIT_MILLIS / 1000} seconds.")
                return null
            }
            delay(EXIT_POLL_MILLIS)
            waited += EXIT_POLL_MILLIS
        }
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun recordsOf(pid: Int): List<ExitRecord> {
        val manager = context.getSystemService(ActivityManager::class.java)
        return manager.getHistoricalProcessExitReasons(context.packageName, pid, 0).map { info ->
            ExitRecord(
                info.pid,
                info.processName,
                info.reason,
                info.description,
                info.importance,
                info.timestamp,
                info.pss,
                info.rss,
            ) { info.traceInputStream }
        }
    }

    /** The tombstone of a native crash (Android 12 and later); null with a gap told when it cannot be had. */
    fun nativeTrace(
        exit: ExitRecord,
        gaps: MutableList<String>,
    ): Tombstone? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            gaps.add("Android gives the trace of a native crash from Android 12 only.")
            return null
        }
        try {
            val stream = exit.openTrace()
            if (stream == null) {
                gaps.add("Android kept no trace for this native crash.")
                return null
            }
            return stream.use { readTombstone(it) }
        } catch (failure: IOException) {
            Log.w(LOG_TAG, "Cannot read the trace of the crash", failure)
            gaps.add("The trace of the crash could not be read.")
            return null
        }
    }

    /** The threads of a frozen app, from the text of Android (Android 11 and later); empty with a gap told when there are none. */
    fun frozenThreads(
        exit: ExitRecord,
        gaps: MutableList<String>,
    ): List<List<String>> {
        try {
            val stream = exit.openTrace()
            if (stream == null) {
                gaps.add("Android kept no trace for this freeze.")
                return emptyList()
            }
            return stream.use { anrThreadsOf(it, FROZEN_THREAD_LIMIT) }
        } catch (failure: IOException) {
            Log.w(LOG_TAG, "Cannot read the trace of the freeze", failure)
            gaps.add("The trace of the freeze could not be read.")
            return emptyList()
        }
    }
}
