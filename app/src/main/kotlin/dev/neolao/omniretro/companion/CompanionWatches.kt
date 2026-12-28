package dev.neolao.omniretro.companion

private const val NANOS_PER_SECOND = 1_000_000_000L

/** The new [bytes] of the watch [id]. */
class WatchedBytes(
    val id: Int,
    val bytes: ByteArray,
)

private class Watch(
    val places: List<MemoryPlace>,
    val everyNanos: Long,
) {
    var nextAt = Long.MIN_VALUE
    var last: ByteArray? = null
}

/** The memory a companion follows. Times are nanoseconds of one clock. */
class CompanionWatches(
    private val console: CompanionConsole,
) {
    private val watches = LinkedHashMap<Int, Watch>()

    fun add(call: CompanionCall.Watch) {
        watches[call.watch] = Watch(call.places, NANOS_PER_SECOND / call.rate)
    }

    fun remove(id: Int) {
        watches.remove(id)
    }

    fun isDue(now: Long): Boolean = watches.values.any { it.nextAt <= now }

    /** What changed in [memory] for the watches whose time has come; the first time, everything they follow. */
    fun changed(
        now: Long,
        memory: ByteArray,
    ): List<WatchedBytes> {
        val changed = mutableListOf<WatchedBytes>()
        for ((id, watch) in watches) {
            if (watch.nextAt > now) {
                continue
            }
            watch.nextAt = now + watch.everyNanos
            val bytes = console.bytesAt(watch.places, memory)
            if (!bytes.contentEquals(watch.last)) {
                watch.last = bytes
                changed += WatchedBytes(id, bytes)
            }
        }
        return changed
    }
}
