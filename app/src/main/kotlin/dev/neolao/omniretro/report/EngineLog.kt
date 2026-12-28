package dev.neolao.omniretro.report

private val LOG_LINE = Regex("""^\d\d-\d\d \d\d:\d\d:\d\d\.\d{3}\s+(\d+)\s+\d+\s+([VDIWEFA])\s+(.+?): (.*)$""")
private val KEPT_TAGS = setOf("Libretro Core", "libretrodroid")
private val KEPT_LEVELS = setOf("W", "E", "F")
private const val FIRST_MESSAGES = 50
private const val LAST_MESSAGES = 150
private const val MAX_MESSAGES = FIRST_MESSAGES + LAST_MESSAGES
private const val MAX_MESSAGE_LENGTH = 300

private val ADDRESS = Regex("""[A-Za-z][A-Za-z0-9+.-]*://[^\s"']*""")
private val EMAIL = Regex("""[\w.%+-]+@[\w-]+(\.[\w-]+)+""")
private val FOLDER_START = Regex("""(?<!\w)/(?=[^\s/])""")
private val PATH_END = Regex("""["'](?!\w)|:(?=\s|\d|$)|[)\]}>]""")
private val FILE_NAME = Regex("""[^/]*\.[A-Za-z0-9]{1,5}""")

/**
 * The warnings and errors of the engine in [logLines], the output of `logcat -v threadtime`, written by the process
 * [processId]: `W message`, a repeated message kept once at its first place with its count, folder paths hidden.
 * Past [MAX_MESSAGES] messages, the first and the last ones are kept.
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
    val messages = counts.map { (message, count) -> countedText(message, count) }
    if (messages.size <= MAX_MESSAGES) {
        return messages
    }
    val leftOut = messages.size - FIRST_MESSAGES - LAST_MESSAGES
    return messages.take(FIRST_MESSAGES) + "... $leftOut messages left out ..." + messages.takeLast(LAST_MESSAGES)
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
