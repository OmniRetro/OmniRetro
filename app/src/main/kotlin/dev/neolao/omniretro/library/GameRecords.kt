package dev.neolao.omniretro.library

private const val MAX_HISTORY = 50
private const val KEY_SEPARATOR = ':'
private const val LINE_SEPARATOR = '\n'
private const val TIME_SEPARATOR = '='

/** A game by its system and the CRC32 of its content, so a moved or renamed file keeps its records. */
data class GameKey(
    val system: String,
    val crc: Long,
) {
    /** The stored form "system:crc8hex". */
    val text: String get() = "$system$KEY_SEPARATOR${crcText(crc)}"
}

val Game.key: GameKey get() = GameKey(system, crc)

/**
 * What is kept per game besides the files: the favorites, the launch [history], newest first, and when each game was
 * last launched ([launchedAt], in milliseconds since 1970; a game launched only by an older version has none).
 */
data class GameRecords(
    val favorites: Set<GameKey> = emptySet(),
    val history: List<GameKey> = emptyList(),
    val launchedAt: Map<GameKey, Long> = emptyMap(),
) {
    fun toggleFavorite(key: GameKey): GameRecords {
        if (key in favorites) {
            return copy(favorites = favorites - key)
        }
        return copy(favorites = favorites + key)
    }

    /** Puts [key], launched at [time], first in the history, once, keeping the [MAX_HISTORY] latest; its [time] stays after it leaves the history. */
    fun recordLaunch(
        key: GameKey,
        time: Long,
    ): GameRecords =
        copy(
            history = (listOf(key) + (history - key)).take(MAX_HISTORY),
            launchedAt = launchedAt + (key to time),
        )
}

/** The texts a [GameRecords] is stored as, one key per line; a line of [launchTimes] is a key and its time. */
data class StoredRecords(
    val favorites: String,
    val history: String,
    val launchTimes: String,
)

fun encodeRecords(records: GameRecords): StoredRecords =
    StoredRecords(
        records.favorites.joinToString("$LINE_SEPARATOR") { it.text },
        records.history.joinToString("$LINE_SEPARATOR") { it.text },
        records.launchedAt.entries.joinToString("$LINE_SEPARATOR") { "${it.key.text}$TIME_SEPARATOR${it.value}" },
    )

/** The records of [stored]; each garbled line is passed to [onSkipped] and dropped, the valid ones are kept. */
fun decodeRecords(
    stored: StoredRecords,
    onSkipped: (String) -> Unit,
): GameRecords {
    val favorites = decodeKeys(stored.favorites, onSkipped)
    val history = decodeKeys(stored.history, onSkipped).distinct().take(MAX_HISTORY)
    return GameRecords(favorites.toSet(), history, decodeTimes(stored.launchTimes, onSkipped))
}

private fun decodeTimes(
    text: String,
    onSkipped: (String) -> Unit,
): Map<GameKey, Long> {
    val times = LinkedHashMap<GameKey, Long>()
    for (line in text.split(LINE_SEPARATOR)) {
        if (line.isEmpty()) {
            continue
        }
        val key = gameKeyOf(line.substringBeforeLast(TIME_SEPARATOR))
        val time = line.substringAfterLast(TIME_SEPARATOR, "").toLongOrNull()
        if (key == null || time == null) {
            onSkipped(line)
        } else {
            times[key] = time
        }
    }
    return times
}

private fun decodeKeys(
    text: String,
    onSkipped: (String) -> Unit,
): List<GameKey> {
    val keys = ArrayList<GameKey>()
    for (line in text.split(LINE_SEPARATOR)) {
        if (line.isEmpty()) {
            continue
        }
        val key = gameKeyOf(line)
        if (key == null) {
            onSkipped(line)
        } else {
            keys += key
        }
    }
    return keys
}

/** The key stored as [line] ("system:crc8hex"), or null when it is not one. */
fun gameKeyOf(line: String): GameKey? {
    val at = line.lastIndexOf(KEY_SEPARATOR)
    if (at <= 0) {
        return null
    }
    val crc = parseCrc(line.substring(at + 1))
    if (crc == null) {
        return null
    }
    return GameKey(line.substring(0, at), crc)
}
