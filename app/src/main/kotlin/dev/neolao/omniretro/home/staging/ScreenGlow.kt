package dev.neolao.omniretro.home.staging

private const val CHANNEL = 0xFF
private const val OPAQUE = 0xFF000000L

/** The mean colour of [pixels] (`0xAARRGGBB`), opaque: the light a picture throws in the room. Null without a pixel. */
fun glowOf(pixels: IntArray): Long? {
    if (pixels.isEmpty()) {
        return null
    }
    var red = 0L
    var green = 0L
    var blue = 0L
    for (pixel in pixels) {
        red += (pixel shr 16) and CHANNEL
        green += (pixel shr 8) and CHANNEL
        blue += pixel and CHANNEL
    }
    val count = pixels.size
    return OPAQUE or ((red / count) shl 16) or ((green / count) shl 8) or (blue / count)
}
