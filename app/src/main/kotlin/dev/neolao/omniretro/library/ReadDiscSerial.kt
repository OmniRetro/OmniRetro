package dev.neolao.omniretro.library

import dev.neolao.omniretro.folder.ReadTree
import dev.neolao.omniretro.folder.TreeNode
import dev.neolao.omniretro.rom.DISC_IMAGE_EXTENSIONS
import dev.neolao.omniretro.rom.THREE_DS_SYSTEM
import dev.neolao.omniretro.rom.discSerial
import dev.neolao.omniretro.rom.extensionOf
import dev.neolao.omniretro.rom.headerTrackOf
import dev.neolao.omniretro.rom.isTrackSheet
import dev.neolao.omniretro.rom.openDiscImage
import dev.neolao.omniretro.rom.readAt
import dev.neolao.omniretro.rom.threeDsExecutableOf
import java.io.IOException

/**
 * The serial of the game [entry] of [node], read from the header of its image; null when it cannot be read now.
 * A `.cue` or `.gdi` is read through the track that has the header (see [headerTrackOf]), looked up in [siblings] (the files of its folder by lowercase
 * name, the first of two names kept, as the launch does) with the name as written; empty when it lists none, null
 * while that file is not there yet. A file of [DISC_IMAGE_EXTENSIONS] is read itself. Any other file (an `.m3u`, whose first disc
 * has an entry of its own, a `.pbp`, a `.cso`) has no serial the app reads: empty.
 * A Nintendo 3DS game has its product code, read from its executable header (empty for a file that has none, `.3dsx` included).
 * Fails with an end of file when the image ends before the bytes it needs: it may still be copied.
 */
@Throws(IOException::class)
fun readDiscSerial(
    tree: ReadTree,
    node: TreeNode,
    entry: LibraryEntry,
    siblings: Map<String, TreeNode>,
): String? {
    val system = checkNotNull(entry.system)
    if (system == THREE_DS_SYSTEM) {
        return productCodeOf(tree, node)
    }
    val extension = extensionOf(node.name)
    if (isTrackSheet(node.name)) {
        val listed = entry.references.getOrNull(headerTrackOf(system, entry.references.size)) ?: return ""
        val track = siblings[listed.lowercase()] ?: return null
        return serialOf(tree, track, system)
    }
    if (extension in DISC_IMAGE_EXTENSIONS) {
        return serialOf(tree, node, system)
    }
    return ""
}

private fun serialOf(
    tree: ReadTree,
    file: TreeNode,
    system: String,
): String {
    val image = openDiscImage(file.name) { tree.open(file.id) } ?: return ""
    return discSerial(system, image)
}

private fun productCodeOf(
    tree: ReadTree,
    file: TreeNode,
): String {
    val executable =
        threeDsExecutableOf(file.name) { offset, length ->
            readAt({ tree.open(file.id) }, offset, length) ?: ByteArray(0)
        }
    return executable?.productCode.orEmpty()
}
