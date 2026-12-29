package dev.neolao.omniretro.report

/** The file the uncaught exception handler of the game process writes: the launch, then the full stack trace. */
fun exceptionFileText(
    launchId: String,
    failure: Throwable,
): String = launchHeader(launchId) + failure.stackTraceToString()

/** The stack trace of [text] when it is the file of the launch [launchId]; null for another launch or an empty file. */
fun parseExceptionFile(
    text: String,
    launchId: String,
): String? {
    val trace = launchBody(text, launchId)?.trim()
    if (trace.isNullOrEmpty()) {
        return null
    }
    return trace
}
