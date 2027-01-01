package dev.neolao.omniretro.home.magazine

import dev.neolao.omniretro.library.GameGroup
import dev.neolao.omniretro.theme.isOn
import dev.neolao.omniretro.theme.parseColor
import dev.neolao.omniretro.ui.contrastRatio

private const val COVER = "cover."
private const val WHITE = 0xFFFFFFFF
private const val BLACK = 0xFF141414

/** The colours a group of games is printed in, as `0xAARRGGBB`: its page and the dots on it, its giant title, its texts, its sticker. */
data class CoverColors(
    val ground: Long,
    val dots: Long,
    val title: Long,
    val ink: Long,
    val sticker: Long,
)

/** The paper, the inks and the fonts of the magazine. */
data class MagazineDressing(
    val paper: Long,
    val paperInk: Long,
    /** What is said of a game on the right of its title. */
    val paperMuted: Long,
    val number: Long,
    /** The stroke of marker behind the chosen game, and what is written on it. */
    val marker: Long,
    val markerInk: Long,
    val markerNumber: Long,
    /** The black corner of a cover. */
    val corner: Long,
    /** Whether the coloured pages show the dots of their printing. */
    val halftone: Boolean,
    val videoSound: Boolean,
    val labelFont: String,
    /** The colours of each group, by its id. */
    val covers: Map<String, CoverColors>,
) {
    /** The colours of [group]; those of the games played last for a group the theme does not know. */
    fun coverOf(group: GameGroup): CoverColors = covers[group.id] ?: covers.getValue(GameGroup.Recent.id)
}

/** The names of the words the magazine shows, in the texts of its theme. */
internal const val OPEN_TEXT = "open"
internal const val PLAY_TEXT = "play"
internal const val TAGLINE_TEXT = "tagline"
internal const val CONTENTS_TEXT = "contents"

fun magazineDressingOf(dressing: Map<String, String>): MagazineDressing {
    fun color(name: String): Long = parseColor(dressing.getValue(name))
    return MagazineDressing(
        paper = color("paper"),
        paperInk = color("paperInk"),
        paperMuted = color("paperMuted"),
        number = color("number"),
        marker = color("marker"),
        markerInk = color("markerInk"),
        markerNumber = color("markerNumber"),
        corner = color("corner"),
        halftone = dressing.isOn("halftone"),
        videoSound = dressing.isOn("videoSound"),
        labelFont = dressing.getValue("labelFont"),
        covers =
            dressing.keys
                .filter { it.startsWith(COVER) }
                .associate { it.removePrefix(COVER) to coverColorsOf(dressing.getValue(it)) },
    )
}

/** Five colours, in the order of [CoverColors]. */
private fun coverColorsOf(text: String): CoverColors {
    val (ground, dots, title, ink, sticker) = text.split(' ').map(::parseColor)
    return CoverColors(ground, dots, title, ink, sticker)
}

/** Whether white reads better than black on [ground]. */
fun isDark(ground: Long): Boolean = contrastRatio(WHITE, ground) >= contrastRatio(BLACK, ground)

/** Black or white, the one that reads best on [ground]. */
fun inkOn(ground: Long): Long {
    if (isDark(ground)) {
        return WHITE
    }
    return BLACK
}
