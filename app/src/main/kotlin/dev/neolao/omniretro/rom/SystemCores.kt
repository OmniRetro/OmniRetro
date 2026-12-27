package dev.neolao.omniretro.rom

import java.io.File

/** The cores a system offers besides the one its platform runs by default (ADR 051). */
private val EXTRA_CORES: Map<String, List<Core>> =
    mapOf(
        "gb" to listOf(Core.MGBA),
        "gbc" to listOf(Core.MGBA),
        "ps2" to listOf(Core.PCEE2),
    )

/**
 * The cores built on PCSX2: they draw with Vulkan only, read their files in a `pcsx2` folder of their own and keep memory
 * cards in files.
 */
val PCSX2_CORES: Set<Core> = setOf(Core.ARMSX2, Core.PCEE2)

/** The name shown for a core a player can pick; the other cores are never named. Not translated: they are brand names. */
private val CORE_NAMES: Map<Core, String> =
    mapOf(
        Core.GAMBATTE to "Gambatte",
        Core.MGBA to "mGBA",
        Core.ARMSX2 to "ARMSX2",
        Core.PCEE2 to "PCEE2",
    )

/** The cores that can play [system], the default first; empty when the system is not playable. */
fun coresOf(system: String): List<Core> {
    val default = defaultCoreOf(system)
    if (default == null) {
        return emptyList()
    }
    return listOf(default) + EXTRA_CORES[system].orEmpty()
}

/**
 * The cores of [system] the APK holds, the default first: a core whose library [isPackaged] denies is neither offered nor
 * chosen, and the next one is the default (ARMSX2 has no x86_64 library). When it holds none (GameCube in the 32-bit APK), the
 * default core stays: what it requires tells the player why a game cannot start.
 */
fun offeredCoresOf(
    system: String,
    isPackaged: (Core) -> Boolean,
): List<Core> {
    val cores = coresOf(system)
    val packaged = cores.filter(isPackaged)
    if (packaged.isEmpty()) {
        return cores.take(1)
    }
    return packaged
}

/** Tells whether the library of a core is in [libraryDirectory], the native library folder of the app. */
fun corePackagedIn(libraryDirectory: File): (Core) -> Boolean = { File(libraryDirectory, it.libraryFileName).exists() }

/** The core playing [system]: the one whose id is [storedId] when the system offers it, else the first offered. */
fun chosenCoreOf(
    system: String,
    storedId: String?,
    isPackaged: (Core) -> Boolean,
): Core? {
    val offered = offeredCoresOf(system, isPackaged)
    return offered.firstOrNull { it.id == storedId } ?: offered.firstOrNull()
}

/** What to store for [core] as the choice for [system]: nothing for the default, so that it is the default again. */
fun storedCoreOf(
    system: String,
    core: Core,
): String? {
    if (core == defaultCoreOf(system)) {
        return null
    }
    return core.id
}

fun coreNameOf(core: Core): String? = CORE_NAMES[core]

/** [this] played by [core] instead of its platform's default core; a failure has no core and is unchanged. */
fun RomResolution.withCore(core: Core): RomResolution =
    when (this) {
        is RomResolution.Prepared -> copy(core = core)
        is RomResolution.Disc -> copy(core = core)
        is RomResolution.Failure -> this
    }
