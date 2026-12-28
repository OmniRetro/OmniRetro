package dev.neolao.omniretro.trial

import dev.neolao.omniretro.display.PictureArea
import dev.neolao.omniretro.rom.GameSize
import dev.neolao.omniretro.touch.Rect
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel

/** Trial of the Nintendo 3DS (item 066), never merged as is. */
const val THREE_DS_SYSTEM = "3ds"

/** How the two screens are drawn: one above the other in portrait, side by side in landscape. */
enum class ThreeDsView(
    val coreValue: String,
    val size: GameSize,
    private val lowerScreen: PictureArea,
) {
    STACKED("default", GameSize(400, 480), PictureArea(0.1f, 0.5f, 0.9f, 1f)),
    SIDE_BY_SIDE("side_by_side", GameSize(720, 240), PictureArea(400f / 720f, 0f, 1f, 1f)),
    ;

    val coreOptions: Map<String, String> get() = mapOf("citra_layout_option" to coreValue)

    fun lowerScreenIn(picture: Rect): Rect =
        Rect(
            picture.left + picture.width * lowerScreen.left,
            picture.top + picture.height * lowerScreen.top,
            picture.left + picture.width * lowerScreen.right,
            picture.top + picture.height * lowerScreen.bottom,
        )
}

fun threeDsView(
    system: String,
    landscape: Boolean,
): ThreeDsView? {
    if (system != THREE_DS_SYSTEM) {
        return null
    }
    if (landscape) {
        return ThreeDsView.SIDE_BY_SIDE
    }
    return ThreeDsView.STACKED
}

private const val LANGUAGE_OPTION = "citra_language_value"

/** On Android the core draws with Vulkan unless the option names OpenGL. The console speaks [language] unless the player chose one. */
fun threeDsStartOptions(
    vulkan: Boolean,
    language: String,
    chosen: Map<String, String>,
): Map<String, String> {
    var api = "OpenGL"
    if (vulkan) {
        api = "Vulkan"
    }
    val options = mutableMapOf("citra_graphics_api" to api)
    if (language == "fr" && LANGUAGE_OPTION !in chosen) {
        options[LANGUAGE_OPTION] = "French"
    }
    return options
}

private const val MAGIC_OFFSET = 0x100L
private const val FIRST_PARTITION_OFFSET = 0x120L
private const val MEDIA_UNIT = 0x200L
private const val CRYPTO_FLAG_OFFSET = 0x18FL
private const val NO_CRYPTO = 0x04
private const val CARTRIDGE_MAGIC = "NCSD"
private const val PROGRAM_MAGIC = "NCCH"

/** Whether the game in [file] is encrypted, which the core refuses; false for a file of another kind. The position of [file] does not move. */
fun isEncryptedThreeDsGame(file: FileChannel): Boolean {
    var program = 0L
    if (magicAt(file, MAGIC_OFFSET) == CARTRIDGE_MAGIC) {
        val offset = bytesAt(file, FIRST_PARTITION_OFFSET, Int.SIZE_BYTES) ?: return false
        program = (offset.getInt(0).toLong() and 0xFFFFFFFFL) * MEDIA_UNIT
    }
    if (magicAt(file, program + MAGIC_OFFSET) != PROGRAM_MAGIC) {
        return false
    }
    val flags = bytesAt(file, program + CRYPTO_FLAG_OFFSET, 1) ?: return false
    return flags.get(0).toInt() and NO_CRYPTO == 0
}

private fun magicAt(
    file: FileChannel,
    position: Long,
): String? = bytesAt(file, position, CARTRIDGE_MAGIC.length)?.let { String(it.array(), Charsets.ISO_8859_1) }

private fun bytesAt(
    file: FileChannel,
    position: Long,
    count: Int,
): ByteBuffer? {
    val bytes = ByteBuffer.allocate(count).order(ByteOrder.LITTLE_ENDIAN)
    while (bytes.hasRemaining()) {
        if (file.read(bytes, position + bytes.position()) < 0) {
            return null
        }
    }
    return bytes
}
