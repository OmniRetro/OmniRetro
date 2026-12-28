package dev.neolao.omniretro.report

import dev.neolao.omniretro.PROJECT_REPOSITORY
import java.net.URLEncoder

private const val NEW_ISSUE = "https://github.com/$PROJECT_REPOSITORY/issues/new"
private const val TITLE_PREFIX = "Performance: "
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

/** The lines of [storedText] before the first of the long sections. */
fun reportSummary(storedText: String): String {
    val longTitles = setOf(WHOLE_RUN_TITLE, OPTIONS_TITLE, CHANGES_TITLE, MESSAGES_TITLE)
    return storedText
        .lines()
        .takeWhile { it !in longTitles }
        .joinToString("\n")
        .trimEnd()
}

private fun issueTitle(storedText: String): String {
    val header = reportHeader(storedText.lines())
    if (header == null) {
        return "Performance report"
    }
    val full = TITLE_PREFIX + header.game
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
