package dev.neolao.omniretro.settings

import dev.neolao.omniretro.display.twoScreenCoreOf
import dev.neolao.omniretro.game.rewinds
import dev.neolao.omniretro.gamepad.Assignment
import dev.neolao.omniretro.gamepad.PadMapping
import dev.neolao.omniretro.gamepad.Role
import dev.neolao.omniretro.gamepad.assign
import dev.neolao.omniretro.gamepad.clear
import dev.neolao.omniretro.gamepad.decodeMappings
import dev.neolao.omniretro.gamepad.defaultMapping
import dev.neolao.omniretro.gamepad.encodeMappings
import dev.neolao.omniretro.gamepad.generalMapping
import dev.neolao.omniretro.gamepad.swap
import dev.neolao.omniretro.gamepad.withChord

private const val MAPPINGS_KEY = "gamepad_mapping_v1_"

// Takes the place of a system id in the key; no system has this id.
private const val GENERAL = "general"

/** The general tables: what each pad does on every console that has no table of its own for it. */
fun generalPadMappings(
    store: SettingsFile,
    settings: Settings,
): PadMappings {
    val default =
        generalMapping(
            fastForward = settings.fastForwardButton.keyCode,
            rewind = settings.rewindButton.keyCode,
            dsScreen = settings.dsScreenButton.keyCode,
        )
    return PadMappings(store, GENERAL) { default }
}

/** The tables of [system]; a pad never edited for it follows its table in [general]. */
fun consolePadMappings(
    store: SettingsFile,
    general: PadMappings,
    system: String,
    rewindEnabled: Boolean,
): PadMappings {
    // Read now: the defaults are also asked for during an update of the store, which must not be read then.
    val generalTables = general.padNames().associateWith { general.mapping(it) }
    return PadMappings(store, system) { padName ->
        defaultMapping(
            system = system,
            general = generalTables[padName] ?: general.default(padName),
            rewindEnabled = rewindEnabled,
            rewinds = rewinds(system),
            hasTwoScreens = twoScreenCoreOf(system) != null,
        )
    }
}

/**
 * The gamepad mappings of one [place] (a console, or the general tables), one settings key holding every pad model the
 * player edited there, read fresh at every call. A pad is named by its device name, trimmed. A pad never edited there
 * has the mapping [defaultOf] gives; the first edit stores the whole table, so a later change of the default never moves
 * a button the player set. [defaultOf] must not use [store].
 */
class PadMappings(
    private val store: SettingsFile,
    place: String,
    private val defaultOf: (padName: String) -> PadMapping,
) {
    private val key = "$MAPPINGS_KEY$place"

    /** The pad's stored mapping, else its default. */
    fun mapping(padName: String): PadMapping = load()[padName.trim()] ?: default(padName)

    fun default(padName: String): PadMapping = defaultOf(padName.trim())

    /** The pad models with a stored mapping. */
    fun padNames(): List<String> = load().keys.toList()

    /** Puts [role] on [input] unless another role holds it, and says which one does. */
    fun assign(
        padName: String,
        role: Role,
        input: Int,
    ): Assignment {
        val outcome = assign(mapping(padName), role, input)
        if (outcome is Assignment.Done) {
            change(padName) { outcome.mapping }
        }
        return outcome
    }

    /** Puts [role] on [input], the role that held it taking the former input of [role]. */
    fun swap(
        padName: String,
        role: Role,
        input: Int,
    ) = change(padName) { swap(it, role, input) }

    /** Leaves the shortcut [role] without input. */
    fun clear(
        padName: String,
        role: Role,
    ) = change(padName) { clear(it, role) }

    /** Opens pause on [chord] for the pad; a shortcut on one of its keys is left without input, the rest stays. */
    fun setPauseChord(
        padName: String,
        chord: Pair<Int, Int>,
    ) = change(padName) { it.withChord(chord) }

    /** Forgets the pad's stored mapping: it goes back to its default. */
    fun reset(padName: String) = update { tables -> tables - padName.trim() }

    private fun change(
        padName: String,
        edit: (PadMapping) -> PadMapping,
    ) {
        update { tables -> tables + (padName.trim() to edit(tables[padName.trim()] ?: default(padName))) }
    }

    private fun update(edit: (Map<String, PadMapping>) -> Map<String, PadMapping>) {
        store.update(key) { stored ->
            val tables = edit(decodeMappings(stored, defaultOf))
            if (tables.isEmpty()) {
                null
            } else {
                encodeMappings(tables)
            }
        }
    }

    private fun load(): Map<String, PadMapping> = decodeMappings(store.get(key), defaultOf)
}
