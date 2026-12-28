package dev.neolao.omniretro.companion

import dev.neolao.omniretro.folder.TreeNode
import dev.neolao.omniretro.library.isIgnoredName
import java.io.IOException
import java.io.InputStream

private const val COMPANION_EXTENSION = ".companion"

/**
 * The companion of the game [gameFileName] among its [siblings], null without one: the one with the name of the game,
 * which the player put there for it, whatever it holds; else the first that names the content [crc] on [console], an id
 * of the companion format. Blocking.
 */
fun findCompanionFile(
    siblings: List<TreeNode>,
    gameFileName: String,
    console: String,
    crc: Long,
    open: (TreeNode) -> InputStream,
): TreeNode? {
    val companions =
        siblings.filter {
            !it.isFolder && !isIgnoredName(it.name) && it.name.endsWith(COMPANION_EXTENSION, ignoreCase = true)
        }
    val sameName = gameFileName.substringBeforeLast('.') + COMPANION_EXTENSION
    val named = companions.firstOrNull { it.name.equals(sameName, ignoreCase = true) }
    if (named != null) {
        return named
    }
    return companions.sortedBy { it.name }.firstOrNull { namesGame(it, console, crc, open) }
}

private fun namesGame(
    companion: TreeNode,
    console: String,
    crc: Long,
    open: (TreeNode) -> InputStream,
): Boolean {
    try {
        val manifest = readManifestIn(open(companion))
        return manifest != null && manifest.isFor(console, crc)
    } catch (_: IOException) {
        return false
    }
}
