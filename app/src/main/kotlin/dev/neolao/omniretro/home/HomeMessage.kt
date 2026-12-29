package dev.neolao.omniretro.home

import dev.neolao.omniretro.rom.Ps2BiosProblem
import dev.neolao.omniretro.rom.RomResolution

/** The message above the tabs; [asksForBios] when it says the game lacks a BIOS, which choosing a BIOS folder answers. */
data class HomeMessage(
    val text: String,
    val asksForBios: Boolean = false,
)

fun homeMessageOf(
    failure: RomResolution.Failure,
    text: String,
): HomeMessage = HomeMessage(text, asksForBios(failure))

/** Null when the message asked for a BIOS: the next launch says again if the folder lacks it. */
fun HomeMessage?.afterBiosFolderChosen(): HomeMessage? {
    if (this == null || asksForBios) {
        return null
    }
    return this
}

private fun asksForBios(failure: RomResolution.Failure): Boolean =
    when (failure) {
        is RomResolution.Failure.MissingBios -> true
        is RomResolution.Failure.WrongVersionBios -> true
        is RomResolution.Failure.Ps2Bios -> asksForBios(failure.problem)
        is RomResolution.Failure.Unsupported -> false
        is RomResolution.Failure.CorruptZip -> false
        is RomResolution.Failure.Empty -> false
        is RomResolution.Failure.Unreadable -> false
        is RomResolution.Failure.MissingParent -> false
        is RomResolution.Failure.MissingDiscFile -> false
        is RomResolution.Failure.NeedsGles3 -> false
        is RomResolution.Failure.NeedsVulkan -> false
        is RomResolution.Failure.NeedsVulkanOrGles32 -> false
        is RomResolution.Failure.Needs64Bit -> false
        is RomResolution.Failure.NeedsArm64 -> false
        is RomResolution.Failure.Encrypted -> false
        is RomResolution.Failure.CoreFilesFailed -> false
    }

private fun asksForBios(problem: Ps2BiosProblem): Boolean =
    when (problem) {
        Ps2BiosProblem.NoFolder -> true
        Ps2BiosProblem.FolderUnreadable -> true
        is Ps2BiosProblem.OnlyRefused -> true
        Ps2BiosProblem.NoneFound -> true
        Ps2BiosProblem.CopyFailed -> false
    }
