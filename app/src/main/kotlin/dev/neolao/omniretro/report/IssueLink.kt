package dev.neolao.omniretro.report

import dev.neolao.omniretro.PROJECT_REPOSITORY
import java.net.URLEncoder

private const val NEW_ISSUE = "https://github.com/$PROJECT_REPOSITORY/issues/new"
private const val PERFORMANCE_PREFIX = "Performance: "
private const val CRASH_PREFIX = "Crash: "
private const val MAX_URL_LENGTH = 6000
private const val MAX_TITLE_CODE_POINTS = 100

/**
 * The address of a new issue of the project, already filled from [storedText], the stored text of the file [fileName]:
 * the beginning of the report, never the whole run, the options nor the engine messages. The player attaches the file.
 * The address is shorter than [MAX_URL_LENGTH] characters whatever the text holds.
 */
fun issueUrl(
    fileName: String,
    storedText: String,
): String {
    val title = issueTitle(storedText)
    val prefix = "$NEW_ISSUE?title=${percentEncoded(title)}&body="
    val tail = "\n\nPlease attach the file $fileName to this issue.\n"
    val head = "What I saw (one short line):\n\n"
    val room = MAX_URL_LENGTH - prefix.length - percentEncoded(head + tail).length
    return prefix + percentEncoded(head + reportSummary(storedText), room) + percentEncoded(tail)
}

/** The lines of [storedText] before the first of the long sections; of a crash report, up to the crashed thread. */
fun reportSummary(storedText: String): String {
    val lines = storedText.lines()
    var longTitles = setOf(WHOLE_RUN_TITLE, OPTIONS_TITLE, CHANGES_TITLE, MESSAGES_TITLE)
    if (reportHeader(lines)?.kind == ReportKind.CRASH) {
        longTitles = setOf(CRASH_ENGINE_TITLE)
    }
    return lines
        .takeWhile { it !in longTitles }
        .joinToString("\n")
        .trimEnd()
}

private fun issueTitle(storedText: String): String {
    val header = reportHeader(storedText.lines())
    if (header == null) {
        return "Performance report"
    }
    var prefix = PERFORMANCE_PREFIX
    if (header.kind == ReportKind.CRASH) {
        prefix = CRASH_PREFIX
    }
    val full = prefix + header.game
    val end = full.offsetByCodePoints(0, minOf(MAX_TITLE_CODE_POINTS, full.codePointCount(0, full.length)))
    return full.substring(0, end)
}

/** UTF-8 percent encoding, whole characters only, stopping before the encoded text passes [maxLength]. */
private fun percentEncoded(
    text: String,
    maxLength: Int = Int.MAX_VALUE,
): String {
    val encoded = StringBuilder()
    var index = 0
    while (index < text.length) {
        val character = String(Character.toChars(text.codePointAt(index)))
        val piece = URLEncoder.encode(character, "UTF-8").replace("+", "%20")
        if (encoded.length + piece.length > maxLength) {
            return encoded.toString()
        }
        encoded.append(piece)
        index += character.length
    }
    return encoded.toString()
}
