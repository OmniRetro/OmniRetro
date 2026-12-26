package dev.neolao.omniretro.rom

import java.nio.ByteBuffer
import java.nio.ByteOrder

private const val CISO_MAGIC = "CISO"
private const val CISO_MAP_OFFSET = 8

/** A `.ciso` has a header of this size, then the blocks its map marks present, the first being the start of the disc. */
private const val CISO_HEADER_SIZE = 0x8000L

private const val RVZ_MAGIC = "RVZ\u0001"

/** In a `.rvz`, the first 0x80 bytes of the disc are stored as they are after the 0x48-byte file header and 16 bytes of format fields. */
private const val RVZ_DISC_HEAD_OFFSET = 0x58
private const val RVZ_DISC_HEAD_SIZE = 0x80

private fun magicOf(head: ByteArray): String = String(head, 0, 4, Charsets.ISO_8859_1)

/**
 * A `.ciso`: its first block is read as sector 0, which is all a GameCube disc header needs. Null when the file is not a CISO,
 * its blocks are smaller than a sector, or its first block is missing.
 */
internal class CisoDiscImage private constructor(
    private val open: OpenFile,
) : DiscImage {
    override fun userData(sector: Int): ByteArray? {
        if (sector != 0) {
            return null
        }
        return readAt(open, CISO_HEADER_SIZE, SECTOR_DATA_SIZE)
    }

    companion object {
        fun open(open: OpenFile): CisoDiscImage? {
            val head = readAt(open, 0, CISO_MAP_OFFSET + 1) ?: return null
            val blockSize = ByteBuffer.wrap(head, 4, 4).order(ByteOrder.LITTLE_ENDIAN).int
            val firstBlockPresent = head[CISO_MAP_OFFSET].toInt() != 0
            if (magicOf(head) != CISO_MAGIC || blockSize < SECTOR_DATA_SIZE || !firstBlockPresent) {
                return null
            }
            return CisoDiscImage(open)
        }
    }
}

/** A `.rvz`: sector 0 is the copy of the disc start the file keeps, padded with zeros. Null when the file is not one. */
internal class RvzDiscImage private constructor(
    private val discHead: ByteArray,
) : DiscImage {
    override fun userData(sector: Int): ByteArray? {
        if (sector != 0) {
            return null
        }
        return discHead.copyOf(SECTOR_DATA_SIZE)
    }

    companion object {
        fun open(open: OpenFile): RvzDiscImage? {
            val head = readAt(open, 0, RVZ_DISC_HEAD_OFFSET + RVZ_DISC_HEAD_SIZE) ?: return null
            if (magicOf(head) != RVZ_MAGIC) {
                return null
            }
            return RvzDiscImage(head.copyOfRange(RVZ_DISC_HEAD_OFFSET, RVZ_DISC_HEAD_OFFSET + RVZ_DISC_HEAD_SIZE))
        }
    }
}
