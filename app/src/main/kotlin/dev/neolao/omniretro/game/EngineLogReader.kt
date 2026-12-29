package dev.neolao.omniretro.game

import dev.neolao.omniretro.report.LOGCAT_FORMAT
import dev.neolao.omniretro.report.engineMessages
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException

private const val LOG_TIMEOUT_MILLIS = 2_000L
private const val LOG_UNREADABLE = "The engine log could not be read."

/** The engine messages of this process, or one line saying the log could not be read. */
suspend fun engineLog(): List<String> {
    val lines = logLines()
    if (lines == null) {
        return listOf(LOG_UNREADABLE)
    }
    return engineMessages(lines, android.os.Process.myPid())
}

/** The lines of the log Android gives this app, null when they cannot be read within [LOG_TIMEOUT_MILLIS]. */
internal suspend fun logLines(): List<String>? =
    coroutineScope {
        val logcat =
            try {
                ProcessBuilder("logcat", "-d", *LOGCAT_FORMAT).redirectErrorStream(true).start()
            } catch (_: IOException) {
                return@coroutineScope null
            }
        // The output is read whole as it comes: a full pipe would block logcat.
        val reading =
            async(Dispatchers.IO) {
                try {
                    logcat.inputStream.bufferedReader().readLines()
                } catch (_: IOException) {
                    null
                }
            }
        try {
            withTimeoutOrNull(LOG_TIMEOUT_MILLIS) { reading.await() }
        } finally {
            // Closing the streams ends a read that is stuck, whatever the process does.
            logcat.inputStream.close()
            logcat.outputStream.close()
            logcat.errorStream.close()
            logcat.destroy()
        }
    }
