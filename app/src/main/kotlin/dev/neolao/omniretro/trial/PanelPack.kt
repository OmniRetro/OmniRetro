package dev.neolao.omniretro.trial

import dev.neolao.omniretro.folder.ReadTree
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

/** What the panels folder holds for a game: the first pack that names it, and why other packs could not be read. */
class PanelSearch(
    val pack: PanelPack?,
    val broken: List<String>,
)

/** Looks in [folder] for the pack of the game [crc] of [console]. Blocking. */
fun findPanel(
    folder: ReadTree,
    console: String,
    crc: String,
): PanelSearch {
    val broken = mutableListOf<String>()
    for (node in folder.children(folder.rootId).sortedBy { it.name }) {
        if (node.isFolder || !node.name.endsWith(".zip", ignoreCase = true)) {
            continue
        }
        try {
            val pack = readPack(node.name, folder.open(node.id))
            if (isFor(pack.manifest, console, crc)) {
                return PanelSearch(pack, broken)
            }
        } catch (e: IOException) {
            broken += "${node.name}: ${e.message}"
        } catch (e: JSONException) {
            broken += "${node.name}: ${e.message}"
        } catch (e: IllegalArgumentException) {
            broken += "${node.name}: ${e.message}"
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
