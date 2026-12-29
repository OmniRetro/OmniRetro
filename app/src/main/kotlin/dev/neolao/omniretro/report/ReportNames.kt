package dev.neolao.omniretro.report

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val PERFORMANCE_PREFIX = "performance-"
private const val CRASH_PREFIX = "crash-"
private const val STAMP_PATTERN = """\d{8}-\d{6}"""
private val STAMP = Regex(STAMP_PATTERN)

/** The names of the crash report files, which the date in the name orders. */
val CRASH_REPORT_NAME = Regex("""$CRASH_PREFIX$STAMP_PATTERN\.txt""")

/** The name of the report file of the recording started at [stamp], `yyyyMMdd-HHmmss`. */
fun performanceReportFileName(stamp: String): String = fileNamed(PERFORMANCE_PREFIX, stamp)

/** The name of the crash report file of the stop at [stamp], `yyyyMMdd-HHmmss`. */
fun crashReportFileName(stamp: String): String = fileNamed(CRASH_PREFIX, stamp)

private fun fileNamed(
    prefix: String,
    stamp: String,
): String {
    require(STAMP.matches(stamp)) { "Not a yyyyMMdd-HHmmss date: $stamp" }
    return "$prefix$stamp.txt"
}

// A format is built at each call: SimpleDateFormat is not thread safe and reports are written from several threads.

/** [millis] as it is written in a report file name, `yyyyMMdd-HHmmss`. */
fun fileStamp(millis: Long): String = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(Date(millis))

/** [millis] as a report states a date. */
fun readableDate(millis: Long): String = SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.ROOT).format(Date(millis))
