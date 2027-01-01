package dev.neolao.omniretro.home.bedroom

import dev.neolao.omniretro.theme.isOn
import dev.neolao.omniretro.theme.parseColor

/**
 * The materials of the bedroom, as `0xAARRGGBB`; [woodDeep] and [woodBack] are the back of a shelf from top to bottom,
 * [wallLight] is the wall beside the lit screen, [lamp] the light on the chosen console.
 */
data class BedroomDressing(
    val wood: Long,
    val woodLight: Long,
    val woodDark: Long,
    val woodDeep: Long,
    val woodBack: Long,
    val wall: Long,
    val wallLight: Long,
    val lamp: Long,
    /** The lines and the rounded shade of a cathode ray tube over a television or a cabinet. */
    val scanlines: Boolean,
    /** Whether the videos of the games are heard. */
    val videoSound: Boolean,
    /** The font files of the labels and of the words a television writes. */
    val labelFont: String,
    val screenFont: String,
)

/** The names of the words the bedroom shows, in the texts of its theme. */
internal const val OPEN_TEXT = "open"
internal const val PLAY_TEXT = "play"

/** Reads the [dressing] of a theme staged as the bedroom. */
fun bedroomDressingOf(dressing: Map<String, String>): BedroomDressing {
    fun color(name: String): Long = parseColor(dressing.getValue(name))
    return BedroomDressing(
        wood = color("wood"),
        woodLight = color("woodLight"),
        woodDark = color("woodDark"),
        woodDeep = color("woodDeep"),
        woodBack = color("woodBack"),
        wall = color("wall"),
        wallLight = color("wallLight"),
        lamp = color("lamp"),
        scanlines = dressing.isOn("scanlines"),
        videoSound = dressing.isOn("videoSound"),
        labelFont = dressing.getValue("labelFont"),
        screenFont = dressing.getValue("screenFont"),
    )
}
