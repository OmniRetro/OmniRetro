package dev.neolao.omniretro.report

const val KEPT_CRASH_REPORTS = 20

/** The crash reports among [names] that are older than the newest [KEPT_CRASH_REPORTS]. */
fun crashReportsToDelete(names: List<String>): List<String> =
    names
        .filter { CRASH_REPORT_NAME.matches(it) }
        .sortedDescending()
        .drop(KEPT_CRASH_REPORTS)
