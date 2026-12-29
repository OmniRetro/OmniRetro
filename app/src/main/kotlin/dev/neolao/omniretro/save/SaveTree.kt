package dev.neolao.omniretro.save

import dev.neolao.omniretro.folder.CONFLICT_MARK
import dev.neolao.omniretro.folder.Folder
import java.io.IOException

/** A hidden file or folder, or a copy of a conflict, is part of no save. */
internal fun isVisible(name: String): Boolean = !name.startsWith('.') && !name.contains(CONFLICT_MARK)

internal fun descend(
    from: Folder,
    parts: List<String>,
    create: Boolean,
): Folder? {
    var folder = from
    for (part in parts) {
        val child = folder.subfolder(part, create)
        if (child == null) {
            return null
        }
        folder = child
    }
    return folder
}

/** Every visible file of [folder] and its visible sub-folders, the folders that hold nothing visible apart. */
internal fun storedTree(folder: Folder): StoredSave {
    val files = mutableListOf<StoredFile>()
    val emptyFolders = mutableListOf<String>()
    collect(folder, "", files, emptyFolders)
    return StoredSave(files, emptyFolders)
}

private fun collect(
    folder: Folder,
    prefix: String,
    files: MutableList<StoredFile>,
    emptyFolders: MutableList<String>,
) {
    val entries = folder.entries().filter { isVisible(it.name) }
    val children = folder.folders().filterKeys { isVisible(it) }
    entries.mapTo(files) { StoredFile(prefix + it.name, folder, it) }
    if (prefix.isNotEmpty() && entries.isEmpty() && children.isEmpty()) {
        emptyFolders.add(prefix.removeSuffix("/"))
    }
    for ((name, child) in children) {
        collect(child, "$prefix$name/", files, emptyFolders)
    }
}

/** The folders [paths] lie in, and the folders they name themselves (a trailing `/`). */
internal fun foldersOf(paths: Collection<String>): Set<String> {
    val folders = mutableSetOf<String>()
    for (path in paths) {
        val parts = path.removeSuffix("/").split('/')
        for (count in 1 until parts.size) {
            folders.add(parts.take(count).joinToString("/"))
        }
        if (path.endsWith('/')) {
            folders.add(path.removeSuffix("/"))
        }
    }
    return folders
}

/**
 * Makes [folder] hold exactly the tree [wanted] of the save [saveName]: a path ending in `/` is an empty folder. What is in
 * the way (a file where a folder is wanted, a folder where a file is) is removed if visible; a hidden file or a conflict copy
 * is never touched and fails the write. What a save does not have is deleted, hidden files and conflict copies left.
 */
internal fun writeTree(
    folder: Folder,
    saveName: String,
    wanted: SaveFiles,
) {
    val folders = foldersOf(wanted.keys)
    val resolved = mutableMapOf("" to folder)
    for (path in folders.sorted()) {
        val parent = resolved.getValue(path.substringBeforeLast('/', ""))
        resolved[path] = childFolder(parent, path.substringAfterLast('/'), saveName, path)
    }
    val files = wanted.keys.filter { !it.endsWith('/') }
    for (path in files.sorted()) {
        val parent = resolved.getValue(path.substringBeforeLast('/', ""))
        put(parent, path.substringAfterLast('/'), wanted.getValue(path), saveName, path)
    }
    prune(folder, "", files.toSet(), folders)
}

private fun childFolder(
    parent: Folder,
    name: String,
    saveName: String,
    path: String,
): Folder {
    val inTheWay = parent.entries().firstOrNull { it.name == name }
    if (inTheWay != null) {
        refuseUnlessVisible(name, saveName, path)
        parent.delete(inTheWay)
    }
    val child = parent.subfolder(name, create = true)
    if (child == null) {
        throw IOException("Cannot create the folder $path of the save $saveName")
    }
    return child
}

private fun put(
    folder: Folder,
    name: String,
    bytes: ByteArray,
    saveName: String,
    path: String,
) {
    removeFolderInTheWay(folder, name, saveName, path)
    val written = writeSave(folder, name, bytes)
    if (written is SaveWrite.Failed) {
        throw IOException("Cannot write $path of the save $saveName", written.cause)
    }
}

private fun removeFolderInTheWay(
    parent: Folder,
    name: String,
    saveName: String,
    path: String,
) {
    val inTheWay = parent.folders()[name]
    if (inTheWay == null) {
        return
    }
    refuseUnlessVisible(name, saveName, path)
    refuseHidden(inTheWay, saveName, path)
    removeFolder(parent, name)
}

private fun refuseUnlessVisible(
    name: String,
    saveName: String,
    path: String,
) {
    if (!isVisible(name)) {
        throw IOException("Cannot write $path of the save $saveName: a hidden file or a conflict copy is in the way")
    }
}

private fun refuseHidden(
    folder: Folder,
    saveName: String,
    path: String,
) {
    for (entry in folder.entries()) {
        refuseUnlessVisible(entry.name, saveName, path)
    }
    for ((name, child) in folder.folders()) {
        refuseUnlessVisible(name, saveName, path)
        refuseHidden(child, saveName, path)
    }
}

private fun removeFolder(
    parent: Folder,
    name: String,
) {
    val folder = parent.folders().getValue(name)
    for (entry in folder.entries()) {
        folder.delete(entry)
    }
    for (childName in folder.folders().keys) {
        removeFolder(folder, childName)
    }
    parent.deleteFolder(name)
}

/**
 * Deletes what [folder] holds that a save does not: the files and the folders not in [files] and [folders], which are paths
 * from the save's folder, [prefix] being the one of [folder]. What is not part of a save is left, so a folder that holds some
 * stays. Returns whether [folder] is empty now.
 */
private fun prune(
    folder: Folder,
    prefix: String,
    files: Set<String>,
    folders: Set<String>,
): Boolean {
    var left = 0
    for (entry in folder.entries()) {
        if (prefix + entry.name in files || !isVisible(entry.name)) {
            left++
        } else {
            folder.delete(entry)
        }
    }
    for ((name, child) in folder.folders()) {
        val path = prefix + name
        if (!isVisible(name)) {
            left++
            continue
        }
        val emptied = prune(child, "$path/", files, folders)
        if (path in folders || !emptied) {
            left++
        } else {
            folder.deleteFolder(name)
        }
    }
    return left == 0
}
