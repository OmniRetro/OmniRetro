package dev.neolao.omniretro.save

import dev.neolao.omniretro.folder.Folder
import java.io.IOException

/** What [syncSaveData] found: [save], the save of the game, and [setAsideSaves], the saves whose app version was set aside. */
class SaveDataSync(
    val save: SaveRead,
    val setAsideSaves: List<String>,
)

/**
 * Makes the saves of [app] and those of the save folder of [systemFolder] the same before [game] starts. The side that
 * changed since both had the same version gives its own; when both did, or when the app version comes from a game played
 * without saving, the one of the save folder is used and the one of the app is kept as one file in [setAside]. A save of the
 * folder is copied to [backups] before it is replaced. A save only one side has is copied to the other. Every save is looked
 * at, not only those of [game]: a game may read the saves of another one.
 * Blocking, under the save lock, while no game of this system runs. Throws [IOException] when a save cannot be read, kept or copied.
 */
fun syncSaveData(
    game: String,
    app: AppSaveData,
    systemFolder: Folder,
    setAside: Folder,
    backups: Folder,
    now: Long = System.currentTimeMillis(),
): SaveDataSync {
    val owner = app.layout.ownerOf(game)
    val folderSaves = app.layout.inSaveFolder(systemFolder)
    var record = app.readRecord()
    val inApp = app.readAll().whole.toMutableMap()
    val inFolder = app.layout.stored(folderSaves)
    val setAsideSaves = mutableListOf<String>()
    for (save in inApp.keys + inFolder.keys + record.agreed.keys) {
        val files = inApp[save]
        val stored = inFolder[save]
        var action = actionFor(save, digestOf(files), digestInFolder(stored, save, record), record)
        if (action == SyncAction.SetAsideThenToApp && files != null) {
            keepAside(setAside, app.layout.system, save, files, now)
            setAsideSaves.add(save)
            action = SyncAction.ToApp
        }
        when (action) {
            SyncAction.None -> record = record.withAgreed(save, digestOf(files)?.let { AgreedSave(it, stored?.stamp) })
            SyncAction.ToFolder -> {
                if (stored != null && record.copying[save] == null) {
                    backUp(
                        backups,
                        app.layout.system,
                        save,
                        stored.files,
                        record.gamesOf(save).ifEmpty { setOf(owner) },
                        now,
                    )
                }
                record = app.copyToFolder(record, save, files, folderSaves)
            }
            SyncAction.ToApp, SyncAction.SetAsideThenToApp -> {
                app.writeRecord(record.withCopying(save, CopyDirection.ToApp))
                app.layout.write(app.saves, save, stored?.files)
                record = record.withAgreed(save, digestOf(stored?.files)?.let { AgreedSave(it, stored?.stamp) })
                if (stored == null) {
                    inApp.remove(save)
                } else {
                    inApp[save] = stored.files
                }
            }
        }
    }
    app.writeRecord(record.copy(playedUnsaved = false))
    val own = inApp.filterKeys { it in record.savesOf(owner) + app.layout.ownSaves }
    if (own.isEmpty()) {
        return SaveDataSync(SaveRead.Missing, setAsideSaves)
    }
    return SaveDataSync(SaveRead.Loaded(packSaveData(own)), setAsideSaves)
}

private fun keepAside(
    setAside: Folder,
    system: String,
    save: String,
    files: SaveFiles,
    now: Long,
) {
    val written =
        writeSave(
            setAside,
            freeName(setAside, saveFileName(save, system), now),
            packSaveData(
                mapOf(
                    save to files,
                ),
            ),
        )
    if (written is SaveWrite.Failed) {
        throw written.cause
    }
}

/** Keeps [files], the version of [save] about to be replaced, among the previous saves of [games]. */
private fun backUp(
    backups: Folder,
    system: String,
    save: String,
    files: SaveFiles,
    games: Set<String>,
    now: Long,
) {
    for (game in games) {
        if (!keepPreviousSave(backups, saveFileName(game, system), packSaveData(mapOf(save to files)), now)) {
            throw IOException("Cannot back up the $system save $save of $game")
        }
    }
}

/** The digest of [stored], the version of [save] in the save folder: read only when its files changed since the last agreement. */
private fun digestInFolder(
    stored: StoredSave?,
    save: String,
    record: SaveDataRecord,
): String? {
    if (stored == null) {
        return null
    }
    val agreed = record.agreed[save]
    val unfinished = record.copying[save] == CopyDirection.ToFolder
    if (!unfinished && agreed?.stamp != null && stored.stamp == agreed.stamp) {
        return agreed.digest
    }
    return digestOf(stored.files)
}

private enum class SyncAction { None, ToFolder, ToApp, SetAsideThenToApp }

/** What to do with [save], from its digest [inApp] and [inFolder] (null: absent). */
private fun actionFor(
    save: String,
    inApp: String?,
    inFolder: String?,
    record: SaveDataRecord,
): SyncAction {
    val agreed = record.agreed[save]?.digest
    val copying = record.copying[save]
    if (inApp == inFolder) {
        return SyncAction.None
    }
    // An unfinished copy left its target half written: the other side is the whole one, even when it has no save.
    if (copying == CopyDirection.ToFolder) {
        return SyncAction.ToFolder
    }
    if (copying == CopyDirection.ToApp || inApp == null) {
        return SyncAction.ToApp
    }
    if (inFolder == null) {
        return SyncAction.ToFolder
    }
    if (inApp == agreed) {
        return SyncAction.ToApp
    }
    if (inFolder == agreed && !record.playedUnsaved) {
        return SyncAction.ToFolder
    }
    return SyncAction.SetAsideThenToApp
}
