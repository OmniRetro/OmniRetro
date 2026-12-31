package dev.neolao.omniretro.report

/** How `logcat` must be asked for the lines this file reads. */
val LOGCAT_FORMAT = arrayOf("-v", "threadtime")

/** One line of [LOGCAT_FORMAT]. */
private val LOG_LINE = Regex("""^\d\d-\d\d \d\d:\d\d:\d\d\.\d{3}\s+(\d+)\s+\d+\s+([VDIWEFA])\s+(.+?): (.*)$""")
private val KEPT_TAGS = setOf("Libretro Core", "libretrodroid")
private val KEPT_LEVELS = setOf("W", "E", "F")
private const val FIRST_MESSAGES = 50
private const val LAST_MESSAGES = 150
private const val MAX_MESSAGE_LENGTH = 300
private const val FIRST_DIAGNOSTIC_MESSAGES = 150
private const val LAST_DIAGNOSTIC_MESSAGES = 250

/** The tags a crash report keeps for the dead process: the engine, its C library and the Android runtime. */
private val CRASH_TAGS = KEPT_TAGS + setOf("libc", "AndroidRuntime")

const val CRASH_LOG_LINES = 300

private val ADDRESS = Regex("""[A-Za-z][A-Za-z0-9+.-]*://[^\s"']*""")
private val EMAIL = Regex("""[\w.%+-]+@[\w-]+(\.[\w-]+)+""")

/** The first `/` of a path, or what follows the volume in the id of a document (`primary:Games/x.gb`). */
private val FOLDER_START =
    Regex("""(?<!\w)/(?=[^\s/])|(?<=\b(?:primary|home|raw|[0-9A-F]{4}-[0-9A-F]{4}):)(?=[^\s"')\]}>:])""")

/** A closing bracket ends a path only when no `/` of the same path follows it: `Games (Europe)/x.gb`. */
private val PATH_END =
    Regex("""["'](?!\w)|:(?=\s|\d|$)|[)\]}>](?!/|[^()\[\]{}<>"':/]*[^\s()\[\]{}<>"':/]/)""")
private val FILE_NAME = Regex("""[^/]*\.[A-Za-z0-9]{1,5}""")

/**
 * The warnings and errors of the engine in [logLines], in [LOGCAT_FORMAT], written by the process
 * [processId]: `W message`, a repeated message kept once at its first place with its count, folder paths hidden.
 * Past [FIRST_MESSAGES] and [LAST_MESSAGES] messages together, the first and the last ones are kept.
 */
fun engineMessages(
    logLines: List<String>,
    processId: Int,
): List<String> {
    val counts = LinkedHashMap<String, Int>()
    for (line in logLines) {
        val message = keptMessage(line, processId)
        if (message != null) {
            counts[message] = (counts[message] ?: 0) + 1
        }
    }
    return firstAndLast(counts.map { (message, count) -> countedText(message, count) }, FIRST_MESSAGES, LAST_MESSAGES)
}

private fun firstAndLast(
    messages: List<String>,
    first: Int,
    last: Int,
): List<String> {
    if (messages.size <= first + last) {
        return messages
    }
    val leftOut = messages.size - first - last
    return messages.take(first) + "... $leftOut messages left out ..." + messages.takeLast(last)
}

/**
 * What a diagnostic keeps of [logLines], the log written since the launch of the process [processId]: every message of
 * the engine and the warnings and errors of everything else (a graphics driver), in order, `I tag: message`, folder
 * paths hidden. Past [FIRST_DIAGNOSTIC_MESSAGES] and [LAST_DIAGNOSTIC_MESSAGES] together, the first and the last are kept.
 */
fun diagnosticMessages(
    logLines: List<String>,
    processId: Int,
): List<String> {
    val messages = processMessages(logLines, processId) { level, tag -> tag in CRASH_TAGS || level in KEPT_LEVELS }
    return firstAndLast(messages, FIRST_DIAGNOSTIC_MESSAGES, LAST_DIAGNOSTIC_MESSAGES)
}

/**
 * The last [CRASH_LOG_LINES] lines of the engine, `libc` and `AndroidRuntime` in [logLines] written by the process
 * [processId], at every level, in order, `I tag: message`, folder paths hidden. Repeated lines stay: their order matters.
 */
fun crashEngineMessages(
    logLines: List<String>,
    processId: Int,
): List<String> {
    val messages = processMessages(logLines, processId) { _, tag -> tag in CRASH_TAGS }
    return messages.takeLast(CRASH_LOG_LINES)
}

/** The messages of the process [processId] whose level and tag are [wanted], in order, `I tag: message`, folder paths hidden. */
private fun processMessages(
    logLines: List<String>,
    processId: Int,
    wanted: (level: String, tag: String) -> Boolean,
): List<String> {
    val messages = mutableListOf<String>()
    for (line in logLines) {
        val match = LOG_LINE.matchEntire(line)
        if (match == null) {
            continue
        }
        val (pid, level, tag, text) = match.destructured
        if (pid == processId.toString() && text.isNotBlank() && wanted(level, tag)) {
            messages.add("$level $tag: ${truncated(hidePathsAndAddresses(text))}")
        }
    }
    return messages
}

private val PRIORITY_LETTERS = mapOf(2 to "V", 3 to "D", 4 to "I", 5 to "W", 6 to "E", 7 to "F")

/**
 * The same messages as [crashEngineMessages], from the log lines the tombstone of the process [processId] holds: used
 * when the log of the device gives none.
 */
fun tombstoneEngineMessages(
    logs: List<TombstoneLog>,
    processId: Int,
): List<String> {
    val messages = mutableListOf<String>()
    for (log in logs) {
        if (log.pid == processId && log.tag in CRASH_TAGS && log.message.isNotBlank()) {
            val level = PRIORITY_LETTERS[log.priority] ?: "?"
            messages.add("$level ${log.tag}: ${truncated(hidePathsAndAddresses(log.message.trimEnd()))}")
        }
    }
    return messages.takeLast(CRASH_LOG_LINES)
}

private fun countedText(
    message: String,
    count: Int,
): String {
    if (count == 1) {
        return message
    }
    return "$message (x$count)"
}

private fun keptMessage(
    line: String,
    processId: Int,
): String? {
    val match = LOG_LINE.matchEntire(line) ?: return null
    val (pid, level, tag, text) = match.destructured
    if (pid != processId.toString() || level !in KEPT_LEVELS || tag !in KEPT_TAGS || text.isBlank()) {
        return null
    }
    return "$level ${truncated(hidePathsAndAddresses(text))}"
}

private fun truncated(text: String): String {
    if (text.length <= MAX_MESSAGE_LENGTH) {
        return text
    }
    var end = MAX_MESSAGE_LENGTH
    if (text[end - 1].isHighSurrogate()) {
        end -= 1
    }
    return text.substring(0, end)
}

/**
 * [text] without document addresses (`content://...`), e-mail addresses and folders, too much rather than too little.
 * A path runs from its first `/` to a closing quote or bracket, a colon that ends it or the end of the text, as folder names
 * can hold spaces; it
 * becomes `<folder>`, followed by what comes after its last `/` only when that looks like a file name with an extension.
 */
fun hidePathsAndAddresses(text: String): String {
    val withoutAddresses = text.replace(ADDRESS, "<address>").replace(EMAIL, "<address>")
    val hidden = StringBuilder()
    var from = 0
    while (true) {
        val start = FOLDER_START.find(withoutAddresses, from)
        if (start == null) {
            break
        }
        val end = PATH_END.find(withoutAddresses, start.range.first)?.range?.first ?: withoutAddresses.length
        val path = withoutAddresses.substring(start.range.first, end)
        hidden.append(withoutAddresses, from, start.range.first).append("<folder>").append(fileNameOf(path))
        from = end
    }
    hidden.append(withoutAddresses, from, withoutAddresses.length)
    return hidden.toString()
}

/** `/name` of the last name of [path] when it has an extension, else nothing. */
private fun fileNameOf(path: String): String {
    val name = path.substringAfterLast('/')
    if (FILE_NAME.matches(name)) {
        return "/$name"
    }
    return ""
}
