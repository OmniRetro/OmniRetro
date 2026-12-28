package dev.neolao.omniretro.trial

import dev.neolao.omniretro.folder.TreeNode
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.io.InputStream
import java.util.zip.ZipInputStream

private const val MAX_FILE_BYTES = 8 * 1024 * 1024
private const val MAX_PACK_BYTES = 32 * 1024 * 1024

/** A panel read from its zip: every file is kept in memory, nothing is unpacked. */
class PanelPack(
    val fileName: String,
    val manifest: JSONObject,
    val files: Map<String, ByteArray>,
)

const val PANEL_EXTENSION = ".panel"

/** The pack to use for a game: the file [nodeId]; [otherVersion] when its manifest does not name this version of the game. */
class PanelChoice(
    val fileName: String,
    val nodeId: String,
    val otherVersion: Boolean,
)

/** The choice, null without a pack for the game, and why the packs left aside could not be read. */
class PanelSearch(
    val choice: PanelChoice?,
    val broken: List<String>,
)

/**
 * The pack beside the game [gameFileName] among its [siblings]: the one with the same name, which the player put there for
 * this game, else the first that names the game [crc] of [console]. Blocking.
 */
fun findPanelBeside(
    siblings: List<TreeNode>,
    gameFileName: String,
    console: String,
    crc: String,
    open: (TreeNode) -> InputStream,
): PanelSearch {
    val broken = mutableListOf<String>()
    val sameName = gameFileName.substringBeforeLast('.') + PANEL_EXTENSION
    val packs = siblings.filter { !it.isFolder && it.name.endsWith(PANEL_EXTENSION, ignoreCase = true) }
    for (node in packs.sortedWith(compareBy({ !it.name.equals(sameName, ignoreCase = true) }, { it.name }))) {
        val named: Boolean
        try {
            named = isFor(readPack(node.name, open(node)).manifest, console, crc)
        } catch (e: IOException) {
            broken += "${node.name}: ${e.message}"
            continue
        } catch (e: JSONException) {
            broken += "${node.name}: ${e.message}"
            continue
        }
        if (named || node.name.equals(sameName, ignoreCase = true)) {
            return PanelSearch(PanelChoice(node.name, node.id, otherVersion = !named), broken)
        }
    }
    return PanelSearch(null, broken)
}

fun readPack(
    fileName: String,
    input: InputStream,
): PanelPack {
    val files = LinkedHashMap<String, ByteArray>()
    var total = 0
    ZipInputStream(input).use { zip ->
        while (true) {
            val entry = zip.nextEntry ?: break
            if (entry.isDirectory) {
                continue
            }
            val bytes = readLimited(zip)
            total += bytes.size
            if (total > MAX_PACK_BYTES) {
                throw IOException("the pack is too big")
            }
            files[entry.name] = bytes
        }
    }
    val manifestBytes = files["panel.json"] ?: throw IOException("no panel.json")
    if ("index.html" !in files) {
        throw IOException("no index.html")
    }
    val manifest = JSONObject(manifestBytes.toString(Charsets.UTF_8))
    if (manifest.optInt("api") != 1) {
        throw IOException("made for another version of the API")
    }
    return PanelPack(fileName, manifest, files)
}

private fun readLimited(input: InputStream): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(16_384)
    while (true) {
        val count = input.read(buffer)
        if (count < 0) {
            return out.toByteArray()
        }
        out.write(buffer, 0, count)
        if (out.size() > MAX_FILE_BYTES) {
            throw IOException("a file of the pack is too big")
        }
    }
}

private fun isFor(
    manifest: JSONObject,
    console: String,
    crc: String,
): Boolean {
    val games = manifest.getJSONArray("games")
    for (index in 0 until games.length()) {
        val game = games.getJSONObject(index)
        if (game.optString("console") == console && game.optString("crc").equals(crc, ignoreCase = true)) {
            return true
        }
    }
    return false
}
