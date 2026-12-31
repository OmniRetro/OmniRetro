package dev.neolao.omniretro.folder

import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/**
 * A file of a [Folder]; [id] is opaque to callers (a path, or a document id). [modified] (epoch
 * milliseconds) is null when unknown, and only meant for display.
 */
class Entry(
    val name: String,
    val id: String,
    val modified: Long? = null,
)

/**
 * A flat list of files with child folders, free of Android types so the save protocol
 * can be tested on the JVM. Every failure, whatever the provider, surfaces as an [IOException].
 */
interface Folder {
    /** The file named exactly [name], or null; throws when the folder cannot be listed. */
    fun find(name: String): Entry?

    fun names(): List<String>

    /** Every file, in one listing: cheaper than [find] for each of [names] when each listing is a slow query. */
    fun entries(): List<Entry>

    /** Every child folder by name, in one listing. */
    fun folders(): Map<String, Folder>

    /** The child folder [name]; null when absent and not [create]. */
    fun subfolder(
        name: String,
        create: Boolean,
    ): Folder?

    fun create(name: String): Entry

    /** Never overwrites. Returns the name actually given: a provider may pick another one. */
    fun rename(
        entry: Entry,
        name: String,
    ): String

    fun delete(entry: Entry)

    /** Deletes the child folder [name]; throws when it is absent or holds anything. */
    fun deleteFolder(name: String)

    fun read(entry: Entry): ByteArray

    /** Replaces the content, flushed to storage before returning. */
    fun writeSynced(
        entry: Entry,
        bytes: ByteArray,
    )
}

/** A [Folder] over a `java.io` directory. A name that would leave it is refused. */
class FileFolder(
    private val dir: File,
) : Folder {
    override fun find(name: String): Entry? {
        if (name !in listing()) {
            return null
        }
        return entryOf(name)
    }

    private fun entryOf(name: String): Entry {
        val file = File(dir, name)
        val modified = file.lastModified()
        if (modified == 0L) {
            return Entry(name, file.path)
        }
        return Entry(name, file.path, modified)
    }

    override fun names(): List<String> = listing().filter { File(dir, it).isFile }

    override fun entries(): List<Entry> = names().map { entryOf(it) }

    override fun folders(): Map<String, Folder> =
        listing().map { File(dir, it) }.filter { it.isDirectory }.associate { it.name to FileFolder(it) }

    private fun listing(): List<String> {
        val children = dir.list()
        if (children == null) {
            throw IOException("Cannot list $dir")
        }
        return children.toList()
    }

    private fun childOf(name: String): File {
        if (!isSafeName(name)) {
            throw IOException("Not the name of a file: $name")
        }
        return File(dir, name)
    }

    override fun subfolder(
        name: String,
        create: Boolean,
    ): Folder? {
        val child = childOf(name)
        if (child.isDirectory) {
            return FileFolder(child)
        }
        if (child.exists()) {
            throw IOException("$child is not a folder")
        }
        if (!create) {
            return null
        }
        if (!child.mkdirs()) {
            throw IOException("Cannot create $child")
        }
        return FileFolder(child)
    }

    override fun create(name: String): Entry {
        val file = childOf(name)
        if (!file.createNewFile()) {
            throw IOException("$file already exists")
        }
        return Entry(name, file.path)
    }

    override fun rename(
        entry: Entry,
        name: String,
    ): String {
        val target = childOf(name)
        if (target.exists()) {
            throw IOException("$target already exists")
        }
        if (!File(entry.id).renameTo(target)) {
            throw IOException("Cannot rename ${entry.id} to $target")
        }
        return name
    }

    override fun delete(entry: Entry) {
        if (!File(entry.id).delete()) {
            throw IOException("Cannot delete ${entry.id}")
        }
    }

    override fun deleteFolder(name: String) {
        val child = childOf(name)
        if (!child.isDirectory || !child.delete()) {
            throw IOException("Cannot delete the empty folder $child")
        }
    }

    override fun read(entry: Entry): ByteArray = withinMemory(entry.name) { File(entry.id).readBytes() }

    override fun writeSynced(
        entry: Entry,
        bytes: ByteArray,
    ) {
        FileOutputStream(entry.id).use {
            it.write(bytes)
            it.flush()
            it.fd.sync()
        }
    }
}
