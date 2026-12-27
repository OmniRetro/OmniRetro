package dev.neolao.omniretro.save

import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** The card is damaged, or of a kind the app does not know. */
internal class Ps2CardDamagedException(
    message: String,
) : IOException(message)

private const val PAGE_LENGTH_OFFSET = 0x28
private const val PAGES_PER_CLUSTER_OFFSET = 0x2A
private const val PAGES_PER_BLOCK_OFFSET = 0x2C
private const val FIRST_DATA_CLUSTER_OFFSET = 0x34
private const val DATA_CLUSTERS_OFFSET = 0x38
private const val ROOT_CLUSTER_OFFSET = 0x3C
private const val BACKUP_BLOCK_OFFSET = 0x40
private const val BACKUP_STATE_BLOCK_OFFSET = 0x44
private const val TABLE_LIST_OFFSET = 0x50
private const val TABLE_LIST_SIZE = 32

private const val ENTRIES_PER_TABLE_CLUSTER = CARD_CLUSTER_BYTES / Int.SIZE_BYTES
private const val USED = 1 shl 31
private const val FREE = USED.inv()
private const val CHAIN_END = -1
private const val ENTRIES_PER_CLUSTER = CARD_CLUSTER_BYTES / CARD_ENTRY_BYTES
private const val SELF_AND_PARENT = 2

/** Saves have no folder in their folder, or hardly: more is a damaged card whose folders loop. */
private const val MAX_DEPTH = 8

/**
 * The file system of a formatted PlayStation 2 memory card, read from the bytes of its `.ps2` file and changed in memory. Format:
 * "PlayStation 2 Memory Card File System", Ross Ridge. Every function throws [Ps2CardDamagedException] when what it reads makes no sense.
 */
internal class Ps2CardImage(
    file: ByteArray,
) {
    private val raw = file.copyOf()
    private val pages = Ps2CardPages(raw)
    private val firstDataCluster: Int
    private val rootCluster: Int

    /** The clusters of the allocation table, and its entries: for each data cluster, whether it is used and the next one of its chain. */
    private val tableClusters: List<Int>
    private val table: IntArray
    private val dataClusters: Int

    init {
        if (!isFormattedCard(file)) {
            throw Ps2CardDamagedException("Not a formatted memory card")
        }
        val header = littleEndian(pages.readCluster(0))
        val pagesPerBlock = header.getShort(PAGES_PER_BLOCK_OFFSET).toInt()
        val clusterBytes = header.getShort(PAGE_LENGTH_OFFSET) * header.getShort(PAGES_PER_CLUSTER_OFFSET)
        if (clusterBytes != CARD_CLUSTER_BYTES || pagesPerBlock < 2) {
            throw Ps2CardDamagedException("Memory card of an unknown geometry")
        }
        val clustersPerBlock = pagesPerBlock * CARD_ENTRY_BYTES / CARD_CLUSTER_BYTES
        val backupBlock = header.getInt(BACKUP_BLOCK_OFFSET)
        val backupStateBlock = header.getInt(BACKUP_STATE_BLOCK_OFFSET)
        requireNoPendingRepair(backupStateBlock * clustersPerBlock)
        firstDataCluster = header.getInt(FIRST_DATA_CLUSTER_OFFSET)
        rootCluster = header.getInt(ROOT_CLUSTER_OFFSET)
        dataClusters =
            minOf(
                header.getInt(DATA_CLUSTERS_OFFSET),
                minOf(backupBlock, backupStateBlock) * clustersPerBlock - firstDataCluster,
            )
        if (firstDataCluster < 1 || dataClusters !in 1..pages.clusterCount - firstDataCluster) {
            throw Ps2CardDamagedException("Memory card with an impossible size")
        }
        tableClusters = tableClustersIn(header)
        table = readTable()
        requireNoSharedCluster()
    }

    /** Every save but the settings of the console. */
    fun saves(): List<Ps2CardSave> =
        readRoot()
            .drop(SELF_AND_PARENT)
            .filter { it.isSave() }
            .map { Ps2CardSave(readFolder(it)) }

    private fun Ps2CardEntry.isSave(): Boolean = exists && isFolder && !isConsoleSettings(name)

    /** Writes [save], in place of the one of the same name if any; false, and nothing changes, when the card has no room for it. */
    fun put(save: Ps2CardSave): Boolean {
        val root = readRoot()
        val replaced = root.indexOfFirst { it.isSaveNamed(save.name) }
        val reusable = root.indices.firstOrNull { it >= SELF_AND_PARENT && !root[it].exists }
        var available = freeClusters()
        var needed = clustersFor(save.folder)
        if (replaced >= 0) {
            available += clustersFor(readFolder(root[replaced]))
        } else if (reusable == null && root.size % ENTRIES_PER_CLUSTER == 0) {
            needed++
        }
        if (needed > available) {
            return false
        }
        val index: Int
        if (replaced >= 0) {
            free(root[replaced])
            index = replaced
        } else if (reusable != null) {
            index = reusable
        } else {
            index = root.size
            growRoot(root)
        }
        val cluster = writeFolder(save.folder, rootCluster, index)
        writeRootEntry(index, save.folder.entry.at(cluster, SELF_AND_PARENT + save.folder.items.size))
        return true
    }

    /** Frees every save but the settings of the console. */
    fun clear() {
        for ((index, entry) in readRoot().withIndex()) {
            if (index >= SELF_AND_PARENT && entry.isSave()) {
                free(entry)
                writeRootEntry(index, entry.deleted())
            }
        }
    }

    fun toBytes(): ByteArray {
        for ((index, cluster) in tableClusters.withIndex()) {
            val bytes = ByteArray(CARD_CLUSTER_BYTES)
            littleEndian(bytes).asIntBuffer().put(table, index * ENTRIES_PER_TABLE_CLUSTER, ENTRIES_PER_TABLE_CLUSTER)
            pages.writeCluster(cluster, bytes)
        }
        return raw.copyOf()
    }

    /**
     * The console writes the allocation table through a backup: a card left in the middle of it is repaired by the next game,
     * which would undo part of what is written here.
     */
    private fun requireNoPendingRepair(cluster: Int) {
        val state = littleEndian(pages.readCluster(cluster)).getInt(0)
        if (state != -1 && state != 0) {
            throw Ps2CardDamagedException("The last writing to the memory card was interrupted")
        }
    }

    private fun tableClustersIn(header: ByteBuffer): List<Int> {
        val count = (dataClusters + ENTRIES_PER_TABLE_CLUSTER - 1) / ENTRIES_PER_TABLE_CLUSTER
        if (count > TABLE_LIST_SIZE * ENTRIES_PER_TABLE_CLUSTER) {
            throw Ps2CardDamagedException("Memory card with too large an allocation table")
        }
        return List(count) {
            val list = header.getInt(TABLE_LIST_OFFSET + it / ENTRIES_PER_TABLE_CLUSTER * Int.SIZE_BYTES)
            littleEndian(pages.readCluster(list)).getInt(it % ENTRIES_PER_TABLE_CLUSTER * Int.SIZE_BYTES)
        }
    }

    private fun readTable(): IntArray {
        val entries = IntArray(tableClusters.size * ENTRIES_PER_TABLE_CLUSTER)
        for ((index, cluster) in tableClusters.withIndex()) {
            littleEndian(pages.readCluster(cluster))
                .asIntBuffer()
                .get(entries, index * ENTRIES_PER_TABLE_CLUSTER, ENTRIES_PER_TABLE_CLUSTER)
        }
        return entries
    }

    private fun isUsed(cluster: Int): Boolean = table[cluster] and USED != 0

    private fun freeClusters(): Int = (0 until dataClusters).count { !isUsed(it) }

    /** The clusters of a file or folder that starts at [first]. */
    private fun chainFrom(first: Int): List<Int> {
        val chain = mutableListOf<Int>()
        var cluster = first
        while (true) {
            if (cluster !in 0 until dataClusters || !isUsed(cluster) || chain.size == dataClusters) {
                throw Ps2CardDamagedException("Broken chain of clusters from $first")
            }
            chain.add(cluster)
            if (table[cluster] == CHAIN_END) {
                return chain
            }
            cluster = table[cluster] and USED.inv()
        }
    }

    private fun readChain(
        first: Int,
        size: Int,
    ): ByteArray {
        val chain = chainFrom(first)
        if (size < 0 || size > chain.size.toLong() * CARD_CLUSTER_BYTES) {
            throw Ps2CardDamagedException("A file or folder is longer than its clusters")
        }
        val bytes = ByteArray(size)
        for (index in 0 until clustersOf(size)) {
            val start = index * CARD_CLUSTER_BYTES
            val cluster = pages.readCluster(firstDataCluster + chain[index])
            cluster.copyInto(bytes, start, 0, minOf(CARD_CLUSTER_BYTES, size - start))
        }
        return bytes
    }

    private fun readEntries(
        first: Int,
        count: Int,
    ): List<Ps2CardEntry> {
        if (count !in SELF_AND_PARENT..dataClusters * ENTRIES_PER_CLUSTER) {
            throw Ps2CardDamagedException("A folder has an impossible length")
        }
        val bytes = readChain(first, count * CARD_ENTRY_BYTES)
        return List(count) {
            Ps2CardEntry(bytes.copyOfRange(it * CARD_ENTRY_BYTES, (it + 1) * CARD_ENTRY_BYTES))
        }
    }

    /** Every entry of the root, deleted ones too; its first one holds how many there are. */
    private fun readRoot(): List<Ps2CardEntry> {
        val self = Ps2CardEntry(readChain(rootCluster, CARD_ENTRY_BYTES))
        if (!self.isFolder || self.name != ".") {
            throw Ps2CardDamagedException("The memory card has no root folder")
        }
        return readEntries(rootCluster, self.length)
    }

    /** Two files on the same clusters are a damaged card, which could also make its reading endless. */
    private fun requireNoSharedCluster() {
        val seen = BooleanArray(dataClusters)
        markClusters(chainFrom(rootCluster), seen)
        for (entry in readRoot().drop(SELF_AND_PARENT)) {
            markEntry(entry, seen, 0)
        }
    }

    private fun markEntry(
        entry: Ps2CardEntry,
        seen: BooleanArray,
        depth: Int,
    ) {
        if (!entry.exists || !entry.isFolder && entry.length == 0) {
            return
        }
        markClusters(chainFrom(entry.cluster), seen)
        if (!entry.isFolder) {
            return
        }
        if (depth > MAX_DEPTH) {
            throw Ps2CardDamagedException("The folders of the memory card are too deep")
        }
        for (item in readEntries(entry.cluster, entry.length).drop(SELF_AND_PARENT)) {
            markEntry(item, seen, depth + 1)
        }
    }

    private fun markClusters(
        chain: List<Int>,
        seen: BooleanArray,
    ) {
        for (cluster in chain) {
            if (seen[cluster]) {
                throw Ps2CardDamagedException("Cluster $cluster of the memory card is used twice")
            }
            seen[cluster] = true
        }
    }

    private fun Ps2CardEntry.isSaveNamed(name: String): Boolean = exists && isFolder && this.name == name

    private fun readFolder(entry: Ps2CardEntry): Ps2CardFolder {
        val entries = readEntries(entry.cluster, entry.length)
        val items = entries.drop(SELF_AND_PARENT).filter { it.exists }.map { readItem(it) }
        return Ps2CardFolder(entry, self = entries[0], parent = entries[1], items)
    }

    private fun readItem(entry: Ps2CardEntry): Ps2CardItem {
        if (entry.isFolder) {
            return readFolder(entry)
        }
        if (!entry.isFile) {
            throw Ps2CardDamagedException("${entry.name} is neither a file nor a folder")
        }
        if (entry.length == 0) {
            return Ps2CardFile(entry, ByteArray(0))
        }
        return Ps2CardFile(entry, readChain(entry.cluster, entry.length))
    }

    private fun clustersOf(size: Int): Int = (size + CARD_CLUSTER_BYTES - 1) / CARD_CLUSTER_BYTES

    private fun clustersFor(item: Ps2CardItem): Int =
        when (item) {
            is Ps2CardFile -> clustersOf(item.bytes.size)
            is Ps2CardFolder ->
                clustersOf((SELF_AND_PARENT + item.items.size) * CARD_ENTRY_BYTES) +
                    item.items.sumOf { clustersFor(it) }
        }

    /** Frees the clusters of the folder [entry] and of all it holds. */
    private fun free(entry: Ps2CardEntry) {
        if (entry.isFolder) {
            readEntries(entry.cluster, entry.length).drop(SELF_AND_PARENT).filter { it.exists }.forEach { free(it) }
        }
        // An empty file has no cluster, whatever its entry says.
        if (!entry.isFolder && entry.length == 0) {
            return
        }
        for (cluster in chainFrom(entry.cluster)) {
            table[cluster] = FREE
        }
    }

    /** Takes [count] free clusters, chained; the caller made sure there are enough. */
    private fun allocate(count: Int): List<Int> {
        val chain =
            (0 until dataClusters)
                .asSequence()
                .filter { !isUsed(it) }
                .take(count)
                .toList()
        for ((cluster, next) in chain.zipWithNext()) {
            table[cluster] = next or USED
        }
        table[chain.last()] = CHAIN_END
        return chain
    }

    /** Writes [bytes] to new clusters; the first of them, or [NO_CLUSTER] when there is nothing to write. */
    private fun writeNew(bytes: ByteArray): Int {
        if (bytes.isEmpty()) {
            return NO_CLUSTER
        }
        val chain = allocate(clustersOf(bytes.size))
        writeTo(chain, bytes)
        return chain.first()
    }

    private fun writeTo(
        chain: List<Int>,
        bytes: ByteArray,
    ) {
        val padded = bytes.copyOf(chain.size * CARD_CLUSTER_BYTES)
        for ((index, cluster) in chain.withIndex()) {
            val start = index * CARD_CLUSTER_BYTES
            pages.writeCluster(firstDataCluster + cluster, padded.copyOfRange(start, start + CARD_CLUSTER_BYTES))
        }
    }

    /** Writes [folder], whose entry is at [index] of the folder at [parentCluster]; its first cluster. */
    private fun writeFolder(
        folder: Ps2CardFolder,
        parentCluster: Int,
        index: Int,
    ): Int {
        val chain = allocate(clustersOf((SELF_AND_PARENT + folder.items.size) * CARD_ENTRY_BYTES))
        val entries = mutableListOf(folder.self.pointingTo(parentCluster, index), folder.parent)
        for (item in folder.items) {
            val entry =
                when (item) {
                    is Ps2CardFile -> item.entry.at(writeNew(item.bytes), item.bytes.size)
                    is Ps2CardFolder -> {
                        val cluster = writeFolder(item, chain.first(), entries.size)
                        item.entry.at(cluster, SELF_AND_PARENT + item.items.size)
                    }
                }
            entries.add(entry)
        }
        writeTo(chain, entries.map { it.toBytes() }.reduce { written, entry -> written + entry })
        return chain.first()
    }

    /** Makes room for one entry after those of [root]. */
    private fun growRoot(root: List<Ps2CardEntry>) {
        val chain = chainFrom(rootCluster)
        if (root.size == chain.size * ENTRIES_PER_CLUSTER) {
            val added = allocate(1)
            writeTo(added, ByteArray(0))
            table[chain.last()] = added.first() or USED
        }
        writeRootEntry(0, root[0].at(root[0].cluster, root.size + 1))
    }

    private fun writeRootEntry(
        index: Int,
        entry: Ps2CardEntry,
    ) {
        val cluster = firstDataCluster + chainFrom(rootCluster)[index / ENTRIES_PER_CLUSTER]
        val bytes = pages.readCluster(cluster)
        entry.toBytes().copyInto(bytes, index % ENTRIES_PER_CLUSTER * CARD_ENTRY_BYTES)
        pages.writeCluster(cluster, bytes)
    }

    private fun littleEndian(bytes: ByteArray): ByteBuffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
}
