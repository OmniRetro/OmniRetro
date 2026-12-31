package dev.neolao.omniretro

import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import dev.neolao.omniretro.companion.COMPANION_CONSOLES
import dev.neolao.omniretro.companion.CompanionAnswer
import dev.neolao.omniretro.companion.CompanionManifest
import dev.neolao.omniretro.companion.CompanionRelease
import dev.neolao.omniretro.companion.CompanionSearch
import dev.neolao.omniretro.companion.DownloadVerdict
import dev.neolao.omniretro.companion.FollowedCompanion
import dev.neolao.omniretro.companion.fetchCompanionRelease
import dev.neolao.omniretro.companion.findCompanionFile
import dev.neolao.omniretro.companion.followedCompanionOf
import dev.neolao.omniretro.companion.readManifestIn
import dev.neolao.omniretro.companion.replaceCompanion
import dev.neolao.omniretro.companion.settleReplacement
import dev.neolao.omniretro.companion.verdictOn
import dev.neolao.omniretro.folder.Folder
import dev.neolao.omniretro.folder.ReadTree
import dev.neolao.omniretro.folder.TreeFolder
import dev.neolao.omniretro.folder.TreeNode
import dev.neolao.omniretro.home.CompanionCard
import dev.neolao.omniretro.home.CompanionFailure
import dev.neolao.omniretro.home.CompanionInstall
import dev.neolao.omniretro.home.CompanionsSource
import dev.neolao.omniretro.library.Game
import dev.neolao.omniretro.library.key
import dev.neolao.omniretro.library.siblingsOf
import dev.neolao.omniretro.settings.Settings
import dev.neolao.omniretro.settings.WriteAccess
import dev.neolao.omniretro.settings.allowWritingIn
import dev.neolao.omniretro.settings.hasAccess
import dev.neolao.omniretro.update.Version
import dev.neolao.omniretro.update.download
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.IOException

private const val LOG_TAG = "OmniRetro"
private const val MAX_COMPANION_TEXT = 100

/** For a whole companion: its limits are small, and the player waits. */
private const val DOWNLOAD_TIMEOUT_MS = 60_000L

/** The search of newer companions, the same in the library and in the running game. */
fun companionSearchFor(settings: Settings): CompanionSearch =
    CompanionSearch(
        settings,
        isAutomatic = { settings.checkForUpdates },
        fetch = ::fetchCompanionRelease,
        now = System::currentTimeMillis,
    )

private class FoundCompanion(
    val romFolderUri: String,
    val tree: ReadTree,
    val file: TreeNode,
)

/**
 * The companions beside the games of the library, and the installation of a newer one: it lives in the application object, so that a turn of
 * the screen or the folder picker does not stop it. [startInstall], [folderPicked] and [dismissInstall] are called from the main thread.
 */
class LibraryCompanions(
    private val app: OmniRetroApplication,
) : CompanionsSource {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val current = MutableStateFlow<CompanionInstall?>(null)

    /** The game whose ROM folder the player is asked for. */
    @Volatile
    private var askedGame: Game? = null

    @Volatile
    private var isReplacing = false
    private val settings get() = Settings(app)
    private val search = companionSearchFor(settings)

    override val install: StateFlow<CompanionInstall?> = current

    /** The document of the companion of [game], null without one. Blocking. */
    fun documentUriOf(game: Game): String? {
        val found = find(game)
        if (found == null) {
            return null
        }
        return DocumentsContract.buildDocumentUriUsingTree(Uri.parse(found.romFolderUri), found.file.id).toString()
    }

    override suspend fun cardOf(game: Game): CompanionCard? =
        withContext(Dispatchers.IO) {
            val found = find(game)
            if (found == null) {
                return@withContext null
            }
            val manifest = manifestOf(found)
            if (manifest == null) {
                return@withContext CompanionCard("", "", isReadable = false)
            }
            CompanionCard(
                name = shownText(manifest.name),
                author = shownText(manifest.author),
                isReadable = true,
                version = manifest.version,
                isFollowed = followedCompanionOf(manifest) != null,
            )
        }

    /** A companion comes from a stranger: a text without end would push the rest of the page away. */
    private fun shownText(text: String): String = text.take(MAX_COMPANION_TEXT)

    override suspend fun look(game: Game): Version? =
        withContext(Dispatchers.IO) {
            val followed = followedOf(game)
            if (followed == null) {
                return@withContext null
            }
            search.look(game.key.text, followed)?.version
        }

    override suspend fun ask(game: Game): CompanionAnswer =
        withContext(Dispatchers.IO) {
            val followed = followedOf(game)
            if (followed == null) {
                return@withContext CompanionAnswer.Unreachable
            }
            search.ask(game.key.text, followed)
        }

    override suspend fun hasNewer(game: Game): Boolean =
        withContext(Dispatchers.IO) {
            // Most games stop here, without a look at their folder.
            if (settings.companionCheck(game.key.text)?.newer == null) {
                return@withContext false
            }
            val followed = followedOf(game)
            followed != null && search.known(game.key.text, followed) != null
        }

    override fun startInstall(game: Game) {
        if (current.value == CompanionInstall.Running) {
            return
        }
        current.value = CompanionInstall.Running
        scope.launch { current.value = installOrAsk(game) }
    }

    override fun folderPicked(tree: Uri?) {
        val game = askedGame
        askedGame = null
        if (game == null) {
            return
        }
        current.value = CompanionInstall.Running
        scope.launch { current.value = installIn(game, tree) }
    }

    override fun dismissInstall() {
        askedGame = null
        current.value = null
    }

    private suspend fun installOrAsk(game: Game): CompanionInstall {
        val romFolder = app.romFolderUri(game.folderId)
        if (romFolder == null) {
            return CompanionInstall.Failed(CompanionFailure.Changed, page = null)
        }
        if (!hasAccess(app, romFolder, write = true)) {
            askedGame = game
            return CompanionInstall.FolderNeeded(Uri.parse(romFolder))
        }
        return installNow(game)
    }

    private suspend fun installIn(
        game: Game,
        picked: Uri?,
    ): CompanionInstall {
        val romFolder = app.romFolderUri(game.folderId)
        val page = followedOf(game)?.repository?.releasePage
        if (romFolder == null || picked == null) {
            return CompanionInstall.Failed(CompanionFailure.NoWriteAccess, page)
        }
        return when (allowWritingIn(app, romFolder, picked)) {
            WriteAccess.Granted -> installNow(game)
            WriteAccess.OtherFolder -> CompanionInstall.Failed(CompanionFailure.OtherFolder, page)
            WriteAccess.Refused -> CompanionInstall.Failed(CompanionFailure.NoWriteAccess, page)
        }
    }

    /** Installs the version the player was told about, never another one found meanwhile. */
    private suspend fun installNow(game: Game): CompanionInstall {
        val found = find(game)
        val manifest = found?.let(::manifestOf)
        val followed = manifest?.let(::followedCompanionOf)
        if (found == null || manifest == null || followed == null) {
            settings.forgetCompanionCheck(game.key.text)
            return CompanionInstall.Failed(CompanionFailure.Changed, page = null)
        }
        val page = followed.repository.releasePage
        val release = search.known(game.key.text, followed)
        if (release == null) {
            return CompanionInstall.Failed(CompanionFailure.Changed, page)
        }
        val bytes = downloadBytes(release)
        if (bytes == null) {
            return CompanionInstall.Failed(CompanionFailure.NotDownloaded, page)
        }
        when (verdictOn(bytes, release, manifest, COMPANION_CONSOLES.getValue(game.system), game.crc)) {
            DownloadVerdict.Usable -> Unit
            DownloadVerdict.NeedsNewerApp -> return CompanionInstall.Failed(CompanionFailure.NeedsNewerApp, page)
            DownloadVerdict.Unusable -> return CompanionInstall.Failed(CompanionFailure.Unusable, page)
        }
        if (!replace(game, found, bytes)) {
            return CompanionInstall.Failed(CompanionFailure.NotWritten, page)
        }
        search.noteInstalled(game.key.text, followed.copy(version = release.version))
        return CompanionInstall.Done(release.version)
    }

    /** The file of [release], null when it could not be downloaded whole. */
    private suspend fun downloadBytes(release: CompanionRelease): ByteArray? {
        val file = File(app.cacheDir, "companion-update.companion")
        try {
            val whole = withTimeoutOrNull(DOWNLOAD_TIMEOUT_MS) { download(release.url, release.size, file) {} }
            if (whole != true) {
                Log.w(LOG_TAG, "Cannot download the companion at ${release.url}, timed out: ${whole == null}")
                return null
            }
            return file.readBytes()
        } catch (e: IOException) {
            Log.w(LOG_TAG, "Cannot read the downloaded companion", e)
            return null
        } finally {
            file.delete()
        }
    }

    /** False, and the old file still there, when the folder refuses the new one. */
    private fun replace(
        game: Game,
        found: FoundCompanion,
        bytes: ByteArray,
    ): Boolean {
        isReplacing = true
        try {
            val folder = folderOf(game, found.romFolderUri)
            replaceCompanion(folder, found.file.name, bytes) { settings.setCompanionBeingReplaced(game.key.text, it) }
            return true
        } catch (e: IOException) {
            Log.w(LOG_TAG, "Cannot replace the companion beside ${game.path}", e)
            return false
        } finally {
            isReplacing = false
        }
    }

    private fun recoverReplacement(
        game: Game,
        romFolderUri: String,
    ) {
        val fileName = settings.companionBeingReplaced(game.key.text)
        // A running replacement settles its own files.
        if (fileName == null || isReplacing) {
            return
        }
        try {
            settleReplacement(folderOf(game, romFolderUri), fileName) {
                settings.setCompanionBeingReplaced(game.key.text, it)
            }
        } catch (e: IOException) {
            Log.w(LOG_TAG, "Cannot settle the companion beside ${game.path}", e)
        }
    }

    /** The folder that holds [game]; throws an [IOException] when it is gone. */
    private fun folderOf(
        game: Game,
        romFolderUri: String,
    ): Folder {
        var folder: Folder = TreeFolder.root(app.contentResolver, Uri.parse(romFolderUri))
        for (name in game.path.split('/').dropLast(1)) {
            val inside = folder.subfolder(name, create = false)
            if (inside == null) {
                throw IOException("No folder $name")
            }
            folder = inside
        }
        return folder
    }

    private fun followedOf(game: Game): FollowedCompanion? = find(game)?.let(::manifestOf)?.let(::followedCompanionOf)

    private fun manifestOf(found: FoundCompanion): CompanionManifest? {
        try {
            return readManifestIn(found.tree.open(found.file.id))
        } catch (e: IOException) {
            Log.w(LOG_TAG, "Cannot read the companion ${found.file.name}", e)
            return null
        }
    }

    private fun find(game: Game): FoundCompanion? {
        val console = COMPANION_CONSOLES[game.system]
        val romFolderUri = app.romFolderUri(game.folderId)
        val tree = app.romFolder(game.folderId)?.tree
        if (console == null || romFolderUri == null || tree == null) {
            return null
        }
        recoverReplacement(game, romFolderUri)
        val siblings =
            try {
                siblingsOf(tree, game.path)
            } catch (e: IOException) {
                Log.w(LOG_TAG, "Cannot look for a companion beside ${game.path}", e)
                return null
            }
        val file = findCompanionFile(siblings, game.fileName, console.id, game.crc) { tree.open(it.id) }
        if (file == null) {
            return null
        }
        return FoundCompanion(romFolderUri, tree, file)
    }
}
