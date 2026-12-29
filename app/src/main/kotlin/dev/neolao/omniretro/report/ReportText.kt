package dev.neolao.omniretro.report

import java.util.Locale

internal const val UNKNOWN = "unknown"
private val CONTROL_CHARACTERS = Regex("[\\p{Cc}\\u2028\\u2029]")

/** The kind of a report file, which its first line tells. */
enum class ReportKind { PERFORMANCE, CRASH, OTHER }

internal fun onOneLine(text: String): String = text.replace(CONTROL_CHARACTERS, " ")

internal fun decimal(value: Double): String = String.format(Locale.ROOT, "%.1f", value)

internal fun orUnknown(text: String?): String {
    if (text == null) {
        return UNKNOWN
    }
    return onOneLine(text)
}

internal fun celsius(value: Float?): String {
    if (value == null) {
        return UNKNOWN
    }
    return decimal(value.toDouble()) + " °C"
}

internal fun onOff(on: Boolean): String {
    if (on) {
        return "on"
    }
    return "off"
}

internal fun clock(second: Int): String = "${second / 60}:${(second % 60).toString().padStart(2, '0')}"

/** A text from the core or the player on one line, without folder, address or e-mail. */
internal fun safeText(text: String): String = hidePathsAndAddresses(onOneLine(text))

/** The first line of a file the game process writes: the launch it belongs to, so that another launch's file is never read. */
fun launchHeader(launchId: String): String = "#$launchId\n"

/** What follows the header of [text], the file of the launch [launchId]; null for another launch or no header. */
fun launchBody(
    text: String,
    launchId: String,
): String? {
    val header = launchHeader(launchId)
    if (!text.startsWith(header)) {
        return null
    }
    return text.removePrefix(header)
}

/** The complete lines of the body of [text], the file of the launch [launchId]: a last line without an end of line was cut. */
fun launchLines(
    text: String,
    launchId: String,
): List<String>? = launchBody(text, launchId)?.split('\n')?.dropLast(1)
