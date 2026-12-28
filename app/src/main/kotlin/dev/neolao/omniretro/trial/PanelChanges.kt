package dev.neolao.omniretro.trial

import org.json.JSONObject

private val TYPE_SIZES = mapOf("u8" to 1, "s8" to 1, "u16" to 2, "s16" to 2, "u32" to 4, "s32" to 4)

/** Something a pack says it can change in the game: only the values named there, at these addresses and sizes. */
class PanelChange(
    val isCheat: Boolean,
    val places: Set<Pair<Long, Int>>,
)

/** The "changes" of panel.json by name. Throws IllegalArgumentException for a value or a type that does not exist. */
fun changesOf(manifest: JSONObject): Map<String, PanelChange> {
    val declared = manifest.optJSONObject("changes") ?: return emptyMap()
    val values = manifest.optJSONObject("values") ?: JSONObject()
    val changes = LinkedHashMap<String, PanelChange>()
    for (name in declared.keys()) {
        val change = declared.getJSONObject(name)
        val names = change.getJSONArray("values")
        val places = mutableSetOf<Pair<Long, Int>>()
        for (index in 0 until names.length()) {
            val value =
                requireNotNull(values.optJSONObject(names.getString(index))) { "no value ${names.getString(index)}" }
            val size = requireNotNull(TYPE_SIZES[value.getString("type")]) { "no type ${value.getString("type")}" }
            places += java.lang.Long.decode(value.getString("at")) to size
        }
        changes[name] = PanelChange(change.optBoolean("cheat"), places)
    }
    return changes
}

/** Where each of the [size] bytes at the console address [address] is in the memory of the core. */
fun coreOffsets(
    area: MemoryArea,
    address: Long,
    size: Int,
): List<Int> {
    val from = (address - area.start).toInt()
    require(address >= area.start && from + size <= area.size) { "outside the memory: ${address.toString(16)}" }
    if (!area.swapped) {
        return List(size) { from + it }
    }
    return List(size) { (from + it) xor 1 }
}
