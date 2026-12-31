package dev.neolao.omniretro.companion

import dev.neolao.omniretro.untrusted.jsonObjectOf
import org.json.JSONException
import org.json.JSONObject
import kotlin.io.encoding.Base64

private const val MAX_RATE = 60
private const val MAX_GAME_FILE_READ = 1024 * 1024

/** Why a call is refused; [code] is what the page receives. */
enum class RefusalCode(
    val code: String,
) {
    INVALID("invalid"),
    NOT_DECLARED("not-declared"),
    CHEATS_OFF("cheats-off"),
    PAUSED("paused"),
    UNAVAILABLE("unavailable"),
}

/** What a companion asks, already checked against the console and what its description declares. */
sealed interface CompanionCall {
    data class Watch(
        val id: Int,
        val watch: Int,
        val places: List<MemoryPlace>,
        /** Times per second at most. */
        val rate: Int,
    ) : CompanionCall

    data class Unwatch(
        val watch: Int,
    ) : CompanionCall

    data class Read(
        val id: Int,
        val places: List<MemoryPlace>,
    ) : CompanionCall

    data class Rom(
        val id: Int,
        val start: Long,
        val size: Int,
    ) : CompanionCall

    /** Writes each of [bytes] at its place of [offsets] in the memory of the core. */
    class Change(
        val id: Int,
        val isCheat: Boolean,
        val offsets: IntArray,
        val bytes: ByteArray,
    ) : CompanionCall

    /** [reason] is for the author of the companion. [id] is 0 when the call has none. */
    data class Refused(
        val id: Int,
        val code: RefusalCode,
        val reason: String,
    ) : CompanionCall
}

/** The call in the message [text] of a page. The page cannot be trusted: whatever it sends, the answer is a call or a refusal. */
fun companionCallOf(
    text: String,
    console: CompanionConsole,
    changes: Map<String, CompanionChange>,
): CompanionCall {
    var id = 0
    try {
        val message = jsonObjectOf(text)
        id = message.optInt("id")
        return when (val name = message.getString("call")) {
            "watch" -> {
                val rate = message.getInt("rate").coerceIn(1, MAX_RATE)
                CompanionCall.Watch(id, message.getInt("watch"), placesOf(message, console), rate)
            }
            "unwatch" -> CompanionCall.Unwatch(message.getInt("watch"))
            "read" -> CompanionCall.Read(id, placesOf(message, console))
            "rom" -> romCallOf(id, message)
            "change" -> changeCallOf(id, message, console, changes)
            else -> CompanionCall.Refused(id, RefusalCode.INVALID, "unknown call: $name")
        }
    } catch (e: JSONException) {
        return CompanionCall.Refused(id, RefusalCode.INVALID, e.message.orEmpty())
    } catch (e: IllegalArgumentException) {
        // Bytes that are not base64 text.
        return CompanionCall.Refused(id, RefusalCode.INVALID, e.message.orEmpty())
    }
}

/** Why [change] cannot be written now, null when it can. */
fun refusalOf(
    change: CompanionCall.Change,
    isRunning: Boolean,
    cheatsAllowed: Boolean,
): RefusalCode? {
    if (!isRunning) {
        return RefusalCode.PAUSED
    }
    if (change.isCheat && !cheatsAllowed) {
        return RefusalCode.CHEATS_OFF
    }
    return null
}

private fun placesOf(
    message: JSONObject,
    console: CompanionConsole,
): List<MemoryPlace> {
    val ranges = message.getJSONArray("ranges")
    val places = mutableListOf<MemoryPlace>()
    var total = 0L
    for (index in 0 until ranges.length()) {
        val range = ranges.getJSONArray(index)
        val place = MemoryPlace(range.getLong(0), range.getInt(1))
        if (!console.holds(place)) {
            throw JSONException("outside the memory: 0x${place.address.toString(16)}")
        }
        total += place.size
        if (total > console.size) {
            throw JSONException("more than the memory in one call")
        }
        places += place
    }
    return places
}

private fun romCallOf(
    id: Int,
    message: JSONObject,
): CompanionCall {
    val start = message.getLong("start")
    val size = message.getInt("size")
    if (start !in 0..Int.MAX_VALUE || size !in 0..MAX_GAME_FILE_READ) {
        return CompanionCall.Refused(id, RefusalCode.INVALID, "1 MB of the game at most")
    }
    return CompanionCall.Rom(id, start, size)
}

private fun changeCallOf(
    id: Int,
    message: JSONObject,
    console: CompanionConsole,
    changes: Map<String, CompanionChange>,
): CompanionCall {
    val name = message.getString("name")
    val change = changes[name]
    if (change == null) {
        return CompanionCall.Refused(id, RefusalCode.NOT_DECLARED, "\"$name\" is not in the changes of companion.json")
    }
    val writes = message.getJSONArray("writes")
    val offsets = mutableListOf<Int>()
    val bytes = mutableListOf<Byte>()
    for (index in 0 until writes.length()) {
        val write = writes.getJSONArray(index)
        val written = Base64.decode(write.getString(1))
        val place = MemoryPlace(write.getLong(0), written.size)
        if (place !in change.places) {
            val address = "0x${place.address.toString(16)}"
            return CompanionCall.Refused(id, RefusalCode.NOT_DECLARED, "\"$name\" does not name $address")
        }
        offsets += console.offsetsOf(place).asList()
        bytes += written.asList()
    }
    return CompanionCall.Change(id, change.isCheat, offsets.toIntArray(), bytes.toByteArray())
}
