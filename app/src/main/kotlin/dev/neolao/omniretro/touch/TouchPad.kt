package dev.neolao.omniretro.touch

import dev.neolao.omniretro.display.DsLayout
import dev.neolao.omniretro.display.twoScreenCoreOf
import dev.neolao.omniretro.rom.DS_SYSTEM
import dev.neolao.omniretro.rom.THREE_DS_SYSTEM

private val GBA_PAD =
    listOf(
        TouchControl.Dpad,
        TouchControl.A,
        TouchControl.B,
        TouchControl.L,
        TouchControl.R,
        TouchControl.Start,
        TouchControl.Select,
    )

private val TWO_BUTTON_PAD =
    listOf(TouchControl.Dpad, TouchControl.A, TouchControl.B, TouchControl.Start, TouchControl.Select)

/**
 * The six button Mega Drive pad as Genesis Plus GX reads the RetroPad: Y, B and A are its A, B and C buttons, and the
 * round L, X and the round R its X, Y and Z.
 */
internal val MEGA_DRIVE_PAD =
    listOf(
        TouchControl.Dpad,
        TouchControl.Y,
        TouchControl.B,
        TouchControl.A,
        TouchControl.RoundL,
        TouchControl.X,
        TouchControl.RoundR,
        TouchControl.Start,
    )

/** The Master System, Game Gear and Neo Geo Pocket have two buttons and one Start-like pill; the RetroPad B comes first. */
private val ONE_PILL_PAD = listOf(TouchControl.Dpad, TouchControl.B, TouchControl.A, TouchControl.Start)

/** The WonderSwan held horizontally: the X pad is the D-pad, the Y pad sends R2, R, L2 and L. */
private val WONDERSWAN_PAD =
    listOf(TouchControl.Dpad, TouchControl.Ypad, TouchControl.A, TouchControl.B, TouchControl.Start)

/**
 * The WonderSwan held vertically: the core reads the D-pad as the Y pad (Y1 to Y4), the X pad sends the RetroPad Y, X,
 * A and B as X1 to X4, and the round A and B send the RetroPad L and R.
 */
private val WONDERSWAN_VERTICAL_PAD =
    listOf(TouchControl.Dpad, TouchControl.Xpad, TouchControl.RoundL, TouchControl.RoundR, TouchControl.Start)

/** Six face buttons (the RetroPad B, A, Y, X, L and R, the last two round, drawn in that order), Select as Coin and Start. */
internal val ARCADE_PAD =
    listOf(
        TouchControl.Dpad,
        TouchControl.B,
        TouchControl.A,
        TouchControl.Y,
        TouchControl.X,
        TouchControl.RoundL,
        TouchControl.RoundR,
        TouchControl.Start,
        TouchControl.Select,
    )

private const val VERTICAL_SUFFIX = "_vertical"

/** Stella reads the RetroPad B as the fire button, Start as Reset, Select as Select, and L and L2 as the left difficulty A and B. */
private val ATARI_2600_PAD =
    listOf(
        TouchControl.Dpad,
        TouchControl.B,
        TouchControl.L,
        TouchControl.L2,
        TouchControl.Start,
        TouchControl.Select,
    )

/** ProSystem reads the RetroPad B and A as buttons 1 and 2 and Start as Pause. */
private val ATARI_7800_PAD =
    listOf(TouchControl.Dpad, TouchControl.B, TouchControl.A, TouchControl.Start, TouchControl.Select)

/** Handy reads L and R as Option 1 and Option 2 and Start as Pause. */
private val LYNX_PAD =
    listOf(
        TouchControl.Dpad,
        TouchControl.A,
        TouchControl.B,
        TouchControl.L,
        TouchControl.R,
        TouchControl.Start,
    )

/**
 * The PlayStation pad with its two sticks: the RetroPad B, A, Y and X are its cross, circle, square and triangle. The 3DS
 * has the same controls: the RetroPad A, B, X and Y are its own, L2 and R2 are ZL and ZR, the left stick is the circle
 * pad and the right one the C-stick.
 */
private val PSX_PAD =
    listOf(
        TouchControl.Dpad,
        TouchControl.LeftStick,
        TouchControl.RightStick,
        TouchControl.A,
        TouchControl.B,
        TouchControl.X,
        TouchControl.Y,
        TouchControl.L,
        TouchControl.R,
        TouchControl.L2,
        TouchControl.R2,
        TouchControl.Start,
        TouchControl.Select,
    )

/** The PSP has one stick and no L2 or R2: the PlayStation pad's other controls. */
private val PSP_PAD = PSX_PAD - setOf(TouchControl.RightStick, TouchControl.L2, TouchControl.R2)

/**
 * The Nintendo 64 as Mupen64Plus-Next reads the RetroPad: its A is the RetroPad B, its B the RetroPad Y, Z is L2, and
 * the C cross pushes the right stick, which the core reads as the C buttons; the analog stick is the left one.
 */
private val N64_PAD =
    listOf(
        TouchControl.Dpad,
        TouchControl.LeftStick,
        TouchControl.Cpad,
        TouchControl.Y,
        TouchControl.B,
        TouchControl.L2,
        TouchControl.L,
        TouchControl.R,
        TouchControl.Start,
    )

/**
 * The GameCube as the Dolphin core reads the RetroPad: its A, B, X and Y are the RetroPad A, B, X and Y, Z is the
 * RetroPad R, the L and R triggers are L2 and R2, the main stick is the left one and the C stick the right one.
 */
private val GAMECUBE_PAD =
    listOf(
        TouchControl.Dpad,
        TouchControl.LeftStick,
        TouchControl.RightStick,
        TouchControl.A,
        TouchControl.B,
        TouchControl.KidneyX,
        TouchControl.KidneyY,
        TouchControl.L2,
        TouchControl.R2,
        TouchControl.R,
        TouchControl.Start,
    )

/** The Dreamcast as the Flycast core reads the RetroPad: its A, B, X and Y are B, A, Y and X, its triggers L2 and R2. */
private val DREAMCAST_PAD =
    listOf(
        TouchControl.Dpad,
        TouchControl.LeftStick,
        TouchControl.A,
        TouchControl.B,
        TouchControl.X,
        TouchControl.Y,
        TouchControl.L2,
        TouchControl.R2,
        TouchControl.Start,
    )

private val SNES_PAD =
    listOf(
        TouchControl.Dpad,
        TouchControl.A,
        TouchControl.B,
        TouchControl.X,
        TouchControl.Y,
        TouchControl.L,
        TouchControl.R,
        TouchControl.Start,
        TouchControl.Select,
    )

/** The pad id of a game of the two-screen [system] drawn in [layout]: each screen layout keeps its own touch layouts. */
fun dsPadId(
    system: String,
    layout: DsLayout,
): String =
    when (layout) {
        DsLayout.STACKED -> "${system}_stacked"
        DsLayout.SIDE_BY_SIDE -> "${system}_side"
        DsLayout.HYBRID -> "${system}_hybrid"
        DsLayout.ONE_SCREEN -> "${system}_one"
    }

/** The screen layout whose pad id for [system] is [padId]; null for any other id, the bare system one included. */
fun dsLayoutOfPadId(
    system: String,
    padId: String,
): DsLayout? = DsLayout.entries.firstOrNull { dsPadId(system, it) == padId }

internal val DS_PAD_IDS = DsLayout.entries.map { dsPadId(DS_SYSTEM, it) }.toSet()
internal val THREE_DS_PAD_IDS = DsLayout.entries.map { dsPadId(THREE_DS_SYSTEM, it) }.toSet()

/**
 * The default controls of the pad [padId], in drawing order: exactly its buttons. A pad id is a system id as the game
 * library names it, [verticalPadId] of a system, or [dsPadId] of a Nintendo DS or 3DS screen layout. Null for an id with no
 * known pad: it has no touch controls.
 */
fun padOf(padId: String): List<TouchControl.Default>? =
    when (padId) {
        "gba" -> GBA_PAD
        "nes", "gb", "gbc", "pce", "pcecd" -> TWO_BUTTON_PAD
        "md", "segacd" -> MEGA_DRIVE_PAD
        "psx", "ps2", "3ds", in THREE_DS_PAD_IDS -> PSX_PAD
        "psp" -> PSP_PAD
        "n64" -> N64_PAD
        "gamecube" -> GAMECUBE_PAD
        "dreamcast" -> DREAMCAST_PAD
        "sms", "gg", "ngp", "ngc" -> ONE_PILL_PAD
        "snes", "nds", in DS_PAD_IDS -> SNES_PAD
        "atari2600" -> ATARI_2600_PAD
        "atari7800" -> ATARI_7800_PAD
        "lynx" -> LYNX_PAD
        "ws", "wsc" -> WONDERSWAN_PAD
        "ws$VERTICAL_SUFFIX", "wsc$VERTICAL_SUFFIX" -> WONDERSWAN_VERTICAL_PAD
        "arcade", "arcade$VERTICAL_SUFFIX" -> ARCADE_PAD
        else -> null
    }

/** The pad id of [system] held vertically. */
fun verticalPadId(system: String): String = system + VERTICAL_SUFFIX

/** The pad ids of [system] whose buttons can differ: its own, then the vertical one when the console has it. */
fun padIdsOf(system: String): List<String> {
    val vertical = verticalPadId(system)
    if (padOf(vertical) == null) {
        return listOf(system)
    }
    return listOf(system, vertical)
}

/** The pad ids of [system] whose touch layouts the player can edit: one per screen layout of a two-screen console, else [padIdsOf]. */
fun touchPadIdsOf(system: String): List<String> {
    if (twoScreenCoreOf(system) != null) {
        return DsLayout.entries.map { dsPadId(system, it) }
    }
    return padIdsOf(system)
}

/** The buttons a combination can press on [pad]: the pad's own buttons that are not the D-pad, in button order. */
fun comboButtonsOf(pad: List<TouchControl.Default>): List<PadButton> =
    pad.flatMap { it.buttons }.filter { it in COMBO_BUTTONS }.sorted()

/** Whether the pad [padId] of [system] is for one screen shown at a time, which the Screen action switches. */
fun showsOneScreen(
    system: String,
    padId: String,
): Boolean = dsLayoutOfPadId(system, padId) == DsLayout.ONE_SCREEN
