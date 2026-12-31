package dev.neolao.omniretro

import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import dev.neolao.omniretro.folder.isFromProvider
import dev.neolao.omniretro.game.gameProcessRunning
import dev.neolao.omniretro.home.AddOnsLoad
import dev.neolao.omniretro.home.AddOnsNotice
import dev.neolao.omniretro.home.AddOnsProgress
import dev.neolao.omniretro.home.AddOnsSource
import dev.neolao.omniretro.home.AddOnsState
import dev.neolao.omniretro.home.noticeOf
import dev.neolao.omniretro.library.Game
import dev.neolao.omniretro.library.findGame
import dev.neolao.omniretro.library.key
import dev.neolao.omniretro.rom.CiaKind
import dev.neolao.omniretro.rom.UNKNOWN_SIZE
import dev.neolao.omniretro.rom.endTolerant
import dev.neolao.omniretro.rom.isZip
import dev.neolao.omniretro.rom.threeDsExecutableOf
import dev.neolao.omniretro.save.CiaInstall
import dev.neolao.omniretro.save.coreSavesDirectory
import dev.neolao.omniretro.save.installCia
import dev.neolao.omniretro.save.installedContentOf
import dev.neolao.omniretro.save.removeInstalledContent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.atomic.AtomicBoolean

private const val LOG_TAG = "OmniRetro"

/**
 * The updates and DLC added to 3DS games, and the one installation that can run: it lives in the application object, so that
 * a turn of the screen or leaving it does not stop it. No save lock is taken: the files written (`content` and the staging
 * folder) are read by no save code, and an installation can last longer than a save may wait. [install], [remove] and [cancel] are called
 * from the main thread.
 */
class LibraryAddOns(
    private val app: OmniRetroApplication,
) : AddOnsSource {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val current = MutableStateFlow(AddOnsState())
    private val cancelled = AtomicBoolean(false)

    override val state: StateFlow<AddOnsState> = current

    /** What is installed for [game], off the main thread. */
    override suspend fun load(game: Game): AddOnsLoad = withContext(Dispatchers.IO) { loadBlocking(game) }

    private fun loadBlocking(game: Game): AddOnsLoad {
        val tree = app.romFolder(game.folderId)?.tree
        try {
            val file = tree?.let { findGame(it, game.path) }
            if (tree == null || file == null) {
                return AddOnsLoad.Unreachable
            }
            val executable = threeDsExecutableOf(game.fileName, endTolerant { tree.open(file.id) })
            if (executable == null) {
                return AddOnsLoad.UnsupportedFile
            }
            return AddOnsLoad.Ready(
                executable.titleId,
                installedContentOf(coreSavesDirectory(app.filesDir), executable.titleId),
            )
        } catch (e: IOException) {
            Log.w(LOG_TAG, "Cannot read the updates and DLC of ${game.path}", e)
            return AddOnsLoad.Unreachable
        } catch (e: SecurityException) {
            Log.w(LOG_TAG, "Cannot read the updates and DLC of ${game.path}", e)
            return AddOnsLoad.Unreachable
        }
    }

    override fun install(
        game: Game,
        document: Uri,
    ) {
        if (current.value.busy) {
            return
        }
        val gameKey = game.key.text
        cancelled.set(false)
        current.value = AddOnsState(gameKey, AddOnsProgress("", 0, 0), null)
        scope.launch { current.value = AddOnsState(gameKey, null, installBlocking(game, document)) }
    }

    private fun installBlocking(
        game: Game,
        document: Uri,
    ): AddOnsNotice? {
        val picked = pickedFileOf(document)
        val showProgress = { done: Long, total: Long ->
            current.update { it.copy(progress = AddOnsProgress(picked.name, done, total)) }
        }
        showProgress(0, 0)
        if (isZip(picked.name)) {
            return AddOnsNotice.Zip
        }
        if (gameProcessRunning(app)) {
            return AddOnsNotice.GameOpen
        }
        val before = loadBlocking(game)
        if (before !is AddOnsLoad.Ready) {
            return AddOnsNotice.Failed
        }
        val result =
            installCia(
                coreSaves = coreSavesDirectory(app.filesDir),
                gameTitleId = before.titleId,
                open = { openInput(document) },
                fileSize = picked.size,
                onProgress = showProgress,
                isCancelled = cancelled::get,
            )
        if (result is CiaInstall.Failed) {
            Log.w(LOG_TAG, "Cannot add ${picked.name}", result.cause)
        }
        val replaced = result is CiaInstall.Installed && before.installed.any { it.kind == result.kind }
        return noticeOf(result, replaced)
    }

    private fun openInput(document: Uri): InputStream {
        if (!isFromProvider(document)) {
            throw IOException("Not the document of another app")
        }
        try {
            val input = app.contentResolver.openInputStream(document)
            if (input == null) {
                throw IOException("Cannot open the file")
            }
            return input
        } catch (e: SecurityException) {
            throw IOException("Cannot open the file", e)
        }
    }

    /** Stops the installation under way: nothing is changed. */
    override fun cancel() {
        cancelled.set(true)
    }

    override fun dismissNotice() {
        current.update { it.copy(notice = null) }
    }

    /** Removes the [kind] installed for [game]; its save and the `.cia` file stay. */
    override fun remove(
        game: Game,
        titleId: Long,
        kind: CiaKind,
    ) {
        if (current.value.busy) {
            return
        }
        val gameKey = game.key.text
        current.value = AddOnsState(gameKey, removing = true)
        scope.launch { current.value = AddOnsState(gameKey, notice = removeBlocking(titleId, kind)) }
    }

    private fun removeBlocking(
        titleId: Long,
        kind: CiaKind,
    ): AddOnsNotice {
        if (gameProcessRunning(app)) {
            return AddOnsNotice.GameOpen
        }
        try {
            removeInstalledContent(coreSavesDirectory(app.filesDir), titleId, kind)
            return AddOnsNotice.Removed(kind)
        } catch (e: IOException) {
            Log.w(LOG_TAG, "Cannot remove the $kind", e)
            return AddOnsNotice.RemoveFailed
        }
    }

    private class PickedFile(
        val name: String,
        val size: Long,
    )

    private fun pickedFileOf(document: Uri): PickedFile {
        var name = document.lastPathSegment.orEmpty()
        var size = UNKNOWN_SIZE
        try {
            app.contentResolver
                .query(
                    document,
                    arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                    null,
                    null,
                    null,
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        name = cursor.getString(0) ?: name
                        if (!cursor.isNull(1)) {
                            size = cursor.getLong(1)
                        }
                    }
                }
        } catch (e: SecurityException) {
            Log.w(LOG_TAG, "Cannot query $document", e)
        } catch (e: IllegalArgumentException) {
            Log.w(LOG_TAG, "Cannot query $document", e)
        }
        return PickedFile(name, size)
    }
}
