package dev.neolao.omniretro.report

/** The time played since the launch of the game; [atLeast] when it is only known to have lasted until its last journal event. */
data class PlayedTime(
    val millis: Long,
    val atLeast: Boolean,
)

/**
 * The time from the launch ([launchedAtMillis], wall clock) to the stop ([stoppedAtMillis]); with no known stop, the time
 * of the last event of [journal], as a minimum; null when neither is known.
 */
fun playedTimeOf(
    launchedAtMillis: Long?,
    stoppedAtMillis: Long?,
    journal: List<JournalEvent>?,
): PlayedTime? {
    if (launchedAtMillis != null && stoppedAtMillis != null) {
        return PlayedTime(stoppedAtMillis - launchedAtMillis, atLeast = false)
    }
    val last = journal?.lastOrNull() ?: return null
    return PlayedTime(last.millis, atLeast = true)
}
