package dev.neolao.omniretro.companion

/** [size] bytes at an [address] of the console. */
data class MemoryPlace(
    val address: Long,
    val size: Int,
)

/** [size] bytes of the memory of a console from the address [at], under the [name] the companion format gives them. */
class MemoryArea(
    val name: String,
    val at: Long,
    val size: Int,
) {
    fun holds(place: MemoryPlace): Boolean =
        place.size > 0 && place.address in at until at + size && place.size <= at + size - place.address
}

/**
 * A console whose games can have a companion: its [id] in the companion format, and the [areas] of its main memory, which
 * the core holds one after the other. [swapped]: the core holds each pair of bytes the other way round.
 */
class CompanionConsole(
    val id: String,
    val isBigEndian: Boolean,
    val areas: List<MemoryArea>,
    private val swapped: Boolean = false,
) {
    val size: Int = areas.sumOf { it.size }

    fun holds(place: MemoryPlace): Boolean = areas.any { it.holds(place) }

    /** Where the core holds each byte of [place], which must be in the memory. */
    fun offsetsOf(place: MemoryPlace): IntArray {
        val area = areas.first { it.holds(place) }
        val offsetOfArea = areas.takeWhile { it != area }.sumOf { it.size }
        val from = offsetOfArea + (place.address - area.at).toInt()
        if (swapped) {
            return IntArray(place.size) { (from + it) xor 1 }
        }
        return IntArray(place.size) { from + it }
    }

    /** The bytes of [places] one after the other, in the order of the console, from the [memory] of the core. */
    fun bytesAt(
        places: List<MemoryPlace>,
        memory: ByteArray,
    ): ByteArray {
        val bytes = ByteArray(places.sumOf { it.size })
        var next = 0
        for (place in places) {
            for (offset in offsetsOf(place)) {
                bytes[next] = memory[offset]
                next++
            }
        }
        return bytes
    }
}

private const val WORK_RAM = "work RAM"

/**
 * By system. Genesis Plus GX swaps the main memory of the Mega Drive on a little-endian device (its `core/macros.h`). The
 * addresses are those of `format/consoles.json` in the Game Companion repository.
 */
val COMPANION_CONSOLES: Map<String, CompanionConsole> =
    mapOf(
        "md" to
            CompanionConsole(
                "megadrive",
                isBigEndian = true,
                listOf(MemoryArea(WORK_RAM, 0xFF0000, 0x10000)),
                swapped = true,
            ),
        "snes" to
            CompanionConsole("supernintendo", isBigEndian = false, listOf(MemoryArea(WORK_RAM, 0x7E0000, 0x20000))),
        "gb" to CompanionConsole("gameboy", isBigEndian = false, listOf(MemoryArea(WORK_RAM, 0xC000, 0x2000))),
        "gbc" to
            CompanionConsole(
                "gameboycolor",
                isBigEndian = false,
                listOf(
                    MemoryArea("work RAM, banks 0 and 1", 0xC000, 0x2000),
                    MemoryArea("work RAM, banks 2 to 7", 0x10000, 0x6000),
                ),
            ),
    )
