package dev.neolao.omniretro.report

/** How many of the last events of the game are told in a crash report. */
const val JOURNAL_KEPT_EVENTS = 60

private const val MAX_EVENT_LENGTH = 200

/** One thing the game did, [millis] after its launch. */
data class JournalEvent(
    val millis: Long,
    val text: String,
)

/** One event as a line of the journal: the text on one line, without folder nor address, cut when long. */
fun journalLine(
    millis: Long,
    text: String,
): String {
    val clean = safeText(text).trim()
    return "$millis\t${clean.take(MAX_EVENT_LENGTH)}\n"
}

/**
 * The last [JOURNAL_KEPT_EVENTS] events of [text], the journal of the launch [launchId]; null for another launch or no
 * header. A line that is cut (no end of line) or malformed is left out: the game may have died while writing it.
 */
fun parseJournal(
    text: String,
    launchId: String,
): List<JournalEvent>? {
    val lines = launchLines(text, launchId) ?: return null
    val events = mutableListOf<JournalEvent>()
    for (line in lines) {
        val millis = line.substringBefore('\t').toLongOrNull()
        if (millis != null && line.contains('\t')) {
            events.add(JournalEvent(millis, line.substringAfter('\t')))
        }
    }
    return events.takeLast(JOURNAL_KEPT_EVENTS)
}

/** More lines than this in the file of a journal and it is rewritten with the last [JOURNAL_KEPT_EVENTS]. */
const val JOURNAL_COMPACTION_LINES = 1_000

/** What to do with the file of the journal for a new line. */
sealed interface JournalStep {
    data class Append(
        val line: String,
    ) : JournalStep

    data class Rewrite(
        val text: String,
    ) : JournalStep
}

/** Decides how each line of the journal of [launchId] reaches its file: appended, or the file rewritten when it grew too long. */
class JournalWriter(
    private val launchId: String,
) {
    private val recent = ArrayDeque<String>()
    private var lineCount = 0

    fun add(line: String): JournalStep {
        recent.addLast(line)
        if (recent.size > JOURNAL_KEPT_EVENTS) {
            recent.removeFirst()
        }
        lineCount += 1
        if (lineCount <= JOURNAL_COMPACTION_LINES) {
            return JournalStep.Append(line)
        }
        lineCount = recent.size
        return JournalStep.Rewrite(launchHeader(launchId) + recent.joinToString(""))
    }
}
