package dev.neolao.omniretro.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import dev.neolao.omniretro.bios.BiosEntry
import dev.neolao.omniretro.bios.BiosFolderOutcome
import dev.neolao.omniretro.bios.Ps2BiosFile
import dev.neolao.omniretro.bios.Ps2BiosScan
import dev.neolao.omniretro.bios.Ps2BiosScanner
import dev.neolao.omniretro.bios.readBiosFolderOutcome
import dev.neolao.omniretro.bios.scanBiosFolder
import dev.neolao.omniretro.folder.ReadTree
import dev.neolao.omniretro.folder.StoreReadTree
import java.io.IOException
import java.io.InputStream

private const val READ = Intent.FLAG_GRANT_READ_URI_PERMISSION

/** Serializes the changes of the BIOS folder, a read then a write of the settings. */
private val biosFolderLock = Any()

enum class BiosFolderResult { Done, NoAccess }

/** Adopts the picked [tree] as the BIOS folder, keeping a read grant on it; its files are only ever read. */
fun chooseBiosFolder(
    context: Context,
    tree: Uri,
): BiosFolderResult {
    synchronized(biosFolderLock) {
        if (!keepAccess(context, tree, READ)) {
            return BiosFolderResult.NoAccess
        }
        val settings = Settings(context)
        val previous = settings.biosFolderUri
        settings.biosFolderUri = tree.toString()
        if (previous != null) {
            releaseUnneededGrant(context, previous, READ)
        }
        return BiosFolderResult.Done
    }
}

/**
 * Forgets the BIOS folder and releases its grant; its files are not touched. The next refresh deletes its copies
 * from the system directory unless a ROM folder holds the BIOS.
 */
fun removeBiosFolder(context: Context) {
    synchronized(biosFolderLock) {
        val settings = Settings(context)
        val previous = settings.biosFolderUri
        settings.biosFolderUri = null
        if (previous != null) {
            releaseUnneededGrant(context, previous, READ)
        }
    }
}

/** The BIOS folder as read now: its [tree] (null when none is set or no grant is left) and the [outcome]. */
class BiosFolderRead(
    val tree: ReadTree?,
    val outcome: BiosFolderOutcome,
)

/** Reads the BIOS folder for the files that may be a BIOS of [catalog]. Blocking: call off the main thread. */
fun readBiosFolder(
    context: Context,
    catalog: List<BiosEntry>,
): BiosFolderRead {
    val uri = Settings(context).biosFolderUri
    val resolver = context.contentResolver
    val permitted = hasAccess(context, uri, write = false)
    var tree: ReadTree? = null
    if (uri != null && permitted) {
        tree = StoreReadTree.root(resolver, Uri.parse(uri))
    }
    val outcome =
        readBiosFolderOutcome(
            uri,
            permitted,
            { scanBiosFolder(requireNotNull(tree), catalog) },
            { romFolderName(resolver, uri.orEmpty()) },
        )
    return BiosFolderRead(tree, outcome)
}

/** What the BIOS folder holds for the PlayStation 2: [scan] is null when no folder is set; [open] reads a file of it. */
class Ps2BiosFolder(
    val scan: Ps2BiosScan?,
    private val tree: ReadTree?,
) {
    fun open(file: Ps2BiosFile): InputStream {
        if (tree == null) {
            throw IOException("The BIOS folder is gone")
        }
        return tree.open(file.id)
    }
}

/** Looks for the PlayStation 2 BIOS files in the BIOS folder, as [scanner] knows them. Blocking: call off the main thread. */
fun readPs2BiosFolder(
    context: Context,
    scanner: Ps2BiosScanner,
): Ps2BiosFolder {
    val uri = Settings(context).biosFolderUri
    if (uri == null) {
        return Ps2BiosFolder(null, null)
    }
    if (!hasAccess(context, uri, write = false)) {
        return Ps2BiosFolder(Ps2BiosScan.Unreachable, null)
    }
    val tree = StoreReadTree.root(context.contentResolver, Uri.parse(uri))
    return Ps2BiosFolder(scanner.scan(tree), tree)
}
