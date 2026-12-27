package dev.neolao.omniretro.save

import java.io.IOException

/**
 * What tells whether the player saved in the game of [serial] since an autosave: [archive], its saves as [packSaveData] packed
 * them, or on the shared card only those its disc made, so that playing another game changes nothing. The whole card when it
 * is damaged or has no save of that serial: a few games save under the serial of another version.
 */
internal fun comparedSaves(
    archive: ByteArray,
    layout: SaveDataLayout?,
    serial: String,
): ByteArray {
    if (layout !is Ps2SharedCard || archive.isEmpty()) {
        return archive
    }
    try {
        val card = unpackSaveData(archive)[layout.cardName]?.get(layout.cardName)
        if (card == null) {
            return archive
        }
        val saves = Ps2CardImage(card).saves().filter { it.serial == serial }
        if (saves.isEmpty()) {
            return archive
        }
        val digests = saves.sortedBy { it.name }.map { it.name + "/" + digestOf(it.files) }
        return digests.joinToString("\n").toByteArray()
    } catch (e: IOException) {
        return archive
    }
}
