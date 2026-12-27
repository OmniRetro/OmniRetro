package dev.neolao.omniretro.save

import dev.neolao.omniretro.rom.Core
import dev.neolao.omniretro.rom.FLYCAST_SYSTEM_FOLDER
import java.io.File
import java.io.IOException

private const val MEMORY_CARD_PATH = "pcsx2/memcards/$PCSX2_FIRST_CARD"

internal interface FileLinks {
    /** True for a symbolic link, dangling or not; false for anything else, a missing path included. */
    fun isLink(file: File): Boolean

    /** Makes [link] a symbolic link to [target]; throws [IOException]. */
    fun link(
        target: File,
        link: File,
    )
}

/**
 * Where [core] opens the memory card of its first slot: `Mcd001.ps2` in its own system folder for ARMSX2 and in the saves folder it
 * is given for PCEE2, `dc/vmu_save_A1.bin` in its system folder for Flycast. Null for a core that has no such card.
 */
internal fun memoryCardPathOf(
    core: Core,
    systemDirectory: File,
    coreSaves: File,
): File? =
    when (core) {
        Core.ARMSX2 -> File(systemDirectory, MEMORY_CARD_PATH)
        Core.PCEE2 -> File(coreSaves, MEMORY_CARD_PATH)
        Core.FLYCAST -> File(systemDirectory, "$FLYCAST_SYSTEM_FOLDER/$FLYCAST_FIRST_CARD")
        else -> null
    }

internal sealed interface MemoryCardLink {
    data object Linked : MemoryCardLink

    data class Failed(
        val cause: IOException,
    ) : MemoryCardLink
}

/**
 * Makes [link], the place a core opens its first memory card, a link to [card], the card of the game about to start; it is
 * dangling when the game has none, and the core then creates the card through it. A link to another game's card is
 * replaced, and a real file found there (a card the core made on its own) is moved aside, never deleted. When the link cannot be made, nothing is left at
 * [link]: the game must not start with another game's card.
 */
internal fun linkMemoryCard(
    card: File,
    link: File,
    links: FileLinks,
): MemoryCardLink {
    try {
        createFolderOf(link)
        // The core creates a missing card through the link, which needs its folder.
        createFolderOf(card)
        clear(link, links)
        links.link(card, link)
    } catch (e: IOException) {
        return MemoryCardLink.Failed(e)
    }
    return MemoryCardLink.Linked
}

private fun createFolderOf(file: File) {
    val folder = file.parentFile
    if (folder == null || (!folder.isDirectory && !folder.mkdirs())) {
        throw IOException("Cannot create the folder of ${file.path}")
    }
}

private fun clear(
    link: File,
    links: FileLinks,
) {
    if (links.isLink(link)) {
        if (!link.delete()) {
            throw IOException("Cannot remove the link ${link.path}")
        }
        return
    }
    if (link.exists()) {
        moveAside(link)
    }
}

private fun moveAside(file: File) {
    var aside = File(file.parentFile, file.name + ".set-aside")
    var number = 2
    while (aside.exists()) {
        aside = File(file.parentFile, file.name + ".set-aside-" + number)
        number++
    }
    if (!file.renameTo(aside)) {
        throw IOException("Cannot move ${file.path} aside")
    }
}
