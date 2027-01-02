package dev.neolao.omniretro.home.grid

import dev.neolao.omniretro.library.GameGroup
import dev.neolao.omniretro.theme.parseColor

private const val GROUND = "ground."

/** The colour behind the consoles for each group of games, by its id, as `0xFFRRGGBB`. */
data class GridDressing(
    val grounds: Map<String, Long>,
) {
    /** The colour of [group]; that of the games played last for a group the theme does not know. */
    fun groundOf(group: GameGroup): Long = grounds[group.id] ?: grounds.getValue(GameGroup.Recent.id)
}

fun gridDressingOf(dressing: Map<String, String>): GridDressing =
    GridDressing(
        dressing.keys
            .filter { it.startsWith(GROUND) }
            .associate { it.removePrefix(GROUND) to parseColor(dressing.getValue(it)) },
    )
