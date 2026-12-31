package dev.neolao.omniretro.companion

import dev.neolao.omniretro.untrusted.jsonObjectOf
import org.json.JSONException
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.zip.ZipInputStream

private const val MANIFEST_FILE = "companion.json"
const val COMPANION_PAGE = "index.html"
private const val MAX_FILE_BYTES = 8 * 1024 * 1024
private const val MAX_TOTAL_BYTES = 32 * 1024 * 1024

/** A companion read from its file: everything stays in memory, nothing is unpacked. [changes] is what it can do to the game. */
class CompanionContent(
    val manifest: CompanionManifest,
    val files: Map<String, ByteArray>,
    val changes: Map<String, CompanionChange>,
) {
    /** Whether it is made for this version of the game; one that names no game is made for any. */
    fun suits(
        console: String,
        crc: Long,
    ): Boolean = manifest.isForAnyGame || manifest.isFor(console, crc)
}

sealed interface CompanionReading {
    class Ready(
        val companion: CompanionContent,
    ) : CompanionReading

    data object NewerFormat : CompanionReading

    /** [cause] is for the log. */
    class Damaged(
        val cause: Exception,
    ) : CompanionReading
}

/** Reads a whole companion for a game of [console], and closes [input]. Blocking. */
fun readCompanion(
    input: InputStream,
    console: CompanionConsole,
): CompanionReading {
    try {
        val files = mutableMapOf<String, ByteArray>()
        input.use { readFiles(it) { name, bytes -> files[name] = bytes } }
        val manifestBytes = files[MANIFEST_FILE]
        if (manifestBytes == null) {
            throw IOException("no $MANIFEST_FILE")
        }
        val json = jsonObjectOf(manifestBytes.toString(Charsets.UTF_8))
        // Before anything else: a later version may describe the rest in another way.
        if (json.getInt("api") > COMPANION_API) {
            return CompanionReading.NewerFormat
        }
        val manifest = CompanionManifest.of(json)
        if (COMPANION_PAGE !in files) {
            throw IOException("no $COMPANION_PAGE")
        }
        return CompanionReading.Ready(CompanionContent(manifest, files, manifest.changes(console)))
    } catch (e: IOException) {
        return CompanionReading.Damaged(e)
    } catch (e: JSONException) {
        return CompanionReading.Damaged(e)
    }
}

/** The description in a companion, without reading further than it, null when it cannot be read. Closes [input]. Blocking. */
fun readManifestIn(input: InputStream): CompanionManifest? {
    var manifest: ByteArray? = null
    try {
        input.use {
            readFiles(it, { manifest == null }) { name, bytes ->
                if (name == MANIFEST_FILE) {
                    manifest = bytes
                }
            }
        }
        return manifest?.let { CompanionManifest.of(jsonObjectOf(it.toString(Charsets.UTF_8))) }
    } catch (_: IOException) {
        return null
    } catch (_: JSONException) {
        return null
    }
}

/** Gives each file of the zip to [onFile] while [goesOn]. @throws IOException for a damaged zip or files over the limits */
private fun readFiles(
    input: InputStream,
    goesOn: () -> Boolean = { true },
    onFile: (String, ByteArray) -> Unit,
) {
    val zip = ZipInputStream(input)
    var total = 0L
    while (goesOn()) {
        val entry =
            try {
                zip.nextEntry
            } catch (e: IllegalArgumentException) {
                // What the zip reader throws for a name that is not text.
                throw IOException("a file has a damaged name", e)
            }
        if (entry == null) {
            return
        }
        val bytes = readLimited(zip)
        // The names count too: a zip can hold any number of empty files.
        total += entry.name.length + bytes.size
        if (total > MAX_TOTAL_BYTES) {
            throw IOException("the files are too big together")
        }
        if (!entry.isDirectory) {
            onFile(entry.name, bytes)
        }
    }
}

private fun readLimited(input: InputStream): ByteArray {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    while (true) {
        val count = input.read(buffer)
        if (count < 0) {
            return out.toByteArray()
        }
        out.write(buffer, 0, count)
        if (out.size() > MAX_FILE_BYTES) {
            throw IOException("a file is too big")
        }
    }
}
