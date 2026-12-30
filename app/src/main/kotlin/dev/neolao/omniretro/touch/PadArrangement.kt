package dev.neolao.omniretro.touch

import kotlin.math.sqrt

/** The menu button every default placement holds: never a default control, so a saved layout may go without it. */
internal val MENU_BUTTON = TouchControl.Action(0, TouchAction.Menu)

/** The Nintendo 3DS C-stick, in dp: of all default controls, the smallest share of its own size ([DPAD_SIZE]). */
internal const val SMALLEST_DIAMETER = 56f

/** The X cross of a WonderSwan held vertically, in dp: of all default controls, the largest share of its own size ([YPAD_SIZE]). */
internal const val LARGEST_CROSS = 128f

private const val DIAMOND_GAP = 12f

/**
 * Where a default control sits at scale 1, in dp: its centre [x] from the outer edge of its half of the screen (the
 * margin included) and [up] above the line over the bottom row; [share] is its size over the control's own size.
 */
internal data class Spot(
    val control: TouchControl.Default,
    val x: Float,
    val up: Float,
    val share: Float,
) {
    val reach: Float get() = x + control.width * share / 2
    val top: Float get() = up + control.height * share / 2
}

internal data class ShoulderRow(
    val left: TouchControl.Default?,
    val right: TouchControl.Default?,
)

/** Where Start, Select and the menu button go in landscape, which keeps the middle of the picture clear. */
internal sealed interface LandscapePills {
    /** Select on the left with the menu button after it, Start on the right. */
    data object Sides : LandscapePills

    /** Select and Start on the left, the menu button after them. */
    data object BothLeft : LandscapePills

    /** Start and Select on the right, the menu button on the left. */
    data object BothRight : LandscapePills

    /** The menu button on the left, Start in the right half at [x] and [up], above the buttons. */
    data class StartAbove(
        val x: Float,
        val up: Float,
    ) : LandscapePills
}

/** The spots of the controls of one original pad: the two halves, the shoulder rows from the top, and the pills in landscape. */
internal data class Arrangement(
    val left: List<Spot>,
    val right: List<Spot>,
    val shoulders: List<ShoulderRow> = emptyList(),
    val pills: LandscapePills = LandscapePills.Sides,
) {
    /** How far the highest spot of the halves stands over the line above the bottom row. */
    val clusterTop: Float = (left + right).maxOf { it.top }

    /** How far the left half reaches from its edge, and the right half from its own. */
    val leftReach: Float = left.maxOf { it.reach }
    val rightReach: Float = right.maxOf { it.reach }
}

private fun spot(
    control: TouchControl.Default,
    x: Float,
    up: Float,
    diameter: Float,
): Spot = Spot(control, x, up, diameter / control.width)

/** The four buttons of a diamond centred on [x] and [up]: X on top, Y left, A right, B at the bottom. */
private fun diamond(
    x: Float,
    up: Float,
    diameter: Float = 64f,
): List<Spot> {
    val step = (diameter + DIAMOND_GAP) / sqrt(2f)
    return listOf(
        spot(TouchControl.X, x, up + step, diameter),
        spot(TouchControl.Y, x + step, up, diameter),
        spot(TouchControl.A, x - step, up, diameter),
        spot(TouchControl.B, x, up - step, diameter),
    )
}

/**
 * The spot of the band [control] (a GameCube X or Y) whose middle is at [x] and [up] at scale 1: the spot is the
 * centre of its bounds, which lies [KIDNEY_MIDDLE_SHIFT] dp before the middle, against the bulge.
 */
private fun bandSpot(
    control: TouchControl.Default,
    x: Float,
    up: Float,
): Spot {
    if (control == TouchControl.KidneyX) {
        return Spot(control, x + KIDNEY_MIDDLE_SHIFT, up, KIDNEY_SHARE)
    }
    return Spot(control, x, up - KIDNEY_MIDDLE_SHIFT, KIDNEY_SHARE)
}

private val DPAD = listOf(spot(TouchControl.Dpad, 88f, 72f, 144f))
private val STICK_OVER_DPAD =
    listOf(spot(TouchControl.LeftStick, 76f, 166f, 112f), spot(TouchControl.Dpad, 110f, 50f, 96f))

/** A and B side by side at the same height, A on the outside. */
private val LEVEL_FACES = listOf(spot(TouchControl.A, 48f, 60f, 64f), spot(TouchControl.B, 124f, 60f, 64f))

/** A and B slanted, A on the outside and higher. */
private val SLANTED_FACES = listOf(spot(TouchControl.A, 48f, 92f, 64f), spot(TouchControl.B, 120f, 60f, 64f))

private val SHOULDERS = listOf(ShoulderRow(TouchControl.L, TouchControl.R))
private val TRIGGERS_OVER_SHOULDERS =
    listOf(ShoulderRow(TouchControl.L2, TouchControl.R2), ShoulderRow(TouchControl.L, TouchControl.R))

private val TWO_BUTTON_PAD = Arrangement(DPAD, LEVEL_FACES)
private val GAME_BOY = Arrangement(DPAD, SLANTED_FACES)
private val GAME_BOY_ADVANCE = Arrangement(DPAD, SLANTED_FACES, SHOULDERS, LandscapePills.BothLeft)
private val ONE_PILL_HANDHELD = Arrangement(DPAD, SLANTED_FACES, pills = LandscapePills.StartAbove(84f, 152f))
private val SUPER_NINTENDO = Arrangement(DPAD, diamond(102f, 86f), SHOULDERS)
private val NINTENDO_DS = Arrangement(DPAD, diamond(102f, 86f), SHOULDERS, LandscapePills.BothRight)
private val NINTENDO_3DS =
    Arrangement(
        STICK_OVER_DPAD,
        diamond(91f, 76f, SMALLEST_DIAMETER) + spot(TouchControl.RightStick, 160f, 150f, SMALLEST_DIAMETER),
        TRIGGERS_OVER_SHOULDERS,
        LandscapePills.BothRight,
    )

/** The six Mega Drive buttons: A B C from left to right, and X Y Z above them. */
private val MEGA_DRIVE =
    Arrangement(
        DPAD,
        listOf(
            spot(TouchControl.A, 48f, 66f, 64f),
            spot(TouchControl.B, 118f, 52f, 64f),
            spot(TouchControl.Y, 188f, 38f, 64f),
            spot(TouchControl.RoundR, 50f, 134f, 54f),
            spot(TouchControl.X, 116f, 120f, 54f),
            spot(TouchControl.RoundL, 182f, 106f, 54f),
        ),
    )
private val PLAYSTATION =
    Arrangement(
        listOf(spot(TouchControl.Dpad, 72f, 166f, 112f), spot(TouchControl.LeftStick, 150f, 48f, 96f)),
        diamond(91f, 147f, SMALLEST_DIAMETER) + spot(TouchControl.RightStick, 152f, 48f, 92f),
        TRIGGERS_OVER_SHOULDERS,
    )
private val PSP =
    Arrangement(
        listOf(spot(TouchControl.Dpad, 84f, 168f, 128f), spot(TouchControl.LeftStick, 84f, 48f, 96f)),
        diamond(102f, 110f),
        SHOULDERS,
    )

/** The Nintendo 64: its A is the pad's B, its B the pad's Y, and the C cross is above them. */
private val NINTENDO_64 =
    Arrangement(
        listOf(spot(TouchControl.Dpad, 72f, 166f, 112f), spot(TouchControl.LeftStick, 158f, 55f, 110f)),
        listOf(
            spot(TouchControl.Cpad, 64f, 174f, 96f),
            spot(TouchControl.B, 100f, 50f, 64f),
            spot(TouchControl.Y, 158f, 96f, 64f),
        ),
        listOf(ShoulderRow(TouchControl.L, TouchControl.R), ShoulderRow(TouchControl.L2, null)),
    )

/** The GameCube: A the largest, B lower left of it, X right, Y above, the C stick below; its Z is the pad's R. */
private val GAMECUBE =
    Arrangement(
        STICK_OVER_DPAD,
        listOf(
            spot(TouchControl.A, 110f, 136f, 80f),
            spot(TouchControl.B, 172f, 104f, 48f),
            bandSpot(TouchControl.KidneyX, 40f, 144f),
            bandSpot(TouchControl.KidneyY, 118f, 206f),
            spot(TouchControl.RightStick, 122f, 44f, 84f),
        ),
        listOf(ShoulderRow(TouchControl.L2, TouchControl.R2), ShoulderRow(null, TouchControl.R)),
    )
private val DREAMCAST =
    Arrangement(STICK_OVER_DPAD, diamond(102f, 100f), listOf(ShoulderRow(TouchControl.L2, TouchControl.R2)))
private val ATARI_2600 =
    Arrangement(
        DPAD,
        listOf(spot(TouchControl.B, 80f, 72f, 72f)),
        listOf(ShoulderRow(TouchControl.L, TouchControl.L2)),
    )
private val LYNX = Arrangement(DPAD, LEVEL_FACES, SHOULDERS)
private val ARCADE =
    Arrangement(
        DPAD,
        listOf(
            spot(TouchControl.RoundL, 48f, 112f, 64f),
            spot(TouchControl.X, 120f, 112f, 64f),
            spot(TouchControl.Y, 192f, 112f, 64f),
            spot(TouchControl.RoundR, 48f, 40f, 64f),
            spot(TouchControl.A, 120f, 40f, 64f),
            spot(TouchControl.B, 192f, 40f, 64f),
        ),
    )

/** The WonderSwan held horizontally: both crosses on the left, the Y cross above the X cross. */
private val WONDERSWAN =
    Arrangement(
        listOf(spot(TouchControl.Ypad, 80f, 196f, 112f), spot(TouchControl.Dpad, 80f, 68f, 128f)),
        SLANTED_FACES,
    )
private val WONDERSWAN_VERTICAL =
    Arrangement(
        listOf(spot(TouchControl.Dpad, 84f, 68f, 128f)),
        listOf(
            spot(TouchControl.Xpad, 84f, 68f, LARGEST_CROSS),
            spot(TouchControl.RoundL, 116f, 196f, 64f),
            spot(TouchControl.RoundR, 48f, 170f, 64f),
        ),
    )

/** The arrangement of the pad [padId] (see [padOf]), or null for an id with no pad. */
internal fun arrangementOf(padId: String): Arrangement? =
    when (padId) {
        "nes", "pce", "pcecd", "sms", "atari7800" -> TWO_BUTTON_PAD
        "gb", "gbc" -> GAME_BOY
        "gba" -> GAME_BOY_ADVANCE
        "gg", "ngp", "ngc" -> ONE_PILL_HANDHELD
        "snes" -> SUPER_NINTENDO
        "nds", in DS_PAD_IDS -> NINTENDO_DS
        "3ds", in THREE_DS_PAD_IDS -> NINTENDO_3DS
        "md", "segacd" -> MEGA_DRIVE
        "psx", "ps2" -> PLAYSTATION
        "psp" -> PSP
        "n64" -> NINTENDO_64
        "gamecube" -> GAMECUBE
        "dreamcast" -> DREAMCAST
        "atari2600" -> ATARI_2600
        "lynx" -> LYNX
        "arcade", verticalPadId("arcade") -> ARCADE
        "ws", "wsc" -> WONDERSWAN
        verticalPadId("ws"), verticalPadId("wsc") -> WONDERSWAN_VERTICAL
        else -> null
    }
