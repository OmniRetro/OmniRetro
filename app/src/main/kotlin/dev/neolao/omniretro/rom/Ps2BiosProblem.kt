package dev.neolao.omniretro.rom

/** Why a file is not a BIOS the cores take. */
enum class Ps2BiosRefusal { Ps1Bios, TooSmall, TooBig, Archive, NotBios, Damaged, Incomplete, ArcadeBoard }

/** Why a game cannot start for want of a BIOS. */
sealed interface Ps2BiosProblem {
    data object NoFolder : Ps2BiosProblem

    data object FolderUnreadable : Ps2BiosProblem

    /** The only file that could be a BIOS is [fileName], and it is refused for [reason]. */
    data class OnlyRefused(
        val fileName: String,
        val reason: Ps2BiosRefusal,
    ) : Ps2BiosProblem

    data object NoneFound : Ps2BiosProblem

    data object CopyFailed : Ps2BiosProblem
}
