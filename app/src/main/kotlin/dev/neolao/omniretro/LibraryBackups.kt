package dev.neolao.omniretro

import android.content.Context
import android.util.Log
import dev.neolao.omniretro.home.BackupRow
import dev.neolao.omniretro.home.BackupsLoad
import dev.neolao.omniretro.home.GameBackupsSource
import dev.neolao.omniretro.home.RestoreOutcome
import dev.neolao.omniretro.library.Game
import dev.neolao.omniretro.save.SaveDataLayout
import dev.neolao.omniretro.save.SaveOpening
import dev.neolao.omniretro.save.SaveRestore
import dev.neolao.omniretro.save.SharedMemoryCard
import dev.neolao.omniretro.save.backupsFolder
import dev.neolao.omniretro.save.listBackups
import dev.neolao.omniretro.save.openSaveFolder
import dev.neolao.omniretro.save.restoreSave
import dev.neolao.omniretro.save.restoreSaveData
import dev.neolao.omniretro.save.saveDataLayoutOf
import dev.neolao.omniretro.save.saveFileName
import dev.neolao.omniretro.save.saveLock
import dev.neolao.omniretro.settings.Settings
import dev.neolao.omniretro.settings.saveRoot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException

private const val LOG_TAG = "OmniRetro"

/** Lists and restores a game's save backups (app-private `backups/<system>`), on the IO dispatcher under the save lock. */
class LibraryBackups(
    private val context: Context,
) : GameBackupsSource {
    override suspend fun load(game: Game): BackupsLoad =
        withContext(Dispatchers.IO) {
            saveLock.withLock {
                try {
                    val layout = layoutOf(game)
                    val isSharedCard = layout is SharedMemoryCard
                    val folder = backupsFolder(context.filesDir, game.system, create = false)
                    if (folder == null) {
                        BackupsLoad.Rows(emptyList(), isSharedCard)
                    } else {
                        val listed = listBackups(folder, saveFileName(ownerOf(game, layout), game.system))
                        val rows = listed.map { BackupRow(it.name, formatTakenAt(it.takenAt), it.size) }
                        BackupsLoad.Rows(rows, isSharedCard)
                    }
                } catch (e: IOException) {
                    BackupsLoad.Unreachable
                }
            }
        }

    private fun layoutOf(game: Game): SaveDataLayout? =
        saveDataLayoutOf(game.system, game.saveBaseName(), Settings(context).memoryCardChoice(game.system))

    /** The name the backups of [game] are made under, its saves being laid out as [layout]. */
    private fun ownerOf(
        game: Game,
        layout: SaveDataLayout?,
    ): String {
        val name = game.saveBaseName()
        if (layout == null) {
            return name
        }
        return layout.ownerOf(name)
    }

    override suspend fun restore(
        game: Game,
        backupName: String,
    ): RestoreOutcome =
        withContext(Dispatchers.IO) {
            saveLock.withLock { restoreBlocking(game, backupName) }
        }

    private fun restoreBlocking(
        game: Game,
        backupName: String,
    ): RestoreOutcome {
        val layout = layoutOf(game)
        val saveName = saveFileName(ownerOf(game, layout), game.system)
        val opening = openSaveFolder(saveRoot(context), game.system, saveName)
        if (opening !is SaveOpening.Ready) {
            return RestoreOutcome.Unreachable
        }
        try {
            val backups = backupsFolder(context.filesDir, game.system, create = false)
            if (backups == null) {
                return RestoreOutcome.Failed
            }
            val result =
                if (layout != null) {
                    restoreSaveData(opening.saves, backups, saveName, backupName, layout)
                } else {
                    restoreSave(opening.saves, backups, saveName, backupName)
                }
            if (result is SaveRestore.Failed) {
                Log.w(LOG_TAG, "Cannot restore $backupName", result.cause)
                return RestoreOutcome.Failed
            }
            return RestoreOutcome.Restored
        } catch (e: IOException) {
            Log.w(LOG_TAG, "Cannot restore $backupName", e)
            return RestoreOutcome.Failed
        }
    }
}
