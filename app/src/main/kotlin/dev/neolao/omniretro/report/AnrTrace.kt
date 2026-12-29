package dev.neolao.omniretro.report

import java.io.InputStream

/** The threads of the text Android gives for a frozen app, read from [input] as far as [TRACE_LIMIT_BYTES]. */
fun anrThreadsOf(
    input: InputStream,
    maxThreads: Int,
): List<List<String>> {
    val bytes = readLimited(input)
    return anrThreads(String(bytes.data, 0, bytes.size, Charsets.UTF_8), maxThreads)
}

private val THREAD_START = Regex("""^"(.*)" .*""")
private val ABSOLUTE_PATH = Regex("""(?<=\s)/(?:[^\s/]+/)*([^\s/]+)""")
private val KEPT_LINE = Regex("""^\s+(at |native: |- |\(no managed stack frames\)).*""")

/**
 * The threads of [text], the text Android gives for a frozen app, the main thread first, at most [maxThreads]: the thread
 * line then its stack lines, a file path cut to the file name and folders and addresses hidden, a function name kept as
 * it is. The attribute lines, the command line and the header stay out.
 */
fun anrThreads(
    text: String,
    maxThreads: Int,
): List<List<String>> {
    val threads = mutableListOf<MutableList<String>>()
    for (line in text.lines()) {
        if (THREAD_START.matches(line)) {
            threads.add(mutableListOf(onOneLine(line)))
        } else if (threads.isNotEmpty() && KEPT_LINE.matches(line)) {
            threads.last().add(hidePathsAndAddresses(frameLineWithFileName(onOneLine(line))))
        }
    }
    val main = threads.firstOrNull { it.first().startsWith("\"main\" ") }
    val ordered = listOfNotNull(main) + threads.filter { it !== main }
    return ordered.take(maxThreads)
}

/** [line] with each folder path cut to its file name: a function name keeps what it has. */
internal fun frameLineWithFileName(line: String): String = line.replace(ABSOLUTE_PATH, "$1")
