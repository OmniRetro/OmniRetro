package dev.neolao.omniretro.report

data class WrittenCrashReport(
    val launchId: String,
    val fileName: String,
)

/** The small file that remembers on disk that the launch of [report] was reported, so that no other process writes it again. */
fun writtenReportText(report: WrittenCrashReport): String = launchHeader(report.launchId) + report.fileName + "\n"

/** The file name of the report of the launch [launchId] held in [text]; null for another launch or an unreadable text. */
fun parseWrittenReport(
    text: String,
    launchId: String,
): WrittenCrashReport? {
    val name = launchLines(text, launchId)?.firstOrNull()
    if (name.isNullOrBlank()) {
        return null
    }
    return WrittenCrashReport(launchId, name)
}
