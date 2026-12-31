package dev.neolao.omniretro.save

import dev.neolao.omniretro.rom.Cia
import dev.neolao.omniretro.rom.CiaKind
import dev.neolao.omniretro.rom.OpenFile
import dev.neolao.omniretro.rom.ciaOf
import dev.neolao.omniretro.rom.endTolerant
import dev.neolao.omniretro.rom.isEncryptedCia
import dev.neolao.omniretro.rom.skipTo
import java.io.EOFException
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

private const val LOW_WORD = 0xFFFFFFFFL
private const val STAGING_FOLDER = "installing"
private const val CONTENT_FOLDER = "content"
private const val APP_FOLDER = "00000000"
private const val TMD_FILE = "00000000.tmd"
private const val BUFFER_SIZE = 64 * 1024
private val STAGING_NAME = Regex("([0-9a-f]{8})-([0-9a-f]{8})")
private val ADD_ONS = listOf(CiaKind.UPDATE, CiaKind.DLC)

// Held by every change of what is installed and by the clean-up of its leftovers: one runs at a time.
private val installLock = ReentrantLock()

/** How the installation of a `.cia` ended. */
sealed interface CiaInstall {
    data class Installed(
        val kind: CiaKind,
    ) : CiaInstall

    data object Encrypted : CiaInstall

    data object AnotherGame : CiaInstall

    /** The `.cia` is a game, not an update or a DLC. */
    data object IsGame : CiaInstall

    data object OtherKind : CiaInstall

    data object Damaged : CiaInstall

    /** The files need [needed] bytes and the device has [free]. */
    data class NotEnoughRoom(
        val needed: Long,
        val free: Long,
    ) : CiaInstall

    data object Cancelled : CiaInstall

    data class Failed(
        val cause: IOException,
    ) : CiaInstall
}

/** The update or DLC [kind] installed for a game, [size] bytes of files. */
class InstalledContent(
    val kind: CiaKind,
    val size: Long,
)

/**
 * Installs the update or DLC `.cia` that [open] opens ([fileSize] bytes) for the game [gameTitleId], where the core reads it: the TMD
 * as `00000000.tmd` and each content the file holds as `<content id>.app` (in `00000000/` when the second content of the TMD is optional)
 * under `title/<high>/<low>/content` of [coreSaves]. What was installed for that title is replaced; its save (`data`) is never touched.
 * The files are first written in a folder beside the save tree, then put in place by renames, so an interruption leaves the old
 * content or the new one; the leftovers of an interrupted installation are removed, or the old content put back, by the next call
 * of this file. [onProgress] gets the bytes copied of the total; [isCancelled] is asked before each block.
 */
fun installCia(
    coreSaves: File,
    gameTitleId: Long,
    open: OpenFile,
    fileSize: Long,
    onProgress: (done: Long, total: Long) -> Unit,
    isCancelled: () -> Boolean,
): CiaInstall {
    installLock.withLock {
        try {
            return install(coreSaves, gameTitleId, open, fileSize, onProgress, isCancelled)
        } catch (e: IOException) {
            return CiaInstall.Failed(e)
        }
    }
}

@Throws(IOException::class)
private fun install(
    coreSaves: File,
    gameTitleId: Long,
    open: OpenFile,
    fileSize: Long,
    onProgress: (Long, Long) -> Unit,
    isCancelled: () -> Boolean,
): CiaInstall {
    val reader = endTolerant(open)
    val cia = ciaOf(fileSize, reader)
    if (cia == null) {
        return CiaInstall.Damaged
    }
    if (cia.kind == CiaKind.OTHER) {
        return CiaInstall.OtherKind
    }
    if (cia.kind == CiaKind.GAME) {
        return CiaInstall.IsGame
    }
    if (cia.contents.isEmpty() || cia.contents.any { it.size == 0L }) {
        return CiaInstall.Damaged
    }
    if (cia.titleId and LOW_WORD != gameTitleId and LOW_WORD) {
        return CiaInstall.AnotherGame
    }
    if (isEncryptedCia(cia, reader)) {
        return CiaInstall.Encrypted
    }
    removeLeftovers(coreSaves)
    val staging = stagingOf(coreSaves, cia.kind, gameTitleId)
    val fresh = File(staging, "new")
    makeFolder(fresh)
    val needed = cia.contents.sumOf { it.size } + cia.tmdSize
    val free = staging.usableSpace
    if (free < needed) {
        staging.deleteRecursively()
        return CiaInstall.NotEnoughRoom(needed, free)
    }
    try {
        val written = writeNew(cia, fresh, open, reader(cia.tmdOffset, cia.tmdSize), onProgress, isCancelled)
        if (!written) {
            staging.deleteRecursively()
            return CiaInstall.Cancelled
        }
        putInPlace(fresh, contentFolderOf(coreSaves, cia.kind, gameTitleId), File(staging, "old"))
    } catch (e: IOException) {
        removeLeftovers(coreSaves)
        throw e
    }
    staging.deleteRecursively()
    return CiaInstall.Installed(cia.kind)
}

/** Writes the TMD and the contents of [cia] in [folder]; false when [isCancelled] said to stop. */
@Throws(IOException::class)
private fun writeNew(
    cia: Cia,
    folder: File,
    open: OpenFile,
    tmd: ByteArray,
    onProgress: (Long, Long) -> Unit,
    isCancelled: () -> Boolean,
): Boolean {
    writeSynced(File(folder, TMD_FILE), tmd)
    var appParent = folder
    if (cia.secondContentIsOptional) {
        appParent = File(folder, APP_FOLDER)
        makeFolder(appParent)
    }
    val total = cia.contents.sumOf { it.size }
    var done = 0L
    open().use { input ->
        val first = cia.contents.firstOrNull()
        if (first != null && !skipTo(input, first.offset)) {
            throw IOException("Cannot reach the contents of the file")
        }
        for (content in cia.contents) {
            val file = File(appParent, "%08x.app".format(content.id))
            val copied =
                copyContent(input, content.size, file, isCancelled) { count ->
                    done += count
                    onProgress(done, total)
                }
            if (!copied) {
                return false
            }
        }
    }
    return true
}

/** Copies [size] bytes of [input] to [file], telling [onCopied] each count; false when [isCancelled] said to stop. */
@Throws(IOException::class)
private fun copyContent(
    input: InputStream,
    size: Long,
    file: File,
    isCancelled: () -> Boolean,
    onCopied: (Int) -> Unit,
): Boolean {
    val buffer = ByteArray(BUFFER_SIZE)
    FileOutputStream(file).use { output ->
        var left = size
        while (left > 0) {
            if (isCancelled()) {
                return false
            }
            val count = input.read(buffer, 0, minOf(left, buffer.size.toLong()).toInt())
            if (count < 0) {
                throw EOFException("The file ends inside a content")
            }
            output.write(buffer, 0, count)
            left -= count
            onCopied(count)
        }
        output.fd.sync()
    }
    return true
}

private fun writeSynced(
    file: File,
    bytes: ByteArray,
) {
    FileOutputStream(file).use {
        it.write(bytes)
        it.fd.sync()
    }
}

/**
 * Puts [fresh] where [content] is, the previous one waiting in [old] meanwhile: either of them is whole at any moment. When the second
 * rename fails, [removeLeftovers] puts the previous one back: it is never deleted while [content] is missing.
 */
@Throws(IOException::class)
private fun putInPlace(
    fresh: File,
    content: File,
    old: File,
) {
    makeFolder(content.parentFile!!)
    if (content.exists()) {
        rename(content, old)
    }
    rename(fresh, content)
    old.deleteRecursively()
}

/** Cleans what an interrupted installation or removal left, unless one is running now. */
@Throws(IOException::class)
fun repairInstallation(coreSaves: File) {
    if (installLock.tryLock()) {
        try {
            removeLeftovers(coreSaves)
        } finally {
            installLock.unlock()
        }
    }
}

/** The update and the DLC installed for the game [gameTitleId] under [coreSaves], with the size of their files. */
@Throws(IOException::class)
fun installedContentOf(
    coreSaves: File,
    gameTitleId: Long,
): List<InstalledContent> {
    repairInstallation(coreSaves)
    val installed = ArrayList<InstalledContent>()
    for (kind in ADD_ONS) {
        val content = contentFolderOf(coreSaves, kind, gameTitleId)
        if (content.isDirectory) {
            installed += InstalledContent(kind, content.walkTopDown().filter { it.isFile }.sumOf { it.length() })
        }
    }
    return installed
}

/** Removes the update or DLC [kind] installed for the game [gameTitleId]; its save stays. Nothing happens for another kind or when none is installed. */
@Throws(IOException::class)
fun removeInstalledContent(
    coreSaves: File,
    gameTitleId: Long,
    kind: CiaKind,
) {
    if (kind !in ADD_ONS) {
        return
    }
    installLock.withLock {
        removeLeftovers(coreSaves)
        val content = contentFolderOf(coreSaves, kind, gameTitleId)
        if (!content.exists()) {
            return
        }
        val staging = stagingOf(coreSaves, kind, gameTitleId)
        makeFolder(staging)
        rename(content, File(staging, "trash"))
        staging.deleteRecursively()
    }
}

private fun stagingRoot(coreSaves: File) = File(File(coreSaves, SDMC_PATH.first()), STAGING_FOLDER)

private fun stagingOf(
    coreSaves: File,
    kind: CiaKind,
    gameTitleId: Long,
) = File(stagingRoot(coreSaves), "%08x-%08x".format(kind.titleHigh, gameTitleId and LOW_WORD))

private fun contentFolderOf(
    coreSaves: File,
    kind: CiaKind,
    gameTitleId: Long,
) = contentFolderOf(coreSaves, kind.titleHigh, gameTitleId and LOW_WORD)

private fun contentFolderOf(
    coreSaves: File,
    high: Long,
    low: Long,
): File {
    val sdmc = SDMC_PATH.fold(coreSaves) { folder, name -> File(folder, name) }
    return File(sdmc, "title/%08x/%08x/$CONTENT_FOLDER".format(high, low))
}

/**
 * Cleans what an interrupted installation or removal left: the previous content is put back when the swap stopped between its two
 * renames, and everything else in the staging folder is deleted. The caller holds [installLock].
 */
@Throws(IOException::class)
private fun removeLeftovers(coreSaves: File) {
    for (staging in stagingRoot(coreSaves).listFiles().orEmpty()) {
        val ids = STAGING_NAME.matchEntire(staging.name)
        if (ids != null) {
            val (high, low) = ids.destructured
            putOldBack(File(staging, "old"), contentFolderOf(coreSaves, high.toLong(16), low.toLong(16)))
        }
        staging.deleteRecursively()
    }
}

@Throws(IOException::class)
private fun putOldBack(
    old: File,
    content: File,
) {
    if (old.exists() && !content.exists()) {
        makeFolder(content.parentFile!!)
        rename(old, content)
    }
}

@Throws(IOException::class)
private fun makeFolder(folder: File) {
    if (!folder.isDirectory && !folder.mkdirs()) {
        throw IOException("Cannot create ${folder.name}")
    }
}

@Throws(IOException::class)
private fun rename(
    from: File,
    to: File,
) {
    if (!from.renameTo(to)) {
        throw IOException("Cannot move ${from.name} to ${to.name}")
    }
}
