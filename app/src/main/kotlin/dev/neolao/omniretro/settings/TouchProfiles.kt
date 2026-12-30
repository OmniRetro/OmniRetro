package dev.neolao.omniretro.settings

import android.content.Context
import dev.neolao.omniretro.R
import dev.neolao.omniretro.library.GameKey
import dev.neolao.omniretro.rom.DS_SYSTEM
import dev.neolao.omniretro.touch.DeleteResult
import dev.neolao.omniretro.touch.LayoutChange
import dev.neolao.omniretro.touch.TouchProfile
import dev.neolao.omniretro.touch.TouchProfileSet
import dev.neolao.omniretro.touch.decodeCustomLayout
import dev.neolao.omniretro.touch.decodeTouchProfileSet
import dev.neolao.omniretro.touch.dsLayoutOfPadId
import dev.neolao.omniretro.touch.encode
import dev.neolao.omniretro.touch.formerDsProfilesFor
import dev.neolao.omniretro.touch.padOf

private const val PROFILES_KEY = "touch_profiles_v1_"
private const val LEGACY_LAYOUT_KEY = "touch_layout_v1_"

/** The touch profiles the app stores, named in the player's language. */
fun touchProfiles(context: Context): TouchProfiles {
    val app = context.applicationContext
    return TouchProfiles(settingsFile(app), context.getString(R.string.profiles_default_name)) {
        numberedProfileName(context, it)
    }
}

fun numberedProfileName(
    context: Context,
    number: Int,
): String = context.getString(R.string.profiles_numbered_name, number)

/**
 * The touch profiles of every system and orientation, one settings key each, read fresh at every call. A key that is
 * missing or unreadable reads as one default profile holding the layout still stored under the former
 * `touch_layout_v1_<system>_<orientation>` key; the first change writes the profiles and ends that migration. A Nintendo
 * DS screen layout can start from what was saved under the former `nds` id (see [formerDsSetFor]).
 * A game is named by its [dev.neolao.omniretro.library.GameKey] text.
 */
class TouchProfiles(
    private val store: SettingsFile,
    private val defaultName: String,
    private val numbered: (Int) -> String,
) {
    fun list(
        system: String,
        landscape: Boolean,
    ): List<TouchProfile> = load(system, landscape).profiles

    fun defaultId(
        system: String,
        landscape: Boolean,
    ): Int = load(system, landscape).defaultId

    /** The profile the game uses: its own choice, else the system's default. */
    fun resolve(
        system: String,
        gameKey: String,
        landscape: Boolean,
    ): TouchProfile = load(system, landscape).resolve(gameKey)

    /** Whether the game has a profile of its own in this orientation. */
    fun isAssigned(
        system: String,
        gameKey: String,
        landscape: Boolean,
    ): Boolean = gameKey in load(system, landscape).assignments

    /** The names of the games that chose the profile [id], under their library title in [titles]. */
    fun gamesUsing(
        system: String,
        landscape: Boolean,
        id: Int,
        titles: Map<GameKey, String>,
    ): List<String> = load(system, landscape).gamesUsing(id, titles)

    fun create(
        system: String,
        landscape: Boolean,
        name: String,
        from: TouchProfile?,
    ): TouchProfile = createThen(system, landscape, name, from) { it.set }

    /** Creates the profile and gives it to the game in one write. */
    fun createAssigned(
        system: String,
        landscape: Boolean,
        name: String,
        from: TouchProfile?,
        gameKey: String,
        gameName: String,
    ): TouchProfile =
        createThen(system, landscape, name, from) { created ->
            created.set.assign(gameKey, gameName, created.profile.id)
        }

    fun rename(
        system: String,
        landscape: Boolean,
        id: Int,
        name: String,
    ) = change(system, landscape) { it.rename(id, name, numbered) }

    /** What Done in the touch editor writes to the profile [id] the editor opened on, in one write; a profile deleted meanwhile is not written back. */
    fun saveEdit(
        system: String,
        landscape: Boolean,
        id: Int,
        layoutChange: LayoutChange,
        opacity: Float,
    ) = change(system, landscape) { current ->
        var edited = current
        when (layoutChange) {
            LayoutChange.Keep -> Unit
            LayoutChange.Clear -> edited = current.updateLayout(id, null)
            is LayoutChange.Store -> edited = current.updateLayout(id, layoutChange.layout)
        }
        edited.updateOpacity(id, opacity)
    }

    fun setDefault(
        system: String,
        landscape: Boolean,
        id: Int,
    ) = change(system, landscape) { it.setDefault(id) }

    fun assign(
        system: String,
        landscape: Boolean,
        gameKey: String,
        gameName: String,
        id: Int,
    ) = change(system, landscape) { it.assign(gameKey, gameName, id) }

    fun unassign(
        system: String,
        landscape: Boolean,
        gameKey: String,
    ) = change(system, landscape) { it.unassign(gameKey) }

    /** Deletes the profile unless it is the system's default; the games that used it go back to the default. */
    fun delete(
        system: String,
        landscape: Boolean,
        id: Int,
    ): DeleteResult {
        var result: DeleteResult = DeleteResult.Refused
        change(system, landscape) { current ->
            val outcome = current.delete(id)
            result = outcome
            when (outcome) {
                is DeleteResult.Deleted -> outcome.set
                DeleteResult.Refused -> current
            }
        }
        return result
    }

    private class Created(
        val set: TouchProfileSet,
        val profile: TouchProfile,
    )

    private fun createThen(
        system: String,
        landscape: Boolean,
        name: String,
        from: TouchProfile?,
        then: (Created) -> TouchProfileSet,
    ): TouchProfile {
        var profile: TouchProfile? = null
        change(system, landscape) { current ->
            val (set, made) = current.create(name, from, numbered)
            profile = made
            then(Created(set, made))
        }
        return checkNotNull(profile)
    }

    /** One read-modify-write under the file lock; the edit starts from the migrated set when nothing is stored. */
    private fun change(
        system: String,
        landscape: Boolean,
        edit: (TouchProfileSet) -> TouchProfileSet,
    ) {
        store.update(profilesKey(system, landscape)) { stored ->
            edit(decodeOrInitial(stored, system, landscape)).encode()
        }
    }

    private fun decodeOrInitial(
        stored: String?,
        system: String,
        landscape: Boolean,
    ): TouchProfileSet {
        // A system without a pad has no touch controls, so no layout is valid for it.
        val pad = padOf(system).orEmpty()
        val decoded = decodeTouchProfileSet(stored, pad)
        if (decoded != null) {
            return decoded
        }
        val former = formerDsSetFor(system, landscape)
        if (former != null) {
            return former
        }
        return TouchProfileSet.initial(decodeCustomLayout(store.get(legacyKey(system, landscape)), pad), defaultName)
    }

    /** The former `nds` profiles as the screen layout of [padId] takes them; null when it takes none, or for another pad id. */
    private fun formerDsSetFor(
        padId: String,
        landscape: Boolean,
    ): TouchProfileSet? {
        val layout = dsLayoutOfPadId(DS_SYSTEM, padId)
        if (layout == null) {
            return null
        }
        return formerDsProfilesFor(layout, landscape, load(DS_SYSTEM, landscape))
    }

    private fun load(
        system: String,
        landscape: Boolean,
    ): TouchProfileSet = decodeOrInitial(store.get(profilesKey(system, landscape)), system, landscape)

    private fun profilesKey(
        system: String,
        landscape: Boolean,
    ): String = "$PROFILES_KEY${system}_${orientation(landscape)}"

    private fun legacyKey(
        system: String,
        landscape: Boolean,
    ): String = "$LEGACY_LAYOUT_KEY${system}_${orientation(landscape)}"

    private fun orientation(landscape: Boolean): String {
        if (landscape) {
            return "landscape"
        }
        return "portrait"
    }
}
