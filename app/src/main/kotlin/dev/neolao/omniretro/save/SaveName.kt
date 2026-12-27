package dev.neolao.omniretro.save

import dev.neolao.omniretro.rom.SEGA_CD_SYSTEM
import dev.neolao.omniretro.rom.baseName

internal const val SAVE_EXTENSION = ".srm"

/** The backup RAM of a Sega CD, named as RetroArch does for one file per game. */
private const val CD_SAVE_EXTENSION = ".brm"

/** The saves of a game kept by the emulator in files, packed in one file (see [packSaveData]); only for backups and set-aside copies. */
private const val ARCHIVE_EXTENSION = ".zip"

/** Extension of the save state files kept next to the save RAM. */
const val STATE_EXTENSION = ".omstate"

/** The opened file's base name without its last extension; never contains a path separator. */
fun gameName(displayName: String): String {
    val name = baseName(displayName)
    val dot = name.lastIndexOf('.')
    if (dot > 0) {
        return name.substring(0, dot)
    }
    return name
}

/** `.srm`, or `.brm` on Sega CD. `.zip` where the emulator keeps its saves in files ([saveDataLayoutOf]): only backups and set-aside copies have it. */
fun saveFileName(
    gameName: String,
    system: String,
): String {
    // Whichever the PlayStation 2 card: both are files.
    if (saveDataLayoutOf(system, gameName, Ps2CardChoice.PER_GAME) != null) {
        return gameName + ARCHIVE_EXTENSION
    }
    if (system == SEGA_CD_SYSTEM) {
        return gameName + CD_SAVE_EXTENSION
    }
    return gameName + SAVE_EXTENSION
}

internal fun hasSaveExtension(name: String): Boolean = name.endsWith(SAVE_EXTENSION) || name.endsWith(CD_SAVE_EXTENSION)
