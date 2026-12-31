package dev.neolao.omniretro.folder

import java.io.IOException

/**
 * What [read] gives, or an [IOException] when the memory cannot hold [name]: a folder synced with another device may hold a
 * file of any size under the name of a save.
 */
internal fun <T> withinMemory(
    name: String,
    read: () -> T,
): T {
    try {
        return read()
    } catch (e: OutOfMemoryError) {
        throw IOException("$name is too large", e)
    }
}
