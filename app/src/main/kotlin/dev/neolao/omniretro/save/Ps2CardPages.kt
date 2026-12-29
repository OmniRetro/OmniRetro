package dev.neolao.omniretro.save

private const val PAGE_BYTES = 512
private const val SPARE_BYTES = 16
private const val RAW_PAGE_BYTES = PAGE_BYTES + SPARE_BYTES
private const val PAGES_PER_CLUSTER = 2
internal const val CARD_CLUSTER_BYTES = PAGE_BYTES * PAGES_PER_CLUSTER

/** Each part of 128 bytes of a page has a code of 3 bytes in the spare bytes of the page; the last 4 are unused. */
private const val CODED_BYTES = 128
private const val CODE_BYTES = 3
private const val COLUMN_BITS = 0x77
private const val LINE_BITS = 0x7F
private val COLUMN_MASKS = intArrayOf(0x55, 0x33, 0x0F, 0x00, 0xAA, 0xCC, 0xF0)
private val COLUMN_PARITIES = IntArray(256) { columnParityOf(it) }

private const val ERASED = 0xFF.toByte()

private fun columnParityOf(value: Int): Int {
    var parity = 0
    for ((bit, mask) in COLUMN_MASKS.withIndex()) {
        parity = parity or (parityOf(value and mask) shl bit)
    }
    return parity
}

private fun parityOf(value: Int): Int = Integer.bitCount(value) and 1

/** The pages of a PlayStation 2 memory card, in the bytes [raw] of its file: 512 bytes and their error correction codes each. */
internal class Ps2CardPages(
    private val raw: ByteArray,
) {
    val clusterCount = raw.size / (RAW_PAGE_BYTES * PAGES_PER_CLUSTER)

    /** Throws [MemoryCardDamagedException] when the cluster is out of the card or does not match its codes. */
    fun readCluster(cluster: Int): ByteArray {
        requireOnCard(cluster)
        val bytes = ByteArray(CARD_CLUSTER_BYTES)
        for (page in 0 until PAGES_PER_CLUSTER) {
            val start = pageStart(cluster, page)
            if (!isErased(start) && !matchesCodes(start)) {
                throw MemoryCardDamagedException("Cluster $cluster of the memory card does not match its codes")
            }
            raw.copyInto(bytes, page * PAGE_BYTES, start, start + PAGE_BYTES)
        }
        return bytes
    }

    fun writeCluster(
        cluster: Int,
        bytes: ByteArray,
    ) {
        requireOnCard(cluster)
        for (page in 0 until PAGES_PER_CLUSTER) {
            val start = pageStart(cluster, page)
            bytes.copyInto(raw, start, page * PAGE_BYTES, (page + 1) * PAGE_BYTES)
            raw.fill(0, start + PAGE_BYTES, start + RAW_PAGE_BYTES)
            for (part in 0 until PAGE_BYTES / CODED_BYTES) {
                codeOf(start + part * CODED_BYTES).copyInto(raw, start + PAGE_BYTES + part * CODE_BYTES)
            }
        }
    }

    private fun requireOnCard(cluster: Int) {
        if (cluster !in 0 until clusterCount) {
            throw MemoryCardDamagedException("Cluster $cluster is out of the memory card")
        }
    }

    private fun pageStart(
        cluster: Int,
        page: Int,
    ): Int = (cluster * PAGES_PER_CLUSTER + page) * RAW_PAGE_BYTES

    /** An erased page has no codes. */
    private fun isErased(start: Int): Boolean = (start until start + RAW_PAGE_BYTES).all { raw[it] == ERASED }

    private fun matchesCodes(start: Int): Boolean {
        for (part in 0 until PAGE_BYTES / CODED_BYTES) {
            val code = codeOf(start + part * CODED_BYTES)
            val stored = start + PAGE_BYTES + part * CODE_BYTES
            val sameColumns = (code[0].toInt() xor raw[stored].toInt()) and COLUMN_BITS == 0
            val sameLines =
                (1 until CODE_BYTES).all {
                    (code[it].toInt() xor raw[stored + it].toInt()) and LINE_BITS ==
                        0
                }
            if (!sameColumns || !sameLines) {
                return false
            }
        }
        return true
    }

    /** The Hamming code of the 128 bytes from [start]: the parity of the columns of bits, then that of the lines, twice. */
    private fun codeOf(start: Int): ByteArray {
        var columns = COLUMN_BITS
        var invertedLines = LINE_BITS
        var lines = LINE_BITS
        for (line in 0 until CODED_BYTES) {
            val value = raw[start + line].toInt() and 0xFF
            columns = columns xor COLUMN_PARITIES[value]
            if (parityOf(value) == 1) {
                invertedLines = invertedLines xor line.inv()
                lines = lines xor line
            }
        }
        return byteArrayOf(columns.toByte(), (invertedLines and LINE_BITS).toByte(), lines.toByte())
    }
}
