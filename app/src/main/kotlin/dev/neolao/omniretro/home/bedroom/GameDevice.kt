package dev.neolao.omniretro.home.bedroom

import dev.neolao.omniretro.rom.ARCADE_SYSTEM
import dev.neolao.omniretro.rom.ScreenKind
import dev.neolao.omniretro.rom.screenOf

/** What shows the game being played in the bedroom: the device it was played on in its days. */
sealed interface GameDevice {
    data class Television(
        val model: TelevisionModel,
    ) : GameDevice

    data class Handheld(
        val photo: HandheldPhoto,
    ) : GameDevice

    data object ArcadeCabinet : GameDevice
}

enum class TelevisionModel {
    /** In a wooden case, with round buttons and an antenna. */
    Wooden,

    /** Large and dark, with a rounded screen. */
    Dark,

    /** Silver, with a flat screen. */
    Silver,
}

private const val FIRST_DARK_YEAR = 1983
private const val FIRST_SILVER_YEAR = 1994

/** The year each home console was first sold, anywhere. */
internal val HOME_CONSOLE_YEARS =
    mapOf(
        "atari2600" to 1977,
        "nes" to 1983,
        "sms" to 1985,
        "atari7800" to 1986,
        "pce" to 1987,
        "md" to 1988,
        "pcecd" to 1988,
        "snes" to 1990,
        "segacd" to 1991,
        "psx" to 1994,
        "n64" to 1996,
        "dreamcast" to 1998,
        "ps2" to 2000,
        "gamecube" to 2001,
    )

/** The television of the year [year]. */
internal fun televisionOf(year: Int): TelevisionModel {
    if (year < FIRST_DARK_YEAR) {
        return TelevisionModel.Wooden
    }
    if (year < FIRST_SILVER_YEAR) {
        return TelevisionModel.Dark
    }
    return TelevisionModel.Silver
}

/** The device the games of [system] show on. */
fun deviceOf(system: String): GameDevice {
    if (system == ARCADE_SYSTEM) {
        return GameDevice.ArcadeCabinet
    }
    if (screenOf(system) == ScreenKind.Handheld) {
        return GameDevice.Handheld(HANDHELD_PHOTOS.getValue(system))
    }
    return GameDevice.Television(televisionOf(HOME_CONSOLE_YEARS.getValue(system)))
}
