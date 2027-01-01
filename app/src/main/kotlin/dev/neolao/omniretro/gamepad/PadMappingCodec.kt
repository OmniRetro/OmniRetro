package dev.neolao.omniretro.gamepad

import java.net.URLDecoder
import java.net.URLEncoder

private const val VERSION = "pad-mappings-v2"

// Same lines, but A and B, then X and Y, played each other's button: each is read as the one it played.
private const val VERSION_1 = "pad-mappings-v1"
private val PLAYED_IN_VERSION_1 = mapOf("A" to "B", "B" to "A", "X" to "Y", "Y" to "X")

private const val LINE = "\n"
private const val FIELD = "\t"
private const val NONE = "none"
private const val CHORD = "PauseChord"
private const val CHORD_JOIN = "+"

private fun Role.id(): String =
    when (this) {
        is Role.Game -> button.name
        Role.Pause -> "Pause"
        Role.FastForward -> "FastForward"
        Role.Rewind -> "Rewind"
        Role.DsScreen -> "DsScreen"
    }

/** Every pad model's mapping of one console as text: one line per pad, its escaped name then `role=input` fields. */
fun encodeMappings(mappings: Map<String, PadMapping>): String {
    val lines = mutableListOf(VERSION)
    for ((padName, mapping) in mappings) {
        val fields = mutableListOf(escape(padName))
        for ((role, input) in mapping.inputs) {
            fields += "${role.id()}=${input ?: NONE}"
        }
        mapping.pauseChord?.let { fields += "$CHORD=${it.first}$CHORD_JOIN${it.second}" }
        lines += fields.joinToString(FIELD)
    }
    return lines.joinToString(LINE)
}

/**
 * The tables [encodeMappings] wrote, each repaired against [defaultOf] its pad (the mapping it has when never edited,
 * which gives the roles the console has): an entry that is missing, unreadable, none for a role that needs an input, or on an
 * input another role has taken falls back to the default's. Nothing readable gives no table.
 */
fun decodeMappings(
    text: String?,
    defaultOf: (padName: String) -> PadMapping,
): Map<String, PadMapping> {
    if (text.isNullOrEmpty()) {
        return emptyMap()
    }
    val lines = text.split(LINE)
    val version = lines.first()
    if (version != VERSION && version != VERSION_1) {
        return emptyMap()
    }
    val result = linkedMapOf<String, PadMapping>()
    for (line in lines.drop(1)) {
        val fields = line.split(FIELD)
        val padName = unescapeOrNull(fields.first())
        if (padName != null) {
            var entries = storedEntries(fields.drop(1))
            if (version == VERSION_1) {
                entries = entries.mapKeys { PLAYED_IN_VERSION_1[it.key] ?: it.key }
            }
            result[padName] = repair(entries, defaultOf(padName))
        }
    }
    return result
}

/** The text of each input by the id of its role. */
private fun storedEntries(fields: List<String>): Map<String, String> =
    fields.associate { it.substringBefore('=') to it.substringAfter('=', "") }

private fun repair(
    stored: Map<String, String>,
    default: PadMapping,
): PadMapping {
    val kept = keptInputs(stored, default)
    giveNewGameRolesTheirKeys(stored, default, kept)
    val inputs = linkedMapOf<Role, Int?>()
    for ((role, defaultInput) in default.inputs) {
        inputs[role] = if (role in kept) kept[role] else defaultInput
    }
    val used = inputs.filterKeys { default.needsOwnInput(it) }.values.filterNotNull()
    if (used.size != used.toSet().size) {
        return default
    }
    val chord = chordFrom(stored[CHORD], default.pauseChord)
    if (chord == null) {
        return default.copy(inputs = inputs)
    }
    return default.copy(inputs = inputs).withChord(chord)
}

/** False for the shortcuts of a general table, which may hold an input another role has. */
private fun PadMapping.needsOwnInput(role: Role): Boolean = !isGeneral || !role.mayBeNone()

/** The stored input of each role that has a readable one not already taken by an earlier role. */
private fun keptInputs(
    stored: Map<String, String>,
    default: PadMapping,
): MutableMap<Role, Int?> {
    val taken = mutableSetOf<Int>()
    val kept = linkedMapOf<Role, Int?>()
    for (role in default.inputs.keys) {
        val value = stored[role.id()]
        val input = value?.toIntOrNull()
        val readable = input != null || (value == NONE && role.mayBeNone())
        if (readable && (input == null || !default.needsOwnInput(role) || taken.add(input))) {
            kept[role] = input
        }
    }
    return kept
}

/**
 * A game button the table never had (the console gained it since it was saved) takes its default key. A shortcut
 * on that key gives way; a game button or Pause there stays, and the new button takes another default key.
 */
private fun giveNewGameRolesTheirKeys(
    stored: Map<String, String>,
    default: PadMapping,
    kept: MutableMap<Role, Int?>,
) {
    val newRoles = default.inputs.filterKeys { it is Role.Game && it.id() !in stored }
    for (wanted in newRoles.values) {
        clearShortcutOn(wanted, kept)
    }
    val requiredKeys =
        default.inputs
            .filterKeys { !it.mayBeNone() }
            .values
            .filterNotNull()
    for ((role, wanted) in newRoles) {
        val key = keyFor(wanted, requiredKeys, kept)
        if (key != null) {
            clearShortcutOn(key, kept)
            kept[role] = key
        }
    }
}

private fun clearShortcutOn(
    key: Int?,
    kept: MutableMap<Role, Int?>,
) {
    val holder = holderOf(key, kept)
    if (holder != null && holder.mayBeNone()) {
        kept[holder] = null
    }
}

private fun holderOf(
    key: Int?,
    kept: Map<Role, Int?>,
): Role? = kept.entries.firstOrNull { it.value != null && it.value == key }?.key

/** [wanted] when nobody holds it, else the first of [requiredKeys] nobody holds, else the first a shortcut can give up. */
private fun keyFor(
    wanted: Int?,
    requiredKeys: List<Int>,
    kept: Map<Role, Int?>,
): Int? {
    val candidates = listOfNotNull(wanted) + requiredKeys
    val free = candidates.firstOrNull { holderOf(it, kept) == null }
    if (free != null) {
        return free
    }
    return candidates.firstOrNull { holderOf(it, kept)?.mayBeNone() == true }
}

/** The chord written as `a+b`; [default] when it is missing, unreadable or the same key twice. */
private fun chordFrom(
    text: String?,
    default: Pair<Int, Int>?,
): Pair<Int, Int>? {
    val first = text?.substringBefore(CHORD_JOIN)?.toIntOrNull()
    val second = text?.substringAfter(CHORD_JOIN, "")?.toIntOrNull()
    if (first == null || second == null || first == second) {
        return default
    }
    return chordOf(first, second)
}

private fun escape(text: String): String = URLEncoder.encode(text, Charsets.UTF_8.name())

private fun unescapeOrNull(text: String): String? =
    try {
        URLDecoder.decode(text, Charsets.UTF_8.name())
    } catch (_: IllegalArgumentException) {
        null
    }
