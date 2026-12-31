package dev.neolao.omniretro.settings

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import dev.neolao.omniretro.folder.StoreReadTree
import dev.neolao.omniretro.folder.TreeFolder
import dev.neolao.omniretro.library.RomFolderSource
import dev.neolao.omniretro.library.addRomFolder
import dev.neolao.omniretro.library.replaceRomFolder
import java.io.IOException

private const val READ = Intent.FLAG_GRANT_READ_URI_PERMISSION
private const val READ_WRITE = READ or Intent.FLAG_GRANT_WRITE_URI_PERMISSION

/** Serializes the changes of the ROM folder list, a read then a write of the preferences. */
private val romFoldersLock = Any()

enum class RomFolderResult { Done, Overlaps, NoAccess }

/** The identity of the tree behind a ROM folder URI, the same whatever the URI looks like. */
fun romFolderId(uri: String): String {
    val tree = Uri.parse(uri)
    return "${tree.authority}|${DocumentsContract.getTreeDocumentId(tree)}"
}

/** The ROM folder as the library reads it, its name asked only when scanned; blocking, call off the main thread. */
fun romFolderSource(
    resolver: ContentResolver,
    uri: String,
): RomFolderSource =
    RomFolderSource(romFolderId(uri), StoreReadTree.root(resolver, Uri.parse(uri))) { romFolderName(resolver, uri) }

/** The name to show for a ROM folder; blocking, call off the main thread. */
fun romFolderName(
    resolver: ContentResolver,
    uri: String,
): String {
    try {
        return TreeFolder.root(resolver, Uri.parse(uri)).displayName()
    } catch (e: IOException) {
        return lastSegmentOf(DocumentsContract.getTreeDocumentId(Uri.parse(uri)))
    }
}

/**
 * Adds the picked [tree] to the ROM folders, or makes it replace the folder [replacing] in place.
 * Access is read-only here; [allowWritingIn] adds the right to write.
 */
fun chooseRomFolder(
    context: Context,
    tree: Uri,
    replacing: String?,
): RomFolderResult {
    synchronized(romFoldersLock) {
        val settings = Settings(context)
        val current = settings.romFolderUris
        val added = tree.toString()
        val updated =
            if (replacing == null) {
                addRomFolder(current, added, ::romFolderId)
            } else {
                replaceRomFolder(current, replacing, added, ::romFolderId)
            }
        if (updated == null) {
            return RomFolderResult.Overlaps
        }
        if (!keepAccess(context, tree, READ)) {
            return RomFolderResult.NoAccess
        }
        settings.romFolderUris = updated
        if (replacing != null) {
            releaseUnneededGrant(context, replacing, READ_WRITE)
        }
        return RomFolderResult.Done
    }
}

enum class WriteAccess { Granted, OtherFolder, Refused }

/** Keeps the right to write in the ROM folder [uri] from the [picked] tree, which must be the same folder. */
fun allowWritingIn(
    context: Context,
    uri: String,
    picked: Uri,
): WriteAccess {
    if (romFolderId(picked.toString()) != romFolderId(uri)) {
        return WriteAccess.OtherFolder
    }
    if (keepAccess(context, picked, READ_WRITE) && hasAccess(context, uri, write = true)) {
        return WriteAccess.Granted
    }
    return WriteAccess.Refused
}

/** Forgets a ROM folder; its files are not touched. */
fun removeRomFolder(
    context: Context,
    uri: String,
) {
    synchronized(romFoldersLock) {
        val settings = Settings(context)
        settings.romFolderUris = settings.romFolderUris - uri
        releaseUnneededGrant(context, uri, READ_WRITE)
    }
}
