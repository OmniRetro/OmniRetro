package dev.neolao.omniretro.ui

/** The colours of one theme as `0xAARRGGBB`, named as in `.ux/style.md`. */
data class Palette(
    val background: Long,
    val surface: Long,
    val surfaceHigh: Long,
    val text: Long,
    val textMuted: Long,
    val border: Long,
    val outline: Long,
    val primary: Long,
    val onPrimary: Long,
    val primaryContainer: Long,
    val onPrimaryContainer: Long,
    val focus: Long,
    val focusHalo: Long,
    val error: Long,
    val onError: Long,
    val success: Long,
    val warning: Long,
    val info: Long,
    val symbolCross: Long,
    val symbolCircle: Long,
    val symbolSquare: Long,
    val symbolTriangle: Long,
)

val LightPalette =
    Palette(
        background = 0xFFF6F5FB,
        surface = 0xFFFFFFFF,
        surfaceHigh = 0xFFECEAF6,
        text = 0xFF1C1B2A,
        textMuted = 0xFF5A5873,
        border = 0xFFC9C6DC,
        outline = 0xFF7C7898,
        primary = 0xFF5B2FD6,
        onPrimary = 0xFFFFFFFF,
        primaryContainer = 0xFFE6DEFF,
        onPrimaryContainer = 0xFF24115F,
        focus = 0xFF1C1B2A,
        focusHalo = 0xFFFFFFFF,
        error = 0xFFB3261E,
        onError = 0xFFFFFFFF,
        success = 0xFF1B6E3A,
        warning = 0xFF8A5A00,
        info = 0xFF1F5FA8,
        symbolCross = 0xFF2F5FD0,
        symbolCircle = 0xFFC62828,
        symbolSquare = 0xFFB0237A,
        symbolTriangle = 0xFF1B7A4B,
    )

val DarkPalette =
    Palette(
        background = 0xFF0F0E17,
        surface = 0xFF1A1927,
        surfaceHigh = 0xFF25243A,
        text = 0xFFECEAF7,
        textMuted = 0xFFA9A6C4,
        border = 0xFF4A4868,
        outline = 0xFF8A88AE,
        primary = 0xFFB9A4FF,
        onPrimary = 0xFF1B0B4D,
        primaryContainer = 0xFF3A2A78,
        onPrimaryContainer = 0xFFE6DEFF,
        focus = 0xFFFFFFFF,
        focusHalo = 0xFF0F0E17,
        error = 0xFFF2B8B5,
        onError = 0xFF601410,
        success = 0xFF7DD99A,
        warning = 0xFFF5C451,
        info = 0xFF9CC5FF,
        symbolCross = 0xFF8DB8FF,
        symbolCircle = 0xFFFF8A8A,
        symbolSquare = 0xFFF7A3D3,
        symbolTriangle = 0xFF5FD99D,
    )

private const val SCRIM_ALPHA = 0xE6L

/** The pause menu and touch editor backdrop over the game, the same in both themes: the dark background at 90 % opacity. */
val SCRIM_COLOR: Long = (SCRIM_ALPHA shl 24) or (DarkPalette.background and 0xFFFFFFL)
