package dev.neolao.omniretro.ui

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

/** No screen is larger; a picture past it was not taken by the app. */
private const val MAX_PICTURE_SIDE = 8192

/** More than the largest thumbnail shows. */
private const val MAX_DECODED_SIDE = 2048

/**
 * By how much to divide a picture of [width] by [height] pixels when it is read, a power of two; null for a picture not to
 * read at all. A file of a few kilobytes can announce a picture that no memory holds.
 */
internal fun pictureReduction(
    width: Int,
    height: Int,
): Int? {
    if (width !in 1..MAX_PICTURE_SIDE || height !in 1..MAX_PICTURE_SIDE) {
        return null
    }
    var reduction = 1
    while (maxOf(width, height) / reduction > MAX_DECODED_SIDE) {
        reduction *= 2
    }
    return reduction
}

/** The picture kept in a save state, which may come from another device; null when it is not one. Slow: off the main thread. */
internal fun decodeSavedPicture(png: ByteArray): ImageBitmap? {
    val options = BitmapFactory.Options()
    options.inJustDecodeBounds = true
    BitmapFactory.decodeByteArray(png, 0, png.size, options)
    val reduction = pictureReduction(options.outWidth, options.outHeight)
    if (reduction == null) {
        return null
    }
    options.inJustDecodeBounds = false
    options.inSampleSize = reduction
    return BitmapFactory.decodeByteArray(png, 0, png.size, options)?.asImageBitmap()
}
