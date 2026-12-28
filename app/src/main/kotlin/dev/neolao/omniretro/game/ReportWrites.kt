package dev.neolao.omniretro.game

import dev.neolao.omniretro.report.ReportWrite
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The writes of one report, one at a time, until the recording ends. */
class ReportWrites {
    private val lock = Mutex()
    private var ended = false
    private var lastWrite: ReportWrite? = null

    /** Runs [action] once the write in progress is over; null, [action] not run, after the end. */
    suspend fun write(action: suspend () -> ReportWrite): ReportWrite? =
        lock.withLock {
            if (ended) {
                return@withLock null
            }
            val written = action()
            lastWrite = written
            written
        }

    /** Waits for the write in progress; no write follows. Whether the last write succeeded, false when none was made. */
    suspend fun end(): Boolean =
        lock.withLock {
            ended = true
            lastWrite == ReportWrite.Written
        }
}
