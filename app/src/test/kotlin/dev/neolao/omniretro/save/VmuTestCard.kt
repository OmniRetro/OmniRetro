package dev.neolao.omniretro.save

import java.util.GregorianCalendar

private const val BLOCK = 512
private const val ROOT = 255 * BLOCK
private const val FAT_BLOCK = 254
private const val FIRST_DIRECTORY_BLOCK = 253
private const val USER_BLOCKS = 200
private const val FREE = 0xFFFC
private const val LAST = 0xFFFA

/**
 * A save as a test puts it on a card, written on [day] December 2026 at noon. [at] lists its blocks; without it, a data file takes
 * the highest free ones and a [miniGame] the first ones.
 */
class TestVmuSave(
    val name: String,
    val day: Int = 1,
    val blocks: Int = 2,
    val description: String = "",
    val longDescription: String = "",
    val miniGame: Boolean = false,
    val at: List<Int>? = null,
    val fill: Int = day,
    val copyFlag: Int = 0,
    val headerBlock: Int = 0,
)

/** When a test save of [day] was written, in milliseconds since 1970, in the zone of the device. */
fun vmuDate(day: Int): Long {
    val calendar = GregorianCalendar()
    calendar.clear()
    calendar.set(2026, 11, day, 12, 0, 0)
    return calendar.timeInMillis
}

/**
 * The bytes of a card of 128 KB holding [saves] in the order given, laid out as `vmufs.h` of KallistiOS describes (root block 255,
 * FAT block 254, directory from block 253 down), without the code under test.
 */
fun vmuTestCard(
    vararg saves: TestVmuSave,
    directoryBlocks: Int = 13,
): ByteArray {
    val card = ByteArray(256 * BLOCK)
    val fat = IntArray(256) { FREE }
    card.fill(0x55, ROOT, ROOT + 16)
    putShort(card, ROOT + 0x46, FAT_BLOCK)
    putShort(card, ROOT + 0x48, 1)
    putShort(card, ROOT + 0x4A, FIRST_DIRECTORY_BLOCK)
    putShort(card, ROOT + 0x4C, directoryBlocks)
    putShort(card, ROOT + 0x50, USER_BLOCKS)
    fat[255] = LAST
    fat[FAT_BLOCK] = LAST
    for (block in FIRST_DIRECTORY_BLOCK downTo FIRST_DIRECTORY_BLOCK - directoryBlocks + 1) {
        fat[block] = block - 1
    }
    fat[FIRST_DIRECTORY_BLOCK - directoryBlocks + 1] = LAST
    var highest = USER_BLOCKS - 1
    var lowest = 0
    for ((index, save) in saves.withIndex()) {
        val chain: List<Int>
        if (save.at != null) {
            chain = save.at
        } else if (save.miniGame) {
            chain = (lowest until lowest + save.blocks).toList()
            lowest += save.blocks
        } else {
            chain = (highest downTo highest - save.blocks + 1).toList()
            highest -= save.blocks
        }
        for ((position, block) in chain.withIndex()) {
            fat[block] = LAST
            if (position < chain.lastIndex) {
                fat[block] = chain[position + 1]
            }
            card.fill(save.fill.toByte(), block * BLOCK, (block + 1) * BLOCK)
        }
        writeHeader(card, chain[save.headerBlock] * BLOCK, save)
        writeEntry(card, index, save, chain.first())
    }
    for (block in 0 until 256) {
        putShort(card, FAT_BLOCK * BLOCK + 2 * block, fat[block])
    }
    return card
}

private fun writeHeader(
    card: ByteArray,
    start: Int,
    save: TestVmuSave,
) {
    val shortText = save.description.toByteArray(charset("Shift_JIS"))
    val longText = save.longDescription.toByteArray(charset("Shift_JIS"))
    card.fill(' '.code.toByte(), start, start + 16)
    shortText.copyInto(card, start)
    card.fill(0, start + 16, start + 48)
    longText.copyInto(card, start + 16)
}

private fun writeEntry(
    card: ByteArray,
    index: Int,
    save: TestVmuSave,
    first: Int,
) {
    val start = (FIRST_DIRECTORY_BLOCK - index / 16) * BLOCK + index % 16 * 32
    card[start] = if (save.miniGame) 0xCC.toByte() else 0x33
    card[start + 1] = save.copyFlag.toByte()
    putShort(card, start + 2, first)
    val name = save.name.toByteArray(Charsets.ISO_8859_1)
    card.fill(' '.code.toByte(), start + 4, start + 16)
    name.copyInto(card, start + 4)
    val date = listOf(0x20, 0x26, 0x12, bcd(save.day), 0x12, 0, 0, 0)
    date.forEachIndexed { position, value -> card[start + 16 + position] = value.toByte() }
    var size = save.blocks
    if (save.at != null) {
        size = save.at.size
    }
    putShort(card, start + 24, size)
    putShort(card, start + 26, save.headerBlock)
}

private fun bcd(value: Int): Int = value / 10 * 16 + value % 10

private fun putShort(
    card: ByteArray,
    offset: Int,
    value: Int,
) {
    card[offset] = value.toByte()
    card[offset + 1] = (value shr 8).toByte()
}

/** Sets the entry of the FAT of [block] on a card of [vmuTestCard]. */
fun setFat(
    card: ByteArray,
    block: Int,
    value: Int,
) = putShort(card, FAT_BLOCK * BLOCK + 2 * block, value)
