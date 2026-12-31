package dev.neolao.omniretro.cover

private const val REMEMBERED = 200

/**
 * Asks ScreenScraper for a game once, whatever the number of its images wanted: the addresses found are remembered while
 * the process lives, for the latest 200 games. They are never written: they can hold the passwords.
 */
class GameLookups(
    private val ask: suspend (ScreenScraperAccess, String, Long) -> ScreenScraperResult,
) {
    private data class Question(
        val access: ScreenScraperAccess,
        val system: String,
        val crc: Long,
    )

    private val found =
        object : LinkedHashMap<Question, ScreenScraperResult.Found>() {
            override fun removeEldestEntry(eldest: Map.Entry<Question, ScreenScraperResult.Found>): Boolean =
                size > REMEMBERED
        }

    suspend fun lookup(
        access: ScreenScraperAccess,
        system: String,
        crc: Long,
    ): ScreenScraperResult {
        val question = Question(access, system, crc)
        val known = synchronized(found) { found[question] }
        if (known != null) {
            return known
        }
        val result = ask(access, system, crc)
        if (result is ScreenScraperResult.Found) {
            synchronized(found) { found[question] = result }
        }
        return result
    }
}
