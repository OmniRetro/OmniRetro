package dev.neolao.omniretro.companion

import dev.neolao.omniretro.folder.Folder
import dev.neolao.omniretro.save.SaveRead
import dev.neolao.omniretro.save.SaveWrite
import dev.neolao.omniretro.save.readSave
import dev.neolao.omniretro.save.writeSave
import java.io.IOException

/**
 * Puts [bytes] in the place of the companion [fileName], with the steps of a save. [note] keeps the name while the replacement runs, null
 * once it is settled: a name still there later means it was cut, and [settleReplacement] ends it.
 */
@Throws(IOException::class)
fun replaceCompanion(
    folder: Folder,
    fileName: String,
    bytes: ByteArray,
    note: (String?) -> Unit,
) {
    note(fileName)
    val written = writeSave(folder, fileName, bytes)
    if (written is SaveWrite.Failed) {
        settleReplacement(folder, fileName, note)
        throw IOException("Cannot write $fileName", written.cause)
    }
    note(null)
}

/** Ends a replacement that failed or was cut: the file is the old one or the new one, never missing. */
@Throws(IOException::class)
fun settleReplacement(
    folder: Folder,
    fileName: String,
    note: (String?) -> Unit,
) {
    val read = readSave(folder, fileName)
    if (read is SaveRead.Unreadable) {
        throw IOException("Cannot settle $fileName", read.cause)
    }
    note(null)
}
