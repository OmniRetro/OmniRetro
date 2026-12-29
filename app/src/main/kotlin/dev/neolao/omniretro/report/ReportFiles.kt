package dev.neolao.omniretro.report

import java.io.File
import java.io.IOException

private const val TEMPORARY_SUFFIX = ".tmp"

sealed interface ReportWrite {
    data object Written : ReportWrite

    data class Failed(
        val cause: IOException,
    ) : ReportWrite
}

/** A report file of the list: [date] is the date of the report, null for a file that is not a report of ours, listed by its name. */
data class ReportEntry(
    val name: String,
    val title: String,
    val date: String?,
    val kind: ReportKind,
)

/**
 * The report files of [dir]. A file is written aside and renamed over the old one, so a failure keeps it. A name
 * with a separator or `..` is refused: it could reach another folder.
 */
class ReportFiles(
    private val dir: File,
) {
    fun write(
        name: String,
        text: String,
    ): ReportWrite {
        if (!isPlainName(name)) {
            return ReportWrite.Failed(IOException("Not a file name: $name"))
        }
        val target = File(dir, name)
        val temporary = File(dir, name + TEMPORARY_SUFFIX)
        try {
            dir.mkdirs()
            temporary.writeText(text)
            if (!temporary.renameTo(target)) {
                throw IOException("Cannot replace $target")
            }
        } catch (failure: IOException) {
            temporary.delete()
            return ReportWrite.Failed(failure)
        }
        return ReportWrite.Written
    }

    /** The files, the most recently written first. */
    fun list(): List<ReportEntry> {
        val files = dir.listFiles().orEmpty().filter { it.isFile && !it.name.endsWith(TEMPORARY_SUFFIX) }
        return files
            .sortedWith(
                compareByDescending<File> {
                    it.lastModified()
                }.thenByDescending { it.name },
            ).map { entryOf(it) }
    }

    /** The text of [name]; null when it is gone or cannot be read. */
    fun read(name: String): String? {
        if (!isPlainName(name)) {
            return null
        }
        try {
            return File(dir, name).readText()
        } catch (_: IOException) {
            return null
        }
    }

    /** The file of [name], null when [name] is not a plain file name. */
    fun fileOf(name: String): File? {
        if (!isPlainName(name)) {
            return null
        }
        return File(dir, name)
    }

    /** Whether [name] is gone, right when it never existed. */
    fun delete(name: String): Boolean {
        if (!isPlainName(name)) {
            return false
        }
        val file = File(dir, name)
        return file.delete() || !file.exists()
    }

    /** Deletes the crash reports past the newest [KEPT_CRASH_REPORTS]; the number deleted. Performance reports stay. */
    fun deleteOldCrashReports(): Int {
        val names =
            dir
                .listFiles()
                .orEmpty()
                .filter { it.isFile }
                .map { it.name }
        return crashReportsToDelete(names).count { delete(it) }
    }

    private fun entryOf(file: File): ReportEntry {
        val lines =
            try {
                file.bufferedReader().useLines { it.take(3).toList() }
            } catch (_: IOException) {
                emptyList()
            }
        val header = reportHeader(lines)
        if (header == null) {
            return ReportEntry(file.name, file.name, null, ReportKind.OTHER)
        }
        return ReportEntry(file.name, header.game, header.date, header.kind)
    }

    private fun isPlainName(name: String): Boolean =
        name.isNotBlank() &&
            name != "." &&
            name != ".." &&
            !name.contains('/') &&
            !name.contains('\\') &&
            !name.contains('\u0000')
}

/** Where the reports are kept, under [filesDir]: the game and the settings screens are in two processes and share it. */
fun reportsDirOf(filesDir: File): File = File(filesDir, "reports")
