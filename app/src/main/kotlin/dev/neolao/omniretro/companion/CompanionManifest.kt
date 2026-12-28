package dev.neolao.omniretro.companion

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** The version of the companion format OmniRetro opens. */
const val COMPANION_API = 1

private val TYPE_SIZES = mapOf("u8" to 1, "s8" to 1, "u16" to 2, "s16" to 2, "u32" to 4, "s32" to 4)
private val ADDRESS = Regex("0x[0-9a-fA-F]{1,8}")

/** Something a companion says it can do to the game: write at these [places] and nowhere else. */
class CompanionChange(
    val isCheat: Boolean,
    val places: Set<MemoryPlace>,
)

/** A version of a game a companion is made for: the [crc] is hexadecimal text. */
private data class NamedGame(
    val console: String,
    val crc: String,
)

/** The `companion.json` of a companion; [json] is given to its page as it is. */
class CompanionManifest private constructor(
    val json: JSONObject,
    private val games: List<NamedGame>,
) {
    /** Shown to the player; empty when its author gave none. */
    val name: String get() = json.optString("name")

    val isForAnyGame: Boolean get() = games.isEmpty()

    /** Whether it names the game of the content [crc] on [console], an id of the companion format. */
    fun isFor(
        console: String,
        crc: Long,
    ): Boolean = games.any { it.console == console && it.crc.toLongOrNull(16) == crc }

    /**
     * What the companion can do to a game of [console], by name.
     * @throws JSONException when one is not described as the format wants
     */
    fun changes(console: CompanionConsole): Map<String, CompanionChange> {
        val described = json.optJSONObject("changes") ?: return emptyMap()
        val values = json.optJSONObject("values") ?: JSONObject()
        val changes = mutableMapOf<String, CompanionChange>()
        for (name in described.keys()) {
            val change = described.getJSONObject(name)
            val places = change.getJSONArray("values").strings().map { placeOf(values.getJSONObject(it), console) }
            changes[name] = CompanionChange(change.optBoolean("cheat"), places.toSet())
        }
        return changes
    }

    companion object {
        /** @throws JSONException when [json] is not a description of the version [COMPANION_API] */
        fun of(json: JSONObject): CompanionManifest {
            if (json.getInt("api") != COMPANION_API) {
                throw JSONException("another version of the format: ${json.getInt("api")}")
            }
            val games = json.optJSONArray("games")
            if (games == null) {
                throw JSONException("\"games\" must be a list")
            }
            val named =
                List(games.length()) { index ->
                    val game = games.getJSONObject(index)
                    NamedGame(game.getString("console"), game.getString("crc"))
                }
            return CompanionManifest(json, named)
        }
    }
}

private fun placeOf(
    value: JSONObject,
    console: CompanionConsole,
): MemoryPlace {
    val at = value.getString("at")
    val size = TYPE_SIZES[value.getString("type")]
    if (size == null || !ADDRESS.matches(at)) {
        throw JSONException("not a value: $value")
    }
    val place = MemoryPlace(at.removePrefix("0x").toLong(16), size)
    if (!console.holds(place)) {
        throw JSONException("$at is outside the memory of the console")
    }
    return place
}

private fun JSONArray.strings(): List<String> = List(length()) { getString(it) }

/**
 * The JSON object [text] holds. The parser of Android calls itself for each level: text made to exhaust the stack is only
 * bad text here.
 * @throws JSONException when there is none
 */
internal fun jsonObjectOf(text: String): JSONObject {
    try {
        return JSONObject(text)
    } catch (e: StackOverflowError) {
        throw JSONException("too many levels: ${e.javaClass.simpleName}")
    }
}
