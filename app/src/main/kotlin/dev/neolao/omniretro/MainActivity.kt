package dev.neolao.omniretro

import android.app.ActivityManager
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.util.Log
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.lifecycleScope
import dev.neolao.omniretro.bios.BIOS_CATALOG
import dev.neolao.omniretro.bios.BiosGate
import dev.neolao.omniretro.bios.BiosStatus
import dev.neolao.omniretro.bios.CoreGate
import dev.neolao.omniretro.bios.NEOGEO_BIOS_FILE
import dev.neolao.omniretro.bios.Ps2BiosPreparation
import dev.neolao.omniretro.bios.checkCore
import dev.neolao.omniretro.bios.checkDiscBios
import dev.neolao.omniretro.bios.discBiosFor
import dev.neolao.omniretro.bios.prepareAssets
import dev.neolao.omniretro.bios.preparePs2Bios
import dev.neolao.omniretro.bios.ps2RegionOf
import dev.neolao.omniretro.bios.systemDirectory
import dev.neolao.omniretro.bios.usableBios
import dev.neolao.omniretro.companion.COMPANION_CONSOLES
import dev.neolao.omniretro.companion.findCompanionFile
import dev.neolao.omniretro.companion.readManifestIn
import dev.neolao.omniretro.cover.keptCoverOf
import dev.neolao.omniretro.external.ExternalChoice
import dev.neolao.omniretro.external.ExternalLaunch
import dev.neolao.omniretro.external.GameLink
import dev.neolao.omniretro.external.externalChoiceOf
import dev.neolao.omniretro.external.externalLaunchOf
import dev.neolao.omniretro.external.installedEmulatorPackages
import dev.neolao.omniretro.folder.ReadTree
import dev.neolao.omniretro.folder.TreeNode
import dev.neolao.omniretro.folder.isFromProvider
import dev.neolao.omniretro.game.CrashMarker
import dev.neolao.omniretro.game.GAME_PROCESS
import dev.neolao.omniretro.game.GameActivity
import dev.neolao.omniretro.game.GameExit
import dev.neolao.omniretro.game.clearCrashMarker
import dev.neolao.omniretro.game.gameProcessRunning
import dev.neolao.omniretro.game.readCrashMarker
import dev.neolao.omniretro.game.showCrashScreen
import dev.neolao.omniretro.game.supportsGles3
import dev.neolao.omniretro.game.supportsGles32
import dev.neolao.omniretro.game.supportsVulkan
import dev.neolao.omniretro.game.waitsForGameEnd
import dev.neolao.omniretro.home.ACTION_PLAY_GAME
import dev.neolao.omniretro.home.CompanionCard
import dev.neolao.omniretro.home.CrashDialog
import dev.neolao.omniretro.home.HomeMessage
import dev.neolao.omniretro.home.LibraryScreen
import dev.neolao.omniretro.home.SHORTCUT_EXTRA_CRC
import dev.neolao.omniretro.home.SHORTCUT_EXTRA_SYSTEM
import dev.neolao.omniretro.home.ShortcutLookup
import dev.neolao.omniretro.home.SlowConsoleDialog
import dev.neolao.omniretro.home.UpdateDialog
import dev.neolao.omniretro.home.UpdateModel
import dev.neolao.omniretro.home.afterBiosFolderChosen
import dev.neolao.omniretro.home.homeMessageOf
import dev.neolao.omniretro.home.lookupShortcutGame
import dev.neolao.omniretro.home.pinGameShortcut
import dev.neolao.omniretro.home.shortcutKeyOf
import dev.neolao.omniretro.home.tabStepFor
import dev.neolao.omniretro.home.warnsAboutSpeed
import dev.neolao.omniretro.library.ArcadeGame
import dev.neolao.omniretro.library.Game
import dev.neolao.omniretro.library.findGame
import dev.neolao.omniretro.library.isIgnoredName
import dev.neolao.omniretro.library.key
import dev.neolao.omniretro.library.prepareArcade
import dev.neolao.omniretro.library.readSheetBytes
import dev.neolao.omniretro.library.siblingsOf
import dev.neolao.omniretro.rom.ARCADE_SYSTEM
import dev.neolao.omniretro.rom.AssetsFailure
import dev.neolao.omniretro.rom.Core
import dev.neolao.omniretro.rom.DiscFile
import dev.neolao.omniretro.rom.OpenFile
import dev.neolao.omniretro.rom.PS2_SYSTEM
import dev.neolao.omniretro.rom.Ps2BiosProblem
import dev.neolao.omniretro.rom.RomResolution
import dev.neolao.omniretro.rom.THREE_DS_SYSTEM
import dev.neolao.omniretro.rom.ciaLaunchOf
import dev.neolao.omniretro.rom.corePackagedIn
import dev.neolao.omniretro.rom.discLaunch
import dev.neolao.omniretro.rom.endTolerant
import dev.neolao.omniretro.rom.isEncryptedThreeDsGame
import dev.neolao.omniretro.rom.prepareRom
import dev.neolao.omniretro.rom.readAt
import dev.neolao.omniretro.rom.readsInPlace
import dev.neolao.omniretro.rom.sheetReferences
import dev.neolao.omniretro.rom.withCore
import dev.neolao.omniretro.save.FolderChoice
import dev.neolao.omniretro.save.coreSavesDirectory
import dev.neolao.omniretro.save.gameName
import dev.neolao.omniretro.save.repairInstallation
import dev.neolao.omniretro.save.saveLock
import dev.neolao.omniretro.settings.FolderRole
import dev.neolao.omniretro.settings.PS2_REFUSAL_TEXTS
import dev.neolao.omniretro.settings.ReportPage
import dev.neolao.omniretro.settings.Settings
import dev.neolao.omniretro.settings.SetupActivity
import dev.neolao.omniretro.settings.ThemeChoice
import dev.neolao.omniretro.settings.chooseSaveFolder
import dev.neolao.omniretro.settings.isDarkTheme
import dev.neolao.omniretro.settings.readPs2BiosFolder
import dev.neolao.omniretro.settings.rememberFolderPicker
import dev.neolao.omniretro.settings.romFolderId
import dev.neolao.omniretro.settings.shouldShowSetup
import dev.neolao.omniretro.ui.EdgeToEdgeBars
import dev.neolao.omniretro.ui.OmniRetroTheme
import dev.neolao.omniretro.ui.SYSTEM_NAMES
import dev.neolao.omniretro.update.CheckOrigin
import dev.neolao.omniretro.update.UpdateEvent
import dev.neolao.omniretro.update.UpdateState
import dev.neolao.omniretro.update.deviceAbi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStream
import android.provider.Settings as AndroidSettings

private const val MAX_COMPANION_TEXT = 100
private const val LIBRARY_STATE = "library"
private const val VIEWED_REPORT_KEY = "viewed_report"
private const val LOG_TAG = "OmniRetro"
private const val GAME_END_POLL_MILLIS = 500L

private data class Opened(
    val displayName: String,
    /** The name shown to the player: the library title, or the file-derived name outside the library. */
    val title: String,
    /** The name the game's saves and save states carry: the set's name for a disc set, the file's base name otherwise. */
    val saveBaseName: String,
    val resolution: RomResolution,
    /** The library key text of the game, null for a ROM opened from outside the library. */
    val gameKey: String? = null,
    /** The serial read in the game's disc, empty when none was read or the ROM is opened from outside the library. */
    val serial: String = "",
    /** The document of the companion found beside the game, null without one. */
    val companionUri: String? = null,
    /** Whether the game is recorded from its loading on. */
    val diagnostic: Boolean = false,
)

/** A launch waiting for the player's answer to the slow-console warning of [system]. */
private class SlowWarning(
    val system: String,
    val play: () -> Unit,
)

class MainActivity : ComponentActivity() {
    private val unfocusedTabSteps = MutableSharedFlow<Int>(extraBufferCapacity = 1)

    private var message by mutableStateOf<HomeMessage?>(null)
    private var saveFolderVersion by mutableIntStateOf(0)
    private var theme by mutableStateOf(ThemeChoice.AUTOMATIC)
    private var romOpening: Job? = null
    private var slowWarning by mutableStateOf<SlowWarning?>(null)
    private var crashed by mutableStateOf<CrashMarker?>(null)

    /** Looks again while the process of a game that left the screen is still ending; null or cancelled out of sight. */
    private var gameEndWatch: Job? = null
    private var viewedReportName by mutableStateOf<String?>(null)
    private val updates: UpdateModel by viewModels()
    private val states by lazy { LibraryStates(this) }
    private val backups by lazy { LibraryBackups(this) }
    private val app get() = application as OmniRetroApplication
    private val library get() = app.library

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        viewedReportName = savedInstanceState?.getString(VIEWED_REPORT_KEY)
        app.keepBiosCurrent()
        // Not tied to the started state: it keeps listening while the setup is on top.
        lifecycleScope.launch { app.bios.folderChoices.collect { message = message.afterBiosFolderChosen() } }
        theme = Settings(this).theme
        if (shouldShowSetup(savedInstanceState == null, Settings(this).romFolderUris)) {
            startActivity(Intent(this, SetupActivity::class.java))
        }
        if (savedInstanceState == null) {
            openShortcutGame(intent)
        }
        setContent {
            val picker =
                rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                    if (uri != null) {
                        openRom(uri)
                    }
                }
            val folderPicker =
                rememberFolderPicker { uri ->
                    if (uri != null) {
                        saveFolderPicked(uri)
                    }
                }
            val state by library.state.collectAsState()
            var onCheckUpdates: (() -> Unit)? = null
            if (updates.available) {
                onCheckUpdates = { updates.send(UpdateEvent.CheckStarted(CheckOrigin.Manual)) }
            }
            val update = updates.state
            LaunchedEffect(update) {
                if (update is UpdateState.Installing) {
                    openInstaller()
                }
            }
            val records by app.records.records.collectAsState()
            val syncNotice =
                app.saveSync
                    ?.notice
                    ?.collectAsState()
                    ?.value
            val shownMessage = message?.text ?: syncNotice
            val dark = isDarkTheme(theme, isSystemInDarkTheme())
            EdgeToEdgeBars(dark)
            val libraryState = rememberSaveableStateHolder()
            OmniRetroTheme(dark) {
                val crashReport by app.crashReporter.lastReport.collectAsState()
                // The page of the report covers the message, which comes back after it: the game can still be restarted.
                crashed?.takeIf { viewedReportName == null }?.let { marker ->
                    val written = crashReport
                    var onViewReport: (() -> Unit)? = null
                    if (written != null && written.launchId == marker.launchId) {
                        onViewReport = { viewedReportName = written.fileName }
                    }
                    CrashDialog(
                        marker.shownName,
                        onRestart = { restart(marker) },
                        onDismiss = ::dismissCrash,
                        onViewReport = onViewReport,
                    )
                }
                val report = viewedReportName
                if (report != null) {
                    ReportPage(report, onBack = ::closeReport)
                } else {
                    // Kept while a report is read, so that the library comes back on the same tab.
                    libraryState.SaveableStateProvider(LIBRARY_STATE) {
                        LibraryScreen(
                            state = state,
                            records = records,
                            message = shownMessage,
                            missing = app.missingCovers,
                            onOpenRom = { picker.launch(arrayOf("*/*")) },
                            onLaunch = ::openGame,
                            canDiagnose = ::canDiagnose,
                            onDiagnose = { openBuiltIn(it, diagnostic = true) },
                            onToggleFavorite = { app.records.toggleFavorite(it.key) },
                            onAddToHome = ::addToHome,
                            states = states,
                            covers = app.customCovers,
                            fetchedCovers = app.fetchedCovers,
                            coverSearch = app.coverSearch,
                            onFetchCover = app.coverFetcher::request,
                            backups = backups,
                            addOns = app.addOns,
                            arcadeGameOf = ::arcadeGameOf,
                            companionOf = ::companionCardOf,
                            saveFolderVersion = saveFolderVersion,
                            onChooseSaveFolder = { folderPicker.launch(FolderRole.Save) },
                            theme = theme,
                            onThemeChange = { theme = it },
                            updateState = update,
                            onCheckUpdates = onCheckUpdates,
                            unfocusedTabSteps = unfocusedTabSteps,
                            saveSync = app.saveSync,
                        )
                    }
                }
                slowWarning?.let { warning ->
                    SlowConsoleDialog(
                        console = stringResource(SYSTEM_NAMES.getValue(warning.system)),
                        onPlay = { dontAskAgain -> playAfterWarning(warning, dontAskAgain) },
                        onCancel = { slowWarning = null },
                    )
                }
                if (crashed == null) {
                    UpdateDialog(
                        state = update,
                        onUpdate = { updates.send(UpdateEvent.UpdateChosen) },
                        onLater = { updates.send(UpdateEvent.Dismissed) },
                        onCancel = updates::cancelDownload,
                        onRetry = { updates.send(UpdateEvent.Retry) },
                        onOpenSettings = ::openInstallSettings,
                    )
                }
            }
        }
    }

    // The report that is being read stays open when Android ends the app in the background, or recreates the activity for a new language.
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(VIEWED_REPORT_KEY, viewedReportName)
    }

    // Reached only when no view took the key: right after launch nothing is focused, so the library never sees L1/R1.
    override fun onKeyDown(
        keyCode: Int,
        event: KeyEvent,
    ): Boolean {
        val step = tabStepFor(keyCode)
        if (step == 0) {
            return super.onKeyDown(keyCode, event)
        }
        unfocusedTabSteps.tryEmit(step)
        return true
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openShortcutGame(intent)
    }

    private fun openShortcutGame(shortcut: Intent) {
        if (shortcut.action != ACTION_PLAY_GAME) {
            return
        }
        if (shortcut.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) {
            return
        }
        val system = shortcut.getStringExtra(SHORTCUT_EXTRA_SYSTEM)
        val crc = shortcut.getStringExtra(SHORTCUT_EXTRA_CRC)
        val key = shortcutKeyOf(system, crc)
        if (key == null) {
            message = HomeMessage(getString(R.string.shortcut_invalid))
            return
        }
        val scansBefore = library.state.value.completedScans
        library.requestScan()
        // A later tap, another shortcut or leaving the screen cancels the wait like any launch.
        replaceOpening {
            val lookup =
                library.state
                    .map { lookupShortcutGame(key, it, scansBefore) }
                    .first { it != ShortcutLookup.Wait }
            when (lookup) {
                is ShortcutLookup.Found -> openGame(lookup.game)
                else -> message = HomeMessage(getString(R.string.shortcut_game_gone))
            }
        }
    }

    private fun addToHome(game: Game) {
        val kept =
            keptCoverOf(
                app.customCovers.byGame.value[game.key],
                app.fetchedCovers.byGame.value[game.key],
                Settings(this).downloadCovers,
            )
        lifecycleScope.launch {
            if (!pinGameShortcut(
                    this@MainActivity,
                    game,
                    MainActivity::class.java,
                    kept?.file,
                )
            ) {
                message = HomeMessage(getString(R.string.shortcut_failed))
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (updates.state is UpdateState.PermissionNeeded) {
            updates.send(UpdateEvent.PermissionChecked(canInstall()))
        }
        lookForStoppedGame()
    }

    override fun onPause() {
        gameEndWatch?.cancel()
        super.onPause()
    }

    private fun lookForStoppedGame() {
        val marker = readCrashMarker(filesDir)
        val running = gameProcessRunning(this)
        if (waitsForGameEnd(marker, running)) {
            gameEndWatch?.cancel()
            gameEndWatch =
                lifecycleScope.launch {
                    delay(GAME_END_POLL_MILLIS)
                    lookForStoppedGame()
                }
            return
        }
        if (marker != null && showCrashScreen(marker, gameExits())) {
            crashed = marker
            app.crashReporter.report(marker)
            return
        }
        // A marker left by a game that is gone without crashing (force stop), or unreadable: drop it.
        if (!running) {
            clearCrashMarker(filesDir)
        }
    }

    /** The exits of game processes; null before Android 11, which keeps no exit records. */
    private fun gameExits(): List<GameExit>? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return null
        }
        val exits = getSystemService(ActivityManager::class.java).getHistoricalProcessExitReasons(packageName, 0, 0)
        return exits.filter { it.processName.endsWith(GAME_PROCESS) }.map { GameExit(it.pid, it.reason) }
    }

    private fun dismissCrash() {
        clearCrashMarker(filesDir)
        crashed = null
    }

    /** Back from the crash report, to the message it was opened from. */
    private fun closeReport() {
        app.crashReporter.forgetDeleted()
        viewedReportName = null
    }

    private fun restart(marker: CrashMarker) {
        dismissCrash()
        startActivity(GameActivity.restartIntent(this, marker))
    }

    // The folders may have changed since the last look: scan each time the screen comes back. A game that ended comes back here too, its save written.
    override fun onStart() {
        super.onStart()
        app.coverFetcher.resume()
        library.requestScan()
        app.saveSync?.syncAll()
    }

    private fun saveFolderPicked(tree: Uri) {
        lifecycleScope.launch {
            val choice = withContext(Dispatchers.IO) { saveLock.withLock { chooseSaveFolder(this@MainActivity, tree) } }
            if (choice == FolderChoice.Refused) {
                message = HomeMessage(getString(R.string.folder_refused))
                return@launch
            }
            saveFolderVersion++
        }
    }

    private fun openRom(uri: Uri) {
        open {
            val displayName = displayNameOf(uri)
            val name = gameName(displayName)
            Opened(displayName, name, name, prepare(uri, displayName))
        }
    }

    private fun openGame(game: Game) {
        when (val choice = externalChoiceFor(game)) {
            ExternalChoice.BuiltIn -> openBuiltIn(game, diagnostic = false)
            is ExternalChoice.Missing -> {
                romOpening?.cancel()
                val console = getString(SYSTEM_NAMES.getValue(game.system))
                message = HomeMessage(getString(R.string.external_missing, choice.emulator.label, console))
            }
            is ExternalChoice.Launch -> openExternal(game, choice)
        }
    }

    private fun openBuiltIn(
        game: Game,
        diagnostic: Boolean,
    ) {
        open(onPrepared = {
            app.records.recordLaunch(game.key, System.currentTimeMillis())
        }) { prepareGame(game)?.copy(diagnostic = diagnostic) }
    }

    /** Another emulator app cannot be recorded. */
    private fun canDiagnose(game: Game): Boolean = externalChoiceFor(game) == ExternalChoice.BuiltIn

    private fun externalChoiceFor(game: Game): ExternalChoice {
        val storedId = Settings(this).externalEmulator(game.system)
        return externalChoiceOf(game.system, storedId, installedEmulatorPackages(this))
    }

    private fun startGame(
        opened: Opened,
        intent: Intent,
    ) {
        if (opened.diagnostic) {
            startActivity(GameActivity.withDiagnostic(intent))
        } else {
            startActivity(intent)
        }
    }

    /** Hands the game's own document to the chosen emulator: nothing is copied, prepared or saved here. */
    private fun openExternal(
        game: Game,
        choice: ExternalChoice.Launch,
    ) {
        replaceOpening {
            val documentUri = withContext(Dispatchers.IO) { documentUriOf(game) }
            if (documentUri == null) {
                gameGone()
                return@replaceOpening
            }
            val launch = externalLaunchOf(choice, documentUri.toString())
            try {
                startActivity(externalIntent(launch))
                app.records.recordLaunch(game.key, System.currentTimeMillis())
            } catch (e: ActivityNotFoundException) {
                Log.w(LOG_TAG, "Cannot start ${choice.emulator.label}", e)
                message = HomeMessage(getString(R.string.external_failed, choice.emulator.label))
            } catch (e: SecurityException) {
                Log.w(LOG_TAG, "Cannot start ${choice.emulator.label}", e)
                message = HomeMessage(getString(R.string.external_failed, choice.emulator.label))
            }
        }
    }

    /** Runs [opening] as the one game launch in progress, once the previous one has stopped. */
    private fun replaceOpening(opening: suspend () -> Unit) {
        message = null
        slowWarning = null
        val previous = romOpening
        romOpening =
            lifecycleScope.launch {
                // The copy is blocking: wait for the previous one so two copies never write the same file.
                previous?.cancelAndJoin()
                opening()
            }
    }

    private fun gameGone() {
        message = HomeMessage(getString(R.string.game_unavailable))
        library.requestScan()
    }

    private fun externalIntent(launch: ExternalLaunch): Intent {
        val documentUri = Uri.parse(launch.documentUri)
        val intent = Intent(launch.action)
        intent.setClassName(launch.packageName, launch.activityClass)
        when (val link = launch.link) {
            GameLink.Data -> intent.data = documentUri
            is GameLink.Extra -> intent.putExtra(link.name, launch.documentUri)
        }
        for ((name, value) in launch.booleanExtras) {
            intent.putExtra(name, value)
        }
        // The clip data grants the link too when the emulator receives it as an extra.
        intent.clipData = ClipData.newRawUri("", documentUri)
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        return intent
    }

    /** The document link of [game] in its ROM folder, null when the folder or the file is gone. */
    private fun documentUriOf(game: Game): Uri? {
        val treeUri = romFolderUriOf(game)
        if (treeUri == null) {
            return null
        }
        val found = gameFileOf(game)
        if (found == null) {
            return null
        }
        val (_, file) = found
        return DocumentsContract.buildDocumentUriUsingTree(Uri.parse(treeUri), file.id)
    }

    private fun romFolderUriOf(game: Game): String? =
        Settings(this).romFolderUris.firstOrNull { romFolderId(it) == game.folderId }

    /** The ROM folder tree of [game] and its file in it, null when the folder or the file is gone. */
    private fun gameFileOf(game: Game): Pair<ReadTree, TreeNode>? {
        val tree = app.romFolder(game.folderId)?.tree
        if (tree == null) {
            return null
        }
        val file =
            try {
                findGame(tree, game.path)
            } catch (e: IOException) {
                Log.w(LOG_TAG, "Cannot look for ${game.path}", e)
                null
            }
        if (file == null) {
            return null
        }
        return Pair(tree, file)
    }

    /** Prepares the game off the main thread; null from [prepareOpened] means the game is gone. */
    private fun open(
        onPrepared: () -> Unit = {},
        prepareOpened: () -> Opened?,
    ) {
        replaceOpening {
            val opened = withContext(Dispatchers.IO) { prepareOpened()?.let(::gateCore) }
            if (opened == null) {
                gameGone()
                return@replaceOpening
            }
            val system = systemOf(opened.resolution)
            if (system != null) {
                app.saveSync?.beforeGame(system, opened.saveBaseName)
                if (withContext(Dispatchers.IO) { warnsBeforeLaunch(system) }) {
                    slowWarning = SlowWarning(system) { startOpened(opened, onPrepared) }
                    return@replaceOpening
                }
            }
            startOpened(opened, onPrepared)
        }
    }

    private fun systemOf(resolution: RomResolution): String? =
        when (resolution) {
            is RomResolution.Prepared -> resolution.system
            is RomResolution.Disc -> resolution.system
            is RomResolution.Failure -> null
        }

    private fun warnsBeforeLaunch(system: String): Boolean =
        warnsAboutSpeed(system, deviceAbi(), Settings(this).slowWarningSilenced(system))

    private fun playAfterWarning(
        warning: SlowWarning,
        dontAskAgain: Boolean,
    ) {
        slowWarning = null
        if (dontAskAgain) {
            lifecycleScope.launch(Dispatchers.IO) { Settings(this@MainActivity).silenceSlowWarning(warning.system) }
        }
        warning.play()
    }

    private fun startOpened(
        opened: Opened,
        onPrepared: () -> Unit,
    ) {
        when (val resolution = opened.resolution) {
            is RomResolution.Prepared -> {
                onPrepared()
                startGame(
                    opened,
                    GameActivity.intent(
                        this@MainActivity,
                        resolution,
                        opened.saveBaseName,
                        opened.title,
                        opened.gameKey,
                        opened.displayName,
                        opened.companionUri,
                    ),
                )
            }
            is RomResolution.Disc -> {
                onPrepared()
                startGame(
                    opened,
                    GameActivity.discIntent(
                        this@MainActivity,
                        resolution,
                        opened.saveBaseName,
                        opened.title,
                        opened.gameKey,
                        opened.displayName,
                        opened.serial,
                    ),
                )
            }
            is RomResolution.Failure -> message = homeMessageOf(resolution, failureMessage(resolution))
        }
    }

    /** Stops a prepared game whose core cannot run here or whose bundled files cannot be put in place. */
    private fun gateCore(opened: Opened): Opened {
        val resolution = withChosenCore(opened.resolution)
        val core: Core
        val system: String
        if (resolution is RomResolution.Prepared) {
            core = resolution.core
            system = resolution.system
        } else if (resolution is RomResolution.Disc) {
            core = resolution.core
            system = resolution.system
        } else {
            return opened
        }
        val gate =
            checkCore(
                core,
                Process.is64Bit(),
                { isPackaged(core) },
                supportsGles3(this),
                supportsGles32(this),
                supportsVulkan(this),
            ) { bundled ->
                prepareAssets(bundled, systemDirectory(filesDir, core), { assets.open(bundled.archive) })
            }
        val failure =
            coreFailure(gate, opened.displayName, system)
                ?: preparePs2BiosOrFail(opened, core, system)
                ?: encryptionFailure(opened.displayName, resolution)
        if (failure == null) {
            return opened.copy(resolution = threeDsLaunch(opened.displayName, resolution))
        }
        return opened.copy(resolution = failure)
    }

    /** Repairs an interrupted installation of an update or DLC before a 3DS game starts, and shows a game `.cia` to the core as its executable. */
    private fun threeDsLaunch(
        fileName: String,
        resolution: RomResolution,
    ): RomResolution {
        if (resolution !is RomResolution.Disc || resolution.system != THREE_DS_SYSTEM) {
            return resolution
        }
        try {
            repairInstallation(coreSavesDirectory(filesDir))
        } catch (e: IOException) {
            Log.w(LOG_TAG, "Cannot repair the installation of an update or DLC", e)
        }
        try {
            val game = resolution.files.first()
            return ciaLaunchOf(resolution, endTolerant { openDocument(Uri.parse(game.documentUri)) })
        } catch (e: IOException) {
            Log.w(LOG_TAG, "Cannot prepare the 3DS game $fileName", e)
            return RomResolution.Failure.Unreadable(fileName)
        } catch (e: SecurityException) {
            Log.w(LOG_TAG, "Cannot prepare the 3DS game $fileName", e)
            return RomResolution.Failure.Unreadable(fileName)
        }
    }

    private fun isPackaged(core: Core): Boolean = corePackagedIn(File(applicationInfo.nativeLibraryDir))(core)

    /** Stops a 3DS game the core cannot read because it is encrypted; a file that cannot be read is left to the core. */
    private fun encryptionFailure(
        fileName: String,
        resolution: RomResolution,
    ): RomResolution.Failure? {
        val encrypted =
            try {
                isEncryptedThreeDs(resolution)
            } catch (e: IOException) {
                Log.w(LOG_TAG, "Cannot read the header of $fileName", e)
                false
            } catch (e: SecurityException) {
                Log.w(LOG_TAG, "Cannot read the header of $fileName", e)
                false
            }
        if (encrypted) {
            return RomResolution.Failure.Encrypted(fileName)
        }
        return null
    }

    private fun isEncryptedThreeDs(resolution: RomResolution): Boolean {
        if (resolution is RomResolution.Prepared && resolution.system == THREE_DS_SYSTEM) {
            return isEncryptedThreeDsGame(resolution.file.name, headerReader { FileInputStream(resolution.file) })
        }
        if (resolution is RomResolution.Disc && resolution.system == THREE_DS_SYSTEM) {
            val game = resolution.files.first()
            return isEncryptedThreeDsGame(game.virtualPath, headerReader { openDocument(Uri.parse(game.documentUri)) })
        }
        return false
    }

    /** The reader [isEncryptedThreeDsGame] asks for over the file [open] opens; a file that ends early fails with an [IOException]. */
    private fun headerReader(open: OpenFile): (Long, Int) -> ByteArray =
        { offset, length ->
            readAt(open, offset, length)
                ?: ByteArray(0)
        }

    private fun openDocument(uri: Uri): InputStream {
        val input = contentResolver.openInputStream(uri)
        if (input == null) {
            throw IOException("Cannot open $uri")
        }
        return input
    }

    /** What stops a PlayStation 2 game for want of a BIOS, after putting the one its region needs where its core reads it. */
    private fun preparePs2BiosOrFail(
        opened: Opened,
        core: Core,
        system: String,
    ): RomResolution.Failure? {
        if (system != PS2_SYSTEM) {
            return null
        }
        val folder = readPs2BiosFolder(this, app.ps2BiosScanner)
        val prepared =
            preparePs2Bios(folder.scan, ps2RegionOf(opened.serial), systemDirectory(filesDir, core), folder::open)
        if (prepared is Ps2BiosPreparation.Failed) {
            return RomResolution.Failure.Ps2Bios(opened.displayName, prepared.problem)
        }
        return null
    }

    /** [resolution] for the core the player chose for its console, which the game and the gate then use. */
    private fun withChosenCore(resolution: RomResolution): RomResolution {
        val system = systemOf(resolution)
        if (system == null) {
            return resolution
        }
        val chosen = Settings(this).chosenCore(system)
        if (chosen == null) {
            return resolution
        }
        return resolution.withCore(chosen)
    }

    private fun coreFailure(
        gate: CoreGate,
        fileName: String,
        system: String,
    ): RomResolution.Failure? =
        when (gate) {
            CoreGate.Go -> null
            CoreGate.Needs64Bit -> RomResolution.Failure.Needs64Bit(fileName, system)
            CoreGate.NeedsArm64 -> RomResolution.Failure.NeedsArm64(fileName, system)
            CoreGate.NeedsGles3 -> RomResolution.Failure.NeedsGles3(fileName, system)
            CoreGate.NeedsVulkan -> RomResolution.Failure.NeedsVulkan(fileName, system)
            CoreGate.NeedsVulkanOrGles32 -> RomResolution.Failure.NeedsVulkanOrGles32(fileName, system)
            is CoreGate.AssetsFailed -> RomResolution.Failure.CoreFilesFailed(fileName, system, gate.reason)
        }

    private fun prepareGame(game: Game): Opened? {
        val found = gameFileOf(game)
        if (found == null) {
            return null
        }
        val (tree, file) = found
        val biosFailure = discBiosFailure(game)
        val disc = discOf(game, tree)
        val resolution =
            if (biosFailure != null) {
                biosFailure
            } else if (disc != null) {
                disc
            } else if (game.system == ARCADE_SYSTEM) {
                prepareArcadeGame(game, tree, file)
            } else {
                prepareRom(
                    game.fileName,
                    { tree.open(file.id) },
                    File(cacheDir, "rom"),
                    game.system,
                    game.crc,
                ) { Log.w(LOG_TAG, "Cannot read ROM ${game.fileName}", it) }
            }
        return Opened(
            game.fileName,
            game.title,
            game.saveBaseName(),
            resolution,
            game.key.text,
            game.serial,
            companionUriOf(game, tree),
        )
    }

    private fun companionUriOf(
        game: Game,
        tree: ReadTree,
    ): String? {
        val treeUri = romFolderUriOf(game)
        val companion = companionFileOf(game, tree)
        if (treeUri == null || companion == null) {
            return null
        }
        return DocumentsContract.buildDocumentUriUsingTree(Uri.parse(treeUri), companion.id).toString()
    }

    /** What the arcade list knows of [game]; null for another console. Blocking. */
    private fun arcadeGameOf(game: Game): ArcadeGame? {
        if (game.system != ARCADE_SYSTEM) {
            return null
        }
        return app.arcadeList.game(game.crc)
    }

    /** The companion of [game] for its page; null without one. Blocking. */
    private fun companionCardOf(game: Game): CompanionCard? {
        val tree = gameFileOf(game)?.first
        if (tree == null) {
            return null
        }
        val file = companionFileOf(game, tree)
        if (file == null) {
            return null
        }
        try {
            val manifest = readManifestIn(tree.open(file.id))
            if (manifest != null) {
                return CompanionCard(shownText(manifest.name), shownText(manifest.author), isReadable = true)
            }
        } catch (e: IOException) {
            Log.w(LOG_TAG, "Cannot read the companion beside ${game.path}", e)
        }
        return CompanionCard("", "", isReadable = false)
    }

    /** A companion comes from a stranger: a text without end would push the rest of the page away. */
    private fun shownText(text: String): String = text.take(MAX_COMPANION_TEXT)

    private fun companionFileOf(
        game: Game,
        tree: ReadTree,
    ): TreeNode? {
        val console = COMPANION_CONSOLES[game.system]
        if (console == null) {
            return null
        }
        val siblings =
            try {
                siblingsOf(tree, game.path)
            } catch (e: IOException) {
                Log.w(LOG_TAG, "Cannot look for a companion beside ${game.path}", e)
                return null
            }
        return findCompanionFile(siblings, game.fileName, console.id, game.crc) { tree.open(it.id) }
    }

    // A disc is too big to copy at each launch: the game process reads its files from their documents (null for a cartridge or a zipped disc).
    private fun discOf(
        game: Game,
        tree: ReadTree,
    ): RomResolution? {
        if (!readsInPlace(game.system, game.fileName)) {
            return null
        }
        val treeUri = romFolderUriOf(game)
        if (treeUri == null) {
            return null
        }
        val siblings =
            try {
                siblingsOf(tree, game.path)
            } catch (e: IOException) {
                Log.w(LOG_TAG, "Cannot list the folder of ${game.path}", e)
                return RomResolution.Failure.Unreadable(game.fileName)
            }
        val nodes = siblings.filter { !it.isFolder && !isIgnoredName(it.name) }.associateBy { it.name }
        val indexedReferences = app.indexedReferences(game)
        val resolution =
            try {
                discLaunch(
                    game.system,
                    game.fileName,
                    nodes.keys.toList(),
                    indexedReferences,
                    { sheetReferencesOf(tree, nodes.getValue(it)) },
                    { name, failure -> Log.w(LOG_TAG, "Skipped the unreadable disc list $name", failure) },
                ) { name ->
                    nodes[name]?.let {
                        DocumentsContract
                            .buildDocumentUriUsingTree(
                                Uri.parse(treeUri),
                                it.id,
                            ).toString()
                    }
                }
            } catch (e: IOException) {
                Log.w(LOG_TAG, "Cannot read the disc sheets of ${game.path}", e)
                return RomResolution.Failure.Unreadable(game.fileName)
            }
        if (resolution is RomResolution.Disc) {
            return withGeneratedM3u(resolution, game.fileName)
        }
        return resolution
    }

    private fun sheetReferencesOf(
        tree: ReadTree,
        sheet: TreeNode,
    ): List<String> =
        tree.open(sheet.id).use {
            sheetReferences(sheet.name, String(readSheetBytes(it, sheet.name), Charsets.UTF_8))
        }

    // The generated .m3u is a file of the cache, sent to the core like any disc file.
    private fun withGeneratedM3u(
        disc: RomResolution.Disc,
        fileName: String,
    ): RomResolution {
        val m3u = disc.generatedM3u
        if (m3u == null) {
            return disc
        }
        val file = File(File(cacheDir, "disc").apply { mkdirs() }, "generated.m3u")
        try {
            file.writeText(m3u.text)
        } catch (e: IOException) {
            Log.w(LOG_TAG, "Cannot write the disc list of $fileName", e)
            return RomResolution.Failure.Unreadable(fileName)
        }
        val listing = DiscFile(m3u.virtualPath, Uri.fromFile(file).toString())
        return disc.copy(files = listOf(listing) + disc.files, generatedM3u = null)
    }

    // Usable is judged on the copies the core will read; the BIOS check only tells a wrong version from a missing file.
    private fun discBiosFailure(game: Game): RomResolution.Failure? {
        val needed = discBiosFor(game.system, game.fileName)
        if (needed.isEmpty()) {
            return null
        }
        val usable = usableBios(BIOS_CATALOG, systemDirectory(filesDir))
        val wrong =
            app.bios.state.value.lines
                .filter { it.status is BiosStatus.WrongVersion }
                .map { it.entry.fileName }
                .toSet()
        return when (val gate = checkDiscBios(needed, usable, wrong)) {
            is BiosGate.Go -> null
            is BiosGate.Missing -> RomResolution.Failure.MissingBios(game.fileName, gate.fileNames)
            is BiosGate.WrongVersion -> RomResolution.Failure.WrongVersionBios(game.fileName, gate.fileNames)
        }
    }

    // The BIOS files are copied to the system directory the core reads, so its content is what the game will see.
    private fun prepareArcadeGame(
        game: Game,
        tree: ReadTree,
        file: TreeNode,
    ): RomResolution {
        val siblings =
            try {
                siblingsOf(tree, game.path)
            } catch (e: IOException) {
                Log.w(LOG_TAG, "Cannot list the folder of ${game.path}", e)
                return RomResolution.Failure.Unreadable(game.fileName)
            }
        val biosPresent = File(systemDirectory(filesDir), NEOGEO_BIOS_FILE).isFile
        return prepareArcade(
            tree,
            file,
            siblings,
            app.arcadeList.game(game.crc),
            biosPresent,
            File(cacheDir, "rom"),
        ) { Log.w(LOG_TAG, "Cannot read ROM ${game.fileName}", it) }
    }

    // Leaving the screen (Back) while the ROM is being prepared cancels the launch.
    override fun onStop() {
        super.onStop()
        romOpening?.cancel()
        if (updates.state is UpdateState.Downloading && !isChangingConfigurations) {
            updates.cancelDownload()
        }
    }

    private fun prepare(
        uri: Uri,
        displayName: String,
    ): RomResolution =
        prepareRom(
            displayName,
            { openPicked(uri) },
            File(cacheDir, "rom"),
            null,
            null,
        ) { Log.w(LOG_TAG, "Cannot read ROM $displayName", it) }

    private fun openPicked(uri: Uri): InputStream? {
        if (!isFromProvider(uri)) {
            return null
        }
        return contentResolver.openInputStream(uri)
    }

    private fun displayNameOf(uri: Uri): String {
        try {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val name = cursor.getString(0)
                    if (name != null) {
                        return name
                    }
                }
            }
        } catch (e: SecurityException) {
            Log.w(LOG_TAG, "Cannot query display name of $uri", e)
        } catch (e: IllegalArgumentException) {
            Log.w(LOG_TAG, "Cannot query display name of $uri", e)
        }
        return uri.lastPathSegment.orEmpty()
    }

    private fun missingBiosMessage(failure: RomResolution.Failure.MissingBios): String {
        val names = namesText(failure.biosFileNames)
        if (failure.biosFileNames.size == 1) {
            return getString(R.string.error_missing_bios, failure.fileName, names)
        }
        return getString(R.string.error_missing_one_bios, failure.fileName, names)
    }

    private fun ps2BiosMessage(failure: RomResolution.Failure.Ps2Bios): String =
        when (val problem = failure.problem) {
            Ps2BiosProblem.NoFolder -> getString(R.string.error_ps2_bios_no_folder, failure.fileName)
            Ps2BiosProblem.FolderUnreadable -> getString(R.string.error_ps2_bios_unreadable, failure.fileName)
            Ps2BiosProblem.NoneFound -> getString(R.string.error_ps2_bios_none, failure.fileName)
            Ps2BiosProblem.CopyFailed -> getString(R.string.error_ps2_bios_copy, failure.fileName)
            is Ps2BiosProblem.OnlyRefused ->
                getString(
                    R.string.error_ps2_bios_refused,
                    failure.fileName,
                    problem.fileName,
                    getString(PS2_REFUSAL_TEXTS.getValue(problem.reason)),
                )
        }

    private fun namesText(names: List<String>): String {
        if (names.size == 1) {
            return names.single()
        }
        val others = names.dropLast(1).joinToString(", ")
        return getString(R.string.error_names_or, others, names.last())
    }

    private fun failureMessage(failure: RomResolution.Failure): String =
        when (failure) {
            is RomResolution.Failure.Unsupported -> getString(R.string.error_unsupported, failure.fileName)
            is RomResolution.Failure.CorruptZip -> getString(R.string.error_corrupt_zip, failure.fileName)
            is RomResolution.Failure.Empty -> getString(R.string.error_empty, failure.fileName)
            is RomResolution.Failure.Unreadable -> getString(R.string.error_unreadable, failure.fileName)
            is RomResolution.Failure.MissingParent ->
                getString(R.string.error_missing_parent, failure.fileName, failure.parentFileName)
            is RomResolution.Failure.MissingDiscFile ->
                getString(R.string.error_missing_disc_file, failure.fileName, failure.missingFileName)
            is RomResolution.Failure.MissingBios -> missingBiosMessage(failure)
            is RomResolution.Failure.WrongVersionBios ->
                getString(R.string.error_wrong_bios, failure.fileName, namesText(failure.biosFileNames))
            is RomResolution.Failure.Needs64Bit ->
                getString(R.string.error_needs_64_bit, systemNameOf(failure.system))
            is RomResolution.Failure.NeedsArm64 ->
                getString(R.string.error_needs_arm64, systemNameOf(failure.system))
            is RomResolution.Failure.Encrypted -> getString(R.string.error_three_ds_encrypted)
            is RomResolution.Failure.NeedsGles3 ->
                getString(R.string.error_needs_gles3, systemNameOf(failure.system))
            is RomResolution.Failure.NeedsVulkan ->
                getString(R.string.error_needs_vulkan, systemNameOf(failure.system))
            is RomResolution.Failure.NeedsVulkanOrGles32 ->
                getString(R.string.error_needs_vulkan_or_gles32, systemNameOf(failure.system))
            is RomResolution.Failure.Ps2Bios -> ps2BiosMessage(failure)
            is RomResolution.Failure.CoreFilesFailed -> coreFilesMessage(failure)
        }

    private fun systemNameOf(system: String): String {
        val name = SYSTEM_NAMES[system]
        if (name == null) {
            return system
        }
        return getString(name)
    }

    private fun coreFilesMessage(failure: RomResolution.Failure.CoreFilesFailed): String {
        val system = systemNameOf(failure.system)
        return when (failure.reason) {
            AssetsFailure.NoSpace -> getString(R.string.error_core_files_no_space, system)
            AssetsFailure.Rejected -> getString(R.string.error_core_files_rejected, system)
            AssetsFailure.Io -> getString(R.string.error_core_files_io, system)
        }
    }

    private fun canInstall(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || packageManager.canRequestPackageInstalls()

    private fun openInstallSettings() {
        val target = Uri.parse("package:$packageName")
        startActivity(Intent(AndroidSettings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, target))
    }

    private fun openInstaller() {
        if (!canInstall()) {
            updates.send(UpdateEvent.InstallBlocked)
            return
        }
        // shortcut: Android 6 installer may reject content URIs, upgrade if a player on API 23 reports it
        val uri = sharedFileUri(this, updates.apk)
        val intent =
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Log.w(LOG_TAG, "No installer for the update", e)
        }
        updates.send(UpdateEvent.InstallerOpened)
    }
}
