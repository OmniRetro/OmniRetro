package dev.neolao.omniretro.companion

/** [size] bytes at an [address] of the console. */
data class MemoryPlace(
    val address: Long,
    val size: Int,
)

/**
 * A console whose games can have a companion: its [id] in the companion format, and its main memory, [size] bytes from
 * the address [at]. [swapped]: the core holds each pair of bytes the other way round.
 */
class CompanionConsole(
    val id: String,
    val isBigEndian: Boolean,
    val at: Long,
    val size: Int,
    private val swapped: Boolean,
) {
    fun holds(place: MemoryPlace): Boolean =
        place.size > 0 && place.address in at until at + size && place.size <= at + size - place.address

    /** Where the core holds each byte of [place], which must be in the memory. */
    fun offsetsOf(place: MemoryPlace): IntArray {
        val from = (place.address - at).toInt()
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

/** By system. Genesis Plus GX swaps the main memory of the Mega Drive on a little-endian device (its `core/macros.h`). */
val COMPANION_CONSOLES: Map<String, CompanionConsole> =
    mapOf(
        "md" to CompanionConsole("megadrive", isBigEndian = true, at = 0xFF0000, size = 0x10000, swapped = true),
        "snes" to
            CompanionConsole(
                "supernintendo",
                isBigEndian = false,
                at = 0x7E0000,
                size = 0x20000,
                swapped = false,
            ),
    )
