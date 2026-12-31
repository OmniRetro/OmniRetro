package dev.neolao.omniretro.folder

import java.io.IOException
import java.io.InputStream

/** A file or folder of a [ReadTree]; [id] is opaque to callers. [lastModified] is in milliseconds. */
class TreeNode(
    val name: String,
    val id: String,
    val isFolder: Boolean,
    val size: Long,
    val lastModified: Long,
)

/** Folders nested deeper are left out: no library needs them, and each level of a scan costs stack and one slow query. */
const val MAX_FOLDER_DEPTH = 32

/** A read-only folder tree, free of Android types. Every failure, whatever the provider, is an [IOException]. */
interface ReadTree {
    val rootId: String

    /** The files and folders directly inside [dirId]. */
    @Throws(IOException::class)
    fun children(dirId: String): List<TreeNode>

    @Throws(IOException::class)
    fun open(id: String): InputStream
}

/** Gives [visit] every file of the tree but our scratch files, folder after folder, down to [MAX_FOLDER_DEPTH] levels. */
@Throws(IOException::class)
fun ReadTree.forEachFile(visit: (TreeNode) -> Unit) = visitFolder(this, rootId, depth = 0, visit)

private fun visitFolder(
    tree: ReadTree,
    dirId: String,
    depth: Int,
    visit: (TreeNode) -> Unit,
) {
    for (node in tree.children(dirId)) {
        if (node.name.startsWith(SCRATCH_PREFIX)) {
            continue
        }
        if (!node.isFolder) {
            visit(node)
        } else if (depth < MAX_FOLDER_DEPTH) {
            visitFolder(tree, node.id, depth + 1, visit)
        }
    }
}
