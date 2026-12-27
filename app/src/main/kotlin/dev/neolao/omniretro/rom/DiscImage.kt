package dev.neolao.omniretro.rom

const val SECTOR_DATA_SIZE = 2048

private const val CHD = "chd"
private const val CISO = "ciso"
private const val RVZ = "rvz"

/** The files whose own bytes [openDiscImage] reads as a disc; a `.cue` is read through its first track. */
val DISC_IMAGE_EXTENSIONS = setOf(CHD, "iso", "gcm", CISO, RVZ)

/** The first data track of a disc image, read one sector at a time. */
interface DiscImage {
    /**
     * The 2048 bytes of user data of [sector], or null when the image says it holds none there or cannot be read.
     * Fails with an end of file when the file ends before the sector: it may be a copy still going on.
     */
    fun userData(sector: Int): ByteArray?
}

/**
 * The image in the file [fileName]: a `.chd`, a GameCube `.ciso` or `.rvz` (whose sector 0 is all that is read), else a
 * raw or cooked track. Null when the format is not one this reads.
 */
fun openDiscImage(
    fileName: String,
    open: OpenFile,
): DiscImage? {
    val extension = extensionOf(fileName)
    if (extension == CHD) {
        return ChdDiscImage.open(open)
    }
    if (extension == CISO) {
        return CisoDiscImage.open(open)
    }
    if (extension == RVZ) {
        return RvzDiscImage.open(open)
    }
    return RawDiscImage.open(open)
}

private const val GD_ROM_HEADER_TRACK_INDEX = 2

/**
 * Which of the [trackCount] tracks of a Dreamcast disc, from 0, starts with its header: the third one, first of the high-density
 * area, or the first one of a disc with fewer tracks, which has no such area.
 */
internal fun gdRomHeaderTrackOf(trackCount: Int): Int {
    if (trackCount > GD_ROM_HEADER_TRACK_INDEX) {
        return GD_ROM_HEADER_TRACK_INDEX
    }
    return 0
}
