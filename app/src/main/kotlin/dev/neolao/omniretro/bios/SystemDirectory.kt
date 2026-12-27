package dev.neolao.omniretro.bios

import dev.neolao.omniretro.rom.Core
import dev.neolao.omniretro.rom.PCSX2_CORES
import java.io.File

/** The libretro system directory under [filesDir] that most cores share: where the cores look for BIOS files and where they are copied. */
fun systemDirectory(filesDir: File): File = File(filesDir, "system")

/** The system directory given to [core]. The PCSX2 ones have their own: their resource files differ under the same names. */
fun systemDirectory(
    filesDir: File,
    core: Core,
): File {
    if (core in PCSX2_CORES) {
        return File(systemDirectory(filesDir), core.id)
    }
    return systemDirectory(filesDir)
}
