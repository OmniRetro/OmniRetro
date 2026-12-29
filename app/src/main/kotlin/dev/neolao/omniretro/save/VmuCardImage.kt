package dev.neolao.omniretro.save

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.GregorianCalendar

internal const val VMU_BLOCK_BYTES = 512
private const val VMU_BLOCKS = 256
private const val VMU_BYTES = VMU_BLOCKS * VMU_BLOCK_BYTES

/** The last block describes the card; a formatted card has 16 bytes 0x55 at its start. */
private const val ROOT_BLOCK = VMU_BLOCKS - 1
private const val ROOT_OFFSET = ROOT_BLOCK * VMU_BLOCK_BYTES
private const val FORMAT_MARK_BYTES = 16
private const val FORMAT_MARK = 0x55.toByte()
private const val FAT_BLOCK_OFFSET = ROOT_OFFSET + 0x46
private const val FAT_SIZE_OFFSET = ROOT_OFFSET + 0x48
private const val DIRECTORY_BLOCK_OFFSET = ROOT_OFFSET + 0x4A
private const val DIRECTORY_SIZE_OFFSET = ROOT_OFFSET + 0x4C
private const val USER_BLOCKS_OFFSET = ROOT_OFFSET + 0x50

private const val FAT_FREE = 0xFFFC
private const val FAT_LAST = 0xFFFA

private const val ENTRY_BYTES = 32
private const val ENTRIES_PER_BLOCK = VMU_BLOCK_BYTES / ENTRY_BYTES
private const val TYPE_OFFSET = 0
private const val FIRST_BLOCK_OFFSET = 2
private const val NAME_OFFSET = 4
private const val NAME_BYTES = 12
private const val DATE_OFFSET = 16
private const val SIZE_OFFSET = 24
private const val HEADER_OFFSET = 26
private const val DATE_FIELDS = 7
private const val HOUR_FIELD = 4

private const val TYPE_NONE: Byte = 0
private const val TYPE_DATA: Byte = 0x33
private const val TYPE_MINI_GAME: Byte = 0xCC.toByte()

private const val SHORT_DESCRIPTION_BYTES = 16
private const val LONG_DESCRIPTION_BYTES = 32

/** Whether [card] is formatted, by a game or the console. */
internal fun isFormattedVmuCard(card: ByteArray): Boolean =
    card.size == VMU_BYTES && (0 until FORMAT_MARK_BYTES).all { card[ROOT_OFFSET + it] == FORMAT_MARK }

/** A file of the directory of a card, as its 32 [bytes]: every field the app does not know is kept. */
internal class VmuEntry(
    val bytes: ByteArray,
) {
    private val fields = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)

    val type = bytes[TYPE_OFFSET]
    val isMiniGame = type == TYPE_MINI_GAME
    val exists = type != TYPE_NONE
    val firstBlock = fields.getShort(FIRST_BLOCK_OFFSET).toInt() and 0xFFFF

    /** In blocks. */
    val size = fields.getShort(SIZE_OFFSET).toInt() and 0xFFFF

    /** Where the description is, in blocks from the first one. */
    val headerBlock = fields.getShort(HEADER_OFFSET).toInt() and 0xFFFF

    val name = String(bytes, NAME_OFFSET, NAME_BYTES, Charsets.ISO_8859_1).trimEnd(' ', '\u0000')

    /**
     * In milliseconds since 1970; 0 when the date is not one. The card has no time zone: the one of the device is used, as it is
     * for the games.
     */
    val modified: Long
        get() {
            val parts = (0 until DATE_FIELDS).map { fromBcd(bytes[DATE_OFFSET + it]) }
            val (century, year, month, day) = parts
            val (hour, minute, second) = parts.drop(HOUR_FIELD)
            if (parts.any { it < 0 } || month !in 1..12 || day !in 1..31 || hour > 23 || minute > 59 || second > 59) {
                return 0L
            }
            val calendar = GregorianCalendar()
            calendar.clear()
            calendar.set(century * 100 + year, month - 1, day, hour, minute, second)
            return calendar.timeInMillis
        }

    fun at(firstBlock: Int): VmuEntry {
        val copy = bytes.copyOf()
        ByteBuffer.wrap(copy).order(ByteOrder.LITTLE_ENDIAN).putShort(FIRST_BLOCK_OFFSET, firstBlock.toShort())
        return VmuEntry(copy)
    }

    private fun fromBcd(byte: Byte): Int {
        val value = byte.toInt() and 0xFF
        val tens = value shr 4
        val units = value and 0xF
        if (tens > 9 || units > 9) {
            return -1
        }
        return tens * 10 + units
    }
}

/** A save of a card: a file of its directory with its [blocks] in the order of its chain. */
internal class VmuSave(
    val entry: VmuEntry,
    val blocks: ByteArray,
) : MemoryCardSave {
    override val name = entry.name

    /** The short and the long description of the header of the file, in Shift-JIS. */
    override val description: String
        get() {
            val start = entry.headerBlock * VMU_BLOCK_BYTES
            val short = textAt(start, SHORT_DESCRIPTION_BYTES)
            val long = textAt(start + SHORT_DESCRIPTION_BYTES, LONG_DESCRIPTION_BYTES)
            return "$short $long".trim()
        }

    override val modified = entry.modified

    override val files: SaveFiles = mapOf("data" to blocks)

    private fun textAt(
        start: Int,
        length: Int,
    ): String {
        if (start + length > blocks.size) {
            return ""
        }
        val bytes = blocks.copyOfRange(start, start + length)
        for (index in bytes.indices) {
            if (bytes[index].toInt() == 0) {
                bytes[index] = ' '.code.toByte()
            }
        }
        return String(bytes, charset("Shift_JIS")).trim()
    }
}

/**
 * The file system of a Dreamcast memory card (VMU) of 128 KB, read from the bytes of its file and changed in memory. Format: the
 * `vmufs` of KallistiOS. Every function throws [MemoryCardDamagedException] when what it reads makes no sense.
 */
internal class VmuCardImage(
    file: ByteArray,
) : MemoryCardImage<VmuSave> {
    private val raw = file.copyOf()
    private val fields = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN)
    private val fatOffset: Int
    private val directoryBlock: Int
    private val entryCount: Int
    private val userBlocks: Int

    /** For each block, the next one of its file or [FAT_FREE] or [FAT_LAST]. */
    private var fat = IntArray(VMU_BLOCKS)

    init {
        if (!isFormattedVmuCard(file)) {
            throw MemoryCardDamagedException("Not a formatted memory card")
        }
        val fatBlock = u16(FAT_BLOCK_OFFSET)
        directoryBlock = u16(DIRECTORY_BLOCK_OFFSET)
        val directoryBlocks = u16(DIRECTORY_SIZE_OFFSET)
        userBlocks = u16(USER_BLOCKS_OFFSET)
        val firstDirectoryBlock = directoryBlock - directoryBlocks + 1
        val geometryFits =
            u16(FAT_SIZE_OFFSET) == 1 &&
                directoryBlocks >= 1 &&
                firstDirectoryBlock >= userBlocks &&
                directoryBlock < fatBlock &&
                fatBlock < ROOT_BLOCK
        if (!geometryFits) {
            throw MemoryCardDamagedException("Memory card of an unknown geometry")
        }
        fatOffset = fatBlock * VMU_BLOCK_BYTES
        entryCount = directoryBlocks * ENTRIES_PER_BLOCK
        for (block in 0 until VMU_BLOCKS) {
            fat[block] = u16(fatOffset + block * Short.SIZE_BYTES)
        }
        requireNoSharedBlock()
    }

    override fun saves(): List<VmuSave> = entries().filter { it.exists }.map { VmuSave(it, readBlocks(chainOf(it))) }

    override fun put(save: VmuSave): Boolean {
        val indexes = 0 until entryCount
        val entries = entries()
        val replaced = indexes.firstOrNull { entries[it].exists && entries[it].name == save.name }
        val index = replaced ?: indexes.firstOrNull { !entries[it].exists }
        if (index == null) {
            return false
        }
        val table = fat.copyOf()
        if (replaced != null) {
            free(table, chainOf(entries[replaced]))
        }
        val chain = blocksFor(save, table)
        if (chain == null) {
            return false
        }
        for ((position, block) in chain.withIndex()) {
            if (position < chain.lastIndex) {
                table[block] = chain[position + 1]
            } else {
                table[block] = FAT_LAST
            }
            save.blocks.copyInto(
                raw,
                block * VMU_BLOCK_BYTES,
                position * VMU_BLOCK_BYTES,
                (position + 1) * VMU_BLOCK_BYTES,
            )
        }
        fat = table
        writeFat()
        writeEntry(index, save.entry.at(chain.first()).bytes)
        return true
    }

    override fun clear() {
        for (index in 0 until entryCount) {
            val entry = entryAt(index)
            if (entry.exists) {
                free(fat, chainOf(entry))
                writeEntry(index, ByteArray(ENTRY_BYTES))
            }
        }
        writeFat()
    }

    override fun toBytes(): ByteArray = raw.copyOf()

    private fun u16(offset: Int): Int = fields.getShort(offset).toInt() and 0xFFFF

    /** The directory goes down from its first block. */
    private fun entryOffset(index: Int): Int {
        val block = directoryBlock - index / ENTRIES_PER_BLOCK
        return block * VMU_BLOCK_BYTES + index % ENTRIES_PER_BLOCK * ENTRY_BYTES
    }

    private fun entryAt(index: Int): VmuEntry =
        VmuEntry(
            raw.copyOfRange(
                entryOffset(index),
                entryOffset(index) + ENTRY_BYTES,
            ),
        )

    private fun entries(): List<VmuEntry> = (0 until entryCount).map { entryAt(it) }

    private fun writeEntry(
        index: Int,
        bytes: ByteArray,
    ) {
        bytes.copyInto(raw, entryOffset(index))
    }

    private fun writeFat() {
        for (block in 0 until VMU_BLOCKS) {
            fields.putShort(fatOffset + block * Short.SIZE_BYTES, fat[block].toShort())
        }
    }

    /** The blocks of [entry], as many as it says, each in the user area and each followed by the next one. */
    private fun chainOf(entry: VmuEntry): List<Int> {
        if (!entry.exists) {
            return emptyList()
        }
        if (entry.type != TYPE_DATA && !entry.isMiniGame) {
            throw MemoryCardDamagedException("${entry.name} is neither a data file nor a mini-game")
        }
        if (entry.size < 1 || entry.size > userBlocks) {
            throw MemoryCardDamagedException("${entry.name} has an impossible size")
        }
        val chain = mutableListOf<Int>()
        var block = entry.firstBlock
        while (chain.size < entry.size) {
            if (block >= userBlocks || block in chain) {
                throw MemoryCardDamagedException("Broken chain of blocks of ${entry.name}")
            }
            chain.add(block)
            block = fat[block]
        }
        if (block != FAT_LAST) {
            throw MemoryCardDamagedException("${entry.name} is longer than its size")
        }
        return chain
    }

    private fun requireNoSharedBlock() {
        val used = mutableSetOf<Int>()
        for (entry in entries()) {
            for (block in chainOf(entry)) {
                if (!used.add(block)) {
                    throw MemoryCardDamagedException("Block $block of the memory card is used twice")
                }
            }
        }
    }

    private fun readBlocks(chain: List<Int>): ByteArray {
        val bytes = ByteArray(chain.size * VMU_BLOCK_BYTES)
        for ((position, block) in chain.withIndex()) {
            raw.copyInto(bytes, position * VMU_BLOCK_BYTES, block * VMU_BLOCK_BYTES, (block + 1) * VMU_BLOCK_BYTES)
        }
        return bytes
    }

    private fun free(
        table: IntArray,
        chain: List<Int>,
    ) {
        for (block in chain) {
            table[block] = FAT_FREE
        }
    }

    /**
     * The free blocks of [table] for [save]: a mini-game takes the first blocks of the card, a data file the highest free ones; null
     * when there are not enough.
     */
    private fun blocksFor(
        save: VmuSave,
        table: IntArray,
    ): List<Int>? {
        val count = save.blocks.size / VMU_BLOCK_BYTES
        if (save.entry.isMiniGame) {
            val start = (0 until count).toList()
            if (count > userBlocks || start.any { table[it] != FAT_FREE }) {
                return null
            }
            return start
        }
        val highest = (userBlocks - 1 downTo 0).filter { table[it] == FAT_FREE }.take(count)
        if (highest.size < count) {
            return null
        }
        return highest
    }
}
