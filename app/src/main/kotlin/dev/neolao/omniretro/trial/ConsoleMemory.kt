package dev.neolao.omniretro.trial

/**
 * One area of the memory of a console: [start] is its address on the console. [swapped]: the core keeps its 16-bit words
 * in the order of the phone, so the bytes of each pair are the other way round.
 */
class MemoryArea(
    val name: String,
    val start: Long,
    val size: Int,
    val swapped: Boolean,
)

/** What a console is called in panel.json, and its memory. Nothing here is about a game. */
class PanelConsole(
    val id: String,
    val areas: List<MemoryArea>,
)

/** By system. Genesis Plus GX swaps its work RAM on a little-endian device (`core/macros.h`). */
val PANEL_CONSOLES =
    mapOf(
        "md" to PanelConsole("megadrive", listOf(MemoryArea("wram", 0xFF0000, 0x10000, swapped = true))),
        "snes" to PanelConsole("supernintendo", listOf(MemoryArea("wram", 0x7E0000, 0x20000, swapped = false))),
    )

/** [size] bytes from the console address [address] of [area], in the order of the console, from what the core holds. */
fun consoleBytes(
    area: MemoryArea,
    memory: ByteArray,
    address: Long,
    size: Int,
): ByteArray {
    val from = (address - area.start).toInt()
    require(size >= 0 && address >= area.start && from + size <= minOf(area.size, memory.size)) {
        "outside the memory: ${address.toString(16)}"
    }
    if (!area.swapped) {
        return memory.copyOfRange(from, from + size)
    }
    return ByteArray(size) { memory[(from + it) xor 1] }
}
