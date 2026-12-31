package dev.neolao.omniretro.home.bedroom

import dev.neolao.omniretro.theme.parseColor

private const val ON = "on"

/** The materials of the bedroom, as `0xAARRGGBB`; [woodDeep] and [woodBack] are the back of a shelf from top to bottom, [wallLight] is the wall
 * beside the lit television, [lamp] the light on the chosen console. */
data class BedroomDressing(
    val wood: Long,
    val woodLight: Long,
    val woodDark: Long,
    val woodDeep: Long,
    val woodBack: Long,
    val wall: Long,
    val wallLight: Long,
    val lamp: Long,
    /** The lines and the rounded shade of a cathode ray tube over the television. */
    val scanlines: Boolean,
    /** Whether the videos of the games are heard. */
    val videoSound: Boolean,
)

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
        scanlines = dressing["scanlines"] == ON,
        videoSound = dressing["videoSound"] == ON,
    )
}
