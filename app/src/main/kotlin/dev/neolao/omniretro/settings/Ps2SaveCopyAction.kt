package dev.neolao.omniretro.settings

import android.content.Context
import android.util.Log
import dev.neolao.omniretro.OmniRetroApplication
import dev.neolao.omniretro.folder.FileFolder
import dev.neolao.omniretro.game.gameProcessRunning
import dev.neolao.omniretro.rom.PS2_SYSTEM
import dev.neolao.omniretro.save.MemoryCardChoice
import dev.neolao.omniretro.save.Ps2AppCards
import dev.neolao.omniretro.save.Ps2CardGame
import dev.neolao.omniretro.save.Ps2CopyResult
import dev.neolao.omniretro.save.Ps2SaveConflict
import dev.neolao.omniretro.save.Ps2SaveCopy
import dev.neolao.omniretro.save.backupsFolder
import dev.neolao.omniretro.save.coreSavesDirectory
import dev.neolao.omniretro.save.folderOf
import dev.neolao.omniretro.save.saveLock
import dev.neolao.omniretro.save.setAsideFolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException

private const val LOG_TAG = "OmniRetro"

sealed interface Ps2CopyOutcome {
    data class Ran(
        val result: Ps2CopyResult,
    ) : Ps2CopyOutcome

    data object GameOpen : Ps2CopyOutcome

    data object FolderUnreachable : Ps2CopyOutcome

    data object Failed : Ps2CopyOutcome
}

/** Runs [Ps2SaveCopy] on the save folder and the library, on the IO dispatcher under the save lock, unless a game is open. */
class Ps2SaveCopyAction(
    private val context: Context,
) {
    private val filesDir = context.filesDir
    private val library = (context.applicationContext as OmniRetroApplication).library

    /** [answers] as [Ps2SaveCopy.copy] takes them, empty the first time. */
    suspend fun copy(
        to: MemoryCardChoice,
        answers: Map<Ps2SaveConflict, Boolean>,
    ): Ps2CopyOutcome {
        val listed = library.state.first { it.loaded }.games
        val games =
            listed.filter { it.system == PS2_SYSTEM }.map {
                Ps2CardGame(
                    it.saveBaseName(),
                    it.title,
                    it.serial,
                )
            }
        return withContext(Dispatchers.IO) {
            saveLock.withLock {
                try {
                    copyBlocking(to, answers, games)
                } catch (e: IOException) {
                    Log.w(LOG_TAG, "Cannot copy the PlayStation 2 saves", e)
                    Ps2CopyOutcome.Failed
                }
            }
        }
    }

    private fun copyBlocking(
        to: MemoryCardChoice,
        answers: Map<Ps2SaveConflict, Boolean>,
        games: List<Ps2CardGame>,
    ): Ps2CopyOutcome {
        // The app copy of a card belongs to the game that plays with it.
        if (gameProcessRunning(context)) {
            return Ps2CopyOutcome.GameOpen
        }
        val systemFolder = folderOf(saveRoot(context))?.subfolder(PS2_SYSTEM, create = true)
        if (systemFolder == null) {
            return Ps2CopyOutcome.FolderUnreachable
        }
        val setAside = setAsideFolder(filesDir, PS2_SYSTEM)
        val backups = backupsFolder(filesDir, PS2_SYSTEM, create = true)
        if (setAside == null || backups == null) {
            return Ps2CopyOutcome.Failed
        }
        val appCards =
            Ps2AppCards(FileFolder(coreSavesDirectory(filesDir)), setAside) {
                Settings(context).saveFolderUri.orEmpty()
            }
        val result = Ps2SaveCopy(systemFolder, appCards, backups, games).copy(to, answers)
        if (result is Ps2CopyResult.Done) {
            for (card in result.report.unusableCards) {
                Log.w(LOG_TAG, "Memory card ${card.name} left as it is: ${card.reason}")
            }
        }
        return Ps2CopyOutcome.Ran(result)
    }
}
