package dev.neolao.omniretro.settings

import android.content.Context
import android.util.Log
import dev.neolao.omniretro.OmniRetroApplication
import dev.neolao.omniretro.folder.FileFolder
import dev.neolao.omniretro.game.gameProcessRunning
import dev.neolao.omniretro.save.AppMemoryCards
import dev.neolao.omniretro.save.ListedSave
import dev.neolao.omniretro.save.MemoryCardChoice
import dev.neolao.omniretro.save.MemoryCardConflict
import dev.neolao.omniretro.save.MemoryCardCopy
import dev.neolao.omniretro.save.MemoryCardCopyResult
import dev.neolao.omniretro.save.MemoryCardGame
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

sealed interface MemoryCardCopyOutcome {
    /** [games]: those of the console, which the player gives a save to. */
    data class Ran(
        val result: MemoryCardCopyResult,
        val games: List<MemoryCardGame>,
    ) : MemoryCardCopyOutcome

    data object GameOpen : MemoryCardCopyOutcome

    data object FolderUnreachable : MemoryCardCopyOutcome

    data object Failed : MemoryCardCopyOutcome
}

/** Runs one [MemoryCardCopy] of [system], its questions included, on the save folder and the library, on the IO dispatcher under the save lock, unless a game is open. */
class MemoryCardCopyAction(
    private val context: Context,
    private val system: String,
) {
    private val filesDir = context.filesDir
    private val library = (context.applicationContext as OmniRetroApplication).library
    private var appCards: AppMemoryCards? = null

    /** [answers] and [owners] as [MemoryCardCopy.copy] takes them, empty the first time. */
    suspend fun copy(
        to: MemoryCardChoice,
        answers: Map<MemoryCardConflict, Boolean>,
        owners: Map<ListedSave, String?>,
    ): MemoryCardCopyOutcome {
        val listed = library.state.first { it.loaded }.games
        val games =
            listed.filter { it.system == system }.map {
                MemoryCardGame(
                    it.saveBaseName(),
                    it.title,
                    it.serial,
                )
            }
        return withContext(Dispatchers.IO) {
            saveLock.withLock {
                try {
                    copyBlocking(to, answers, owners, games)
                } catch (e: IOException) {
                    Log.w(LOG_TAG, "Cannot copy the saves of the memory cards of $system", e)
                    MemoryCardCopyOutcome.Failed
                }
            }
        }
    }

    private fun copyBlocking(
        to: MemoryCardChoice,
        answers: Map<MemoryCardConflict, Boolean>,
        owners: Map<ListedSave, String?>,
        games: List<MemoryCardGame>,
    ): MemoryCardCopyOutcome {
        // The app copy of a card belongs to the game that plays with it.
        if (gameProcessRunning(context)) {
            return MemoryCardCopyOutcome.GameOpen
        }
        val systemFolder = folderOf(saveRoot(context))?.subfolder(system, create = true)
        if (systemFolder == null) {
            return MemoryCardCopyOutcome.FolderUnreachable
        }
        val cards = appCards ?: openAppCards()
        val backups = backupsFolder(filesDir, system, create = true)
        if (cards == null || backups == null) {
            return MemoryCardCopyOutcome.Failed
        }
        appCards = cards
        val result = MemoryCardCopy(system, systemFolder, cards, backups, games).copy(to, answers, owners)
        if (result is MemoryCardCopyResult.Done) {
            for (card in result.report.unusableCards) {
                Log.w(LOG_TAG, "Memory card ${card.name} left as it is: ${card.reason}")
            }
        }
        return MemoryCardCopyOutcome.Ran(result, games)
    }

    private fun openAppCards(): AppMemoryCards? {
        val setAside = setAsideFolder(filesDir, system)
        if (setAside == null) {
            return null
        }
        return AppMemoryCards(FileFolder(coreSavesDirectory(filesDir)), setAside) {
            Settings(context).saveFolderUri.orEmpty()
        }
    }
}
