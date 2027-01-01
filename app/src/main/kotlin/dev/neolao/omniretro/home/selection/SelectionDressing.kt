package dev.neolao.omniretro.home.selection

import dev.neolao.omniretro.library.GameGroup
import dev.neolao.omniretro.theme.isOn
import dev.neolao.omniretro.theme.parseColor

private const val BAND = "band."

/** What is written on the accent. */
internal const val ACCENT_INK = 0xFF111111

/** The colours and the fonts of the selection screen, as `0xAARRGGBB`. */
data class SelectionDressing(
    /** What shows the choice: the tags, the frame of the chosen game, the bar that starts it. */
    val accent: Long,
    /** Whether the bands show the lines of an arcade screen. */
    val lines: Boolean,
    val videoSound: Boolean,
    val labelFont: String,
    /** The colour of the band of each group, by its id. */
    val bands: Map<String, Long>,
) {
    /** The colour of [group]; that of the games played last for a group the theme does not know. */
    fun bandOf(group: GameGroup): Long = bands[group.id] ?: bands.getValue(GameGroup.Recent.id)
}

/** The names of the words the selection screen shows, in the texts of its theme. */
internal const val CHOOSE_TEXT = "choose"
internal const val START_TEXT = "start"
internal const val PLAYER_TEXT = "player"

fun selectionDressingOf(dressing: Map<String, String>): SelectionDressing =
    SelectionDressing(
        accent = parseColor(dressing.getValue("accent")),
        lines = dressing.isOn("lines"),
        videoSound = dressing.isOn("videoSound"),
        labelFont = dressing.getValue("labelFont"),
        bands =
            dressing.keys
                .filter { it.startsWith(BAND) }
                .associate { it.removePrefix(BAND) to parseColor(dressing.getValue(it)) },
    )
