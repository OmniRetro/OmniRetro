package dev.neolao.omniretro.settings

import dev.neolao.omniretro.R
import dev.neolao.omniretro.bios.Ps2Zone
import dev.neolao.omniretro.rom.Ps2BiosRefusal

val PS2_REFUSAL_TEXTS: Map<Ps2BiosRefusal, Int> =
    mapOf(
        Ps2BiosRefusal.Ps1Bios to R.string.settings_bios_ps2_ps1,
        Ps2BiosRefusal.TooSmall to R.string.settings_bios_ps2_too_small,
        Ps2BiosRefusal.TooBig to R.string.settings_bios_ps2_too_big,
        Ps2BiosRefusal.Archive to R.string.settings_bios_ps2_archive,
        Ps2BiosRefusal.NotBios to R.string.settings_bios_ps2_not_bios,
        Ps2BiosRefusal.Damaged to R.string.settings_bios_ps2_damaged,
        Ps2BiosRefusal.Incomplete to R.string.settings_bios_ps2_incomplete,
        Ps2BiosRefusal.ArcadeBoard to R.string.settings_bios_ps2_arcade,
    )

/** A BIOS of [Ps2Zone.Arcade] is refused: it has no text. */
val PS2_ZONE_TEXTS: Map<Ps2Zone, Int> =
    mapOf(
        Ps2Zone.Japan to R.string.settings_bios_zone_japan,
        Ps2Zone.Usa to R.string.settings_bios_zone_usa,
        Ps2Zone.Europe to R.string.settings_bios_zone_europe,
        Ps2Zone.Asia to R.string.settings_bios_zone_asia,
        Ps2Zone.China to R.string.settings_bios_zone_china,
        Ps2Zone.Other to R.string.settings_bios_zone_other,
    )
