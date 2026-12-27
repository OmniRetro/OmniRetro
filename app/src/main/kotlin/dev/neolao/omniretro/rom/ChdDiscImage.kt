package dev.neolao.omniretro.rom

import java.util.zip.DataFormatException
import java.util.zip.Inflater

/** A raw sector of a CD, without the subcode that [CHD_FRAME_BYTES] counts. */
private const val SECTOR_BYTES = 2352
private const val MAX_MAP_BYTES = 8 shl 20
private const val MAX_METADATA = 64
private const val METADATA_HEADER_SIZE = 16
private const val MAX_METADATA_BYTES = 4096
private const val LENGTH_FIELD_MASK = 0xFFFFFF
private const val SHORT_LENGTH_LIMIT = 65536
private val TRACK_TAGS = setOf("CHT2", "CHTR")

/** The metadata of a DVD: it holds no track, the sectors follow one another from the start. */
private const val DVD_TAG = "DVD "
private val TRACK_TYPE = Regex("""TRACK:(\d+)\s+TYPE:(\S+)""")

/** Where the user data starts in a frame of 2352 bytes, by the CHD name of the track type; audio and 2324-byte form 2 hold none. */
private val DATA_OFFSET_OF_TYPE =
    mapOf(
        "MODE1" to 0,
        "MODE1_RAW" to 16,
        "MODE2_RAW" to 24,
        "MODE2" to 8,
        "MODE2_FORM1" to 0,
        "MODE2_FORM_MIX" to 8,
    )

/** A hunk once decoded: [bytes] hold frames of [stride] bytes whose first 2352 are the sector. */
private class Hunk(
    val index: Int,
    val bytes: ByteArray,
    val stride: Int,
)

/**
 * The first data track of a CHD v5 of the CD codecs `cdlz` and `cdzl` (and uncompressed hunks), read through the
 * header, the map and the hunk holding the sector asked: the track starts at frame 0. A DVD (2048-byte units and the
 * metadata `DVD `) is read the same way with the codecs `lzma` and `zlib`. Hunks that refer to a parent
 * and other codecs give no sector. The subcode and the sync and error-correction bytes that a CD hunk drops are not
 * needed for the user data, so they are not rebuilt.
 */
internal class ChdDiscImage private constructor(
    private val open: OpenFile,
    private val header: ChdHeader,
    private val map: ChdMap,
    private val dataOffset: Int,
) : DiscImage {
    private val hunkBytes = header.hunkBytes
    private val unitsPerHunk = hunkBytes / header.unitBytes
    private var cached: Hunk? = null

    override fun userData(sector: Int): ByteArray? {
        if (sector < 0 || sector >= header.unitCount) {
            return null
        }
        val hunk = hunkOf(sector / unitsPerHunk) ?: return null
        val start = (sector % unitsPerHunk) * hunk.stride + dataOffset
        return hunk.bytes.copyOfRange(start, start + SECTOR_DATA_SIZE)
    }

    private fun hunkOf(index: Int): Hunk? {
        val known = cached
        if (known != null && known.index == index) {
            return known
        }
        val hunk = readHunk(index) ?: return null
        cached = hunk
        return hunk
    }

    private fun readHunk(index: Int): Hunk? {
        var entry = index
        if (map.types[entry].toInt() == ChdHunkType.SELF) {
            // A hunk stored once and referred to by the identical ones; a chain of references is refused.
            val target = map.offsets[entry]
            if (target < 0 || target >= map.hunkCount) {
                return null
            }
            entry = target.toInt()
        }
        val type = map.types[entry].toInt()
        val offset = map.offsets[entry]
        val length = map.lengths[entry]
        if (type == ChdHunkType.UNCOMPRESSED && offset == 0L) {
            // The file starts with its header: a hunk the map puts there is one of zeros that chdman does not store.
            return Hunk(index, ByteArray(hunkBytes), header.unitBytes)
        }
        if (type == ChdHunkType.UNCOMPRESSED) {
            val bytes = readAt(open, offset, hunkBytes) ?: return null
            return Hunk(index, bytes, header.unitBytes)
        }
        if (type > ChdHunkType.LAST_CODEC || length <= 0 || length > hunkBytes) {
            return null
        }
        val stored = readAt(open, offset, length) ?: return null
        if (header.isDvd) {
            val bytes = decodeDvdHunk(header.codecs[type], stored) ?: return null
            return Hunk(index, bytes, header.unitBytes)
        }
        val bytes = decodeCdHunk(header.codecs[type], stored) ?: return null
        return Hunk(index, bytes, SECTOR_BYTES)
    }

    /**
     * The sectors of a hunk of a DVD, which the codec compresses whole.
     * shortcut: a hunk chdman stored with the Huffman or FLAC codec (its default codecs) gives no sector, so such a disc may keep
     * its file name for a title; only `lzma`, `zlib` and uncompressed hunks are read.
     */
    private fun decodeDvdHunk(
        codec: String,
        stored: ByteArray,
    ): ByteArray? {
        if (codec == CODEC_LZMA) {
            return lzmaDecode(stored, 0, stored.size, hunkBytes)
        }
        if (codec == CODEC_ZLIB) {
            return inflate(stored, 0, stored.size, hunkBytes)
        }
        return null
    }

    /** The sectors of a `cdlz` or `cdzl` hunk: an error-correction bitmap, the length of the sector data, the sector data, the subcode. */
    private fun decodeCdHunk(
        codec: String,
        stored: ByteArray,
    ): ByteArray? {
        val frames = unitsPerHunk
        val bitmapBytes = (frames + 7) / 8
        val lengthBytes = if (hunkBytes < SHORT_LENGTH_LIMIT) 2 else 3
        val dataStart = bitmapBytes + lengthBytes
        if (stored.size < dataStart) {
            return null
        }
        val dataLength = bigEndian(stored, bitmapBytes, lengthBytes)
        if (dataLength > stored.size - dataStart) {
            return null
        }
        val dataEnd = dataStart + dataLength.toInt()
        val size = frames * SECTOR_BYTES
        if (codec == CODEC_CDLZ) {
            return lzmaDecode(stored, dataStart, dataEnd, size)
        }
        if (codec == CODEC_CDZL) {
            return inflate(stored, dataStart, dataEnd, size)
        }
        return null
    }

    companion object {
        /**
         * The image of a CHD file; null when it is not a v5 CD CHD this reads, or any part of it is out of bounds.
         * Fails with an end of file when the file ends before a part it needs (see [readAt]).
         */
        fun open(open: OpenFile): ChdDiscImage? {
            val bytes = readAt(open, 0, CHD_HEADER_SIZE) ?: return null
            val header = ChdHeader.parse(bytes) ?: return null
            val map = readMap(open, header) ?: return null
            val dataOffset = dataOffsetOf(open, header) ?: return null
            return ChdDiscImage(open, header, map, dataOffset)
        }

        private fun readMap(
            open: OpenFile,
            header: ChdHeader,
        ): ChdMap? {
            if (header.codecs[0] == CODEC_NONE) {
                val bytes = readAt(open, header.mapOffset, header.hunkCount * 4) ?: return null
                return uncompressedChdMap(bytes, header.hunkBytes)
            }
            val mapHeader = readAt(open, header.mapOffset, CHD_MAP_HEADER_SIZE) ?: return null
            val dataLength = bigEndian(mapHeader, 0, 4)
            if (dataLength > MAX_MAP_BYTES) {
                return null
            }
            val whole = readAt(open, header.mapOffset, CHD_MAP_HEADER_SIZE + dataLength.toInt()) ?: return null
            return compressedChdMap(whole, header.hunkCount, header.hunkBytes)
        }

        /**
         * Where the user data starts in a unit: 0 for a DVD, which has the `DVD ` metadata; for a CD the offset of the first
         * track from its metadata. Null for audio, an unknown type or no metadata of the kind.
         */
        private fun dataOffsetOf(
            open: OpenFile,
            header: ChdHeader,
        ): Int? {
            if (header.isDvd) {
                if (hasMetadata(open, header.metadataOffset, DVD_TAG)) {
                    return 0
                }
                return null
            }
            val type = firstTrackType(open, header.metadataOffset) ?: return null
            return DATA_OFFSET_OF_TYPE[type]
        }

        private fun hasMetadata(
            open: OpenFile,
            first: Long,
            wanted: String,
        ): Boolean = findMetadata(open, first) { tag, _, _ -> true.takeIf { tag == wanted } } == true

        private fun firstTrackType(
            open: OpenFile,
            first: Long,
        ): String? =
            findMetadata(open, first) { tag, dataOffset, length ->
                if (tag in TRACK_TAGS) {
                    firstTrackTypeIn(open, dataOffset, length)
                } else {
                    null
                }
            }

        private fun firstTrackTypeIn(
            open: OpenFile,
            dataOffset: Long,
            length: Int,
        ): String? {
            val text = readAt(open, dataOffset, length) ?: return null
            val match = TRACK_TYPE.find(String(text, Charsets.ISO_8859_1))
            if (match != null && match.groupValues[1] == "1") {
                return match.groupValues[2]
            }
            return null
        }

        /** What [visit] answers first for the metadata entries from the one at [first]: its tag, the offset of its data and its length. */
        private fun <T : Any> findMetadata(
            open: OpenFile,
            first: Long,
            visit: (tag: String, dataOffset: Long, length: Int) -> T?,
        ): T? {
            var offset = first
            var visited = 0
            while (offset > 0 && visited < MAX_METADATA) {
                val header = readAt(open, offset, METADATA_HEADER_SIZE) ?: return null
                val length = (bigEndian(header, 4, 4) and LENGTH_FIELD_MASK.toLong()).toInt()
                if (length > MAX_METADATA_BYTES) {
                    return null
                }
                val found = visit(String(header, 0, 4, Charsets.ISO_8859_1), offset + METADATA_HEADER_SIZE, length)
                if (found != null) {
                    return found
                }
                offset = bigEndian(header, 8, 8)
                visited++
            }
            return null
        }
    }
}

private fun inflate(
    input: ByteArray,
    from: Int,
    to: Int,
    size: Int,
): ByteArray? {
    val inflater = Inflater(true)
    try {
        inflater.setInput(input, from, to - from)
        val output = ByteArray(size)
        var done = 0
        while (done < size) {
            val count = inflater.inflate(output, done, size - done)
            if (count == 0 && (inflater.finished() || inflater.needsInput() || inflater.needsDictionary())) {
                return null
            }
            done += count
        }
        return output
    } catch (e: DataFormatException) {
        return null
    } finally {
        inflater.end()
    }
}
