package dev.neolao.omniretro.display

import dev.neolao.omniretro.rom.DS_SYSTEM
import dev.neolao.omniretro.rom.GameSize
import dev.neolao.omniretro.rom.THREE_DS_SYSTEM

/** The [view] of a game and the [core] that draws it. */
data class TwoScreenView(
    val core: TwoScreenCore,
    val view: DsView,
)

/** What a core drawing two screens does for a [DsView]. */
interface TwoScreenCore {
    val hasGap: Boolean

    /** Every option the app owns, each time, so a change of view never leaves a stale value in the core. */
    fun coreOptions(view: DsView): Map<String, String>

    /** The native size of the picture the core draws for [view]. */
    fun gameSize(view: DsView): GameSize

    /** The lower, touch screen in the picture of [view]; null when only the top screen is shown. */
    fun touchArea(view: DsView): PictureArea?

    /** The options of [to] the core does not have yet, given it was told those of [from] (none when null). */
    fun optionChanges(
        from: DsView?,
        to: DsView,
    ): Map<String, String> {
        if (from == null) {
            return coreOptions(to)
        }
        val before = coreOptions(from)
        return coreOptions(to).filter { (key, value) -> before[key] != value }
    }
}

private val TWO_SCREEN_CORES: Map<String, TwoScreenCore> =
    mapOf(
        DS_SYSTEM to MelonDsScreens,
        THREE_DS_SYSTEM to AzaharScreens,
    )

/** The core of [system] when it has two screens; null for any other system. */
fun twoScreenCoreOf(system: String): TwoScreenCore? = TWO_SCREEN_CORES[system]
