package dev.neolao.omniretro.save

import java.nio.ByteBuffer
import java.nio.ByteOrder

private const val CARD_CLUSTERS = 8192
private const val FIRST_TABLE_CLUSTER = 9
private const val TABLE_CLUSTERS = 32
private const val FIRST_DATA_CLUSTER = 41
private const val DATA_CLUSTERS = 8135
private const val FOLDER = 0x8427
private const val FILE = 0x8497
private const val FREE_CLUSTER = 0x7FFFFFFF

/** A save as a test puts it on a card: written on [day] December 2026 at noon, Japan time. */
class TestSave(
    val name: String,
    val day: Int = 1,
    val files: Map<String, ByteArray> = mapOf("data" to ByteArray(3000) { day.toByte() }),
)

/** The bytes of an 8 MB card holding [saves], laid out one after the other as the format describes, without the code under test. */
fun ps2TestCard(vararg saves: TestSave): ByteArray = Ps2TestCard().build(saves.toList())

private class Ps2TestCard {
    private val file = ByteArray(CARD_CLUSTERS * 2 * 528)
    private val pages = Ps2CardPages(file)
    private val table = IntArray(TABLE_CLUSTERS * 256) { if (it < DATA_CLUSTERS) FREE_CLUSTER else -1 }
    private var next = 0

    fun build(saves: List<TestSave>): ByteArray {
        file.fill(0xFF.toByte())
        writeHeader()
        val root = take((saves.size + 3) / 2)
        val entries = mutableListOf(entry(FOLDER, ".", saves.size + 2, 0, 1), entry(FOLDER, "..", 0, 0, 1))
        for ((index, save) in saves.withIndex()) {
            val folder = take((save.files.size + 3) / 2)
            val self = entry(FOLDER, ".", 0, 0, save.day, parentEntry = index + 2)
            val inFolder = mutableListOf(self, entry(FOLDER, "..", 0, 0, save.day))
            for ((name, bytes) in save.files) {
                if (bytes.isEmpty()) {
                    inFolder += entry(FILE, name, 0, -1, save.day)
                    continue
                }
                val chain = take((bytes.size + 1023) / 1024)
                write(chain, bytes)
                inFolder += entry(FILE, name, bytes.size, chain.first(), save.day)
            }
            write(folder, inFolder.reduce { all, one -> all + one })
            entries += entry(FOLDER, save.name, inFolder.size, folder.first(), save.day)
        }
        write(root, entries.reduce { all, one -> all + one })
        writeTable()
        return file
    }

    private fun writeHeader() {
        val header = buffer(1024)
        header.put("Sony PS2 Memory Card Format 1.2.0.0".toByteArray())
        header
            .putShort(0x28, 512)
            .putShort(0x2A, 2)
            .putShort(0x2C, 16)
            .putShort(0x2E, 0xFF00.toShort())
        header.putInt(0x30, CARD_CLUSTERS).putInt(0x34, FIRST_DATA_CLUSTER).putInt(0x38, DATA_CLUSTERS)
        header
            .putInt(0x3C, 0)
            .putInt(0x40, 1023)
            .putInt(0x44, 1022)
            .putInt(0x50, 8)
        header.put(0x150, 2).put(0x151, 0x2B)
        pages.writeCluster(0, header.array())
        val list = buffer(1024)
        for (index in 0 until 256) {
            list.putInt(if (index < TABLE_CLUSTERS) FIRST_TABLE_CLUSTER + index else -1)
        }
        pages.writeCluster(8, list.array())
    }

    private fun writeTable() {
        for (index in 0 until TABLE_CLUSTERS) {
            val cluster = buffer(1024)
            cluster.asIntBuffer().put(table, index * 256, 256)
            pages.writeCluster(FIRST_TABLE_CLUSTER + index, cluster.array())
        }
    }

    private fun take(count: Int): List<Int> {
        val chain = List(count) { next + it }
        next += count
        for (cluster in chain) {
            table[cluster] = (cluster + 1) or (1 shl 31)
        }
        table[chain.last()] = -1
        return chain
    }

    private fun write(
        chain: List<Int>,
        bytes: ByteArray,
    ) {
        for ((index, cluster) in chain.withIndex()) {
            val part = bytes.copyOfRange(index * 1024, minOf(bytes.size, (index + 1) * 1024))
            pages.writeCluster(FIRST_DATA_CLUSTER + cluster, part.copyOf(1024))
        }
    }

    private fun entry(
        mode: Int,
        name: String,
        length: Int,
        cluster: Int,
        day: Int,
        parentEntry: Int = 0,
    ): ByteArray {
        val entry = buffer(512)
        entry
            .putShort(0, mode.toShort())
            .putInt(4, length)
            .putInt(16, cluster)
            .putInt(20, parentEntry)
        for (time in listOf(8, 24)) {
            entry
                .put(time + 3, 12)
                .put(time + 4, day.toByte())
                .put(time + 5, 12)
                .putShort(time + 6, 2026)
        }
        name.toByteArray().forEachIndexed { index, byte -> entry.put(64 + index, byte) }
        return entry.array()
    }

    private fun buffer(size: Int): ByteBuffer = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN)
}
