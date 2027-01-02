package dev.neolao.omniretro.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.neolao.omniretro.cover.CoverSearch
import dev.neolao.omniretro.cover.FetchedImages
import dev.neolao.omniretro.cover.GameMedia
import dev.neolao.omniretro.cover.KeptImages
import dev.neolao.omniretro.cover.MissingCovers
import dev.neolao.omniretro.home.bedroom.BedroomGroups
import dev.neolao.omniretro.home.bedroom.rememberBedroomStyle
import dev.neolao.omniretro.home.grid.GridGroups
import dev.neolao.omniretro.home.grid.gridDressingOf
import dev.neolao.omniretro.home.magazine.MagazineGroups
import dev.neolao.omniretro.home.magazine.rememberMagazineStyle
import dev.neolao.omniretro.home.selection.SelectionGroups
import dev.neolao.omniretro.home.selection.rememberSelectionStyle
import dev.neolao.omniretro.library.ArcadeGame
import dev.neolao.omniretro.library.Game
import dev.neolao.omniretro.library.GameGroup
import dev.neolao.omniretro.library.GameRecords
import dev.neolao.omniretro.library.LibraryState
import dev.neolao.omniretro.library.groupOf
import dev.neolao.omniretro.library.key
import dev.neolao.omniretro.rom.THREE_DS_SYSTEM
import dev.neolao.omniretro.settings.Appearance
import dev.neolao.omniretro.settings.Settings
import dev.neolao.omniretro.settings.SettingsScreen
import dev.neolao.omniretro.settings.rememberIsSystemPickerAvailable
import dev.neolao.omniretro.settings.settingsIconOf
import dev.neolao.omniretro.sync.SaveSync
import dev.neolao.omniretro.theme.Staging
import dev.neolao.omniretro.ui.rememberIsTelevision
import dev.neolao.omniretro.update.UpdateState
import kotlinx.coroutines.flow.Flow

/** [action] when it [isOffered], else null: an entry without action is not shown. */
private fun offered(
    isOffered: Boolean,
    action: () -> Unit,
): (() -> Unit)? {
    if (isOffered) {
        return action
    }
    return null
}

/** The games in their groups, and the settings, which START opens and closes. Back leaves the settings, then the games of a group, then the app. */
@Composable
fun LibraryScreen(
    state: LibraryState,
    records: GameRecords,
    message: String?,
    missing: MissingCovers,
    onOpenRom: () -> Unit,
    onLaunch: (Game) -> Unit,
    canDiagnose: (Game) -> Boolean,
    onDiagnose: (Game) -> Unit,
    onToggleFavorite: (Game) -> Unit,
    onAddToHome: (Game) -> Unit,
    states: GameStatesSource,
    covers: KeptImages,
    fetchedImages: FetchedImages,
    coverSearch: CoverSearch,
    backups: GameBackupsSource,
    addOns: AddOnsSource,
    arcadeGameOf: (Game) -> ArcadeGame?,
    companions: CompanionsSource,
    saveFolderVersion: Int,
    onChooseSaveFolder: () -> Unit,
    appearance: Appearance,
    /** Called once the settings hold another appearance. */
    onAppearanceChange: () -> Unit,
    updateState: UpdateState,
    /** Null in a build that never looks for updates. */
    onCheckUpdates: (() -> Unit)?,
    /** START pressed while nothing on the screen had focus (right after launch), which the screen never sees. */
    unfocusedStart: Flow<Unit>,
    saveSync: SaveSync?,
) {
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var groupId by rememberSaveable { mutableStateOf<String?>(null) }
    var groupReturnId by rememberSaveable { mutableStateOf<String?>(null) }
    val groupsList = rememberLazyListState()
    // Up here because the settings and the page of a game take the place of the groups.
    val shelves = rememberSaveableStateHolder()
    // The one place the games of a group are left, by the header's Back or the system Back.
    val leaveGroup = {
        groupReturnId = groupId
        groupId = null
    }
    val settings = Settings(LocalContext.current)
    // Read again when the settings close: they may have switched the covers.
    val download = remember(settingsOpen) { settings.downloadCovers }
    val fetchImage =
        remember(settingsOpen) {
            if (settings.automaticScreenScraperAccess() == null) {
                null
            } else {
                fetchedImages::request
            }
        }
    val canSearchCover = remember(settingsOpen) { settings.searchScreenScraperAccess() != null }
    val television = rememberIsTelevision()
    val pickerAvailable = rememberIsSystemPickerAvailable()
    var openRom: (() -> Unit)? = null
    if (pickerAvailable) {
        openRom = onOpenRom
    }
    var openedMenu by remember { mutableStateOf<OpenedMenu?>(null) }
    var statesGame by remember { mutableStateOf<Game?>(null) }
    var backupsGame by remember { mutableStateOf<Game?>(null) }
    var addOnsKey by rememberSaveable { mutableStateOf<String?>(null) }
    var pageKey by rememberSaveable { mutableStateOf<String?>(null) }
    var pageRow by rememberSaveable { mutableStateOf(GamePageRow.Play) }
    val pageScroll = rememberSaveable(pageKey, saver = ScrollState.Saver) { ScrollState(0) }
    var coverSearchGame by remember { mutableStateOf<Game?>(null) }
    val configShare = rememberConfigShare(state.games)
    val coverPicker = rememberCoverPicker(covers)
    val customCovers by covers.byGame.collectAsState()
    val fetched =
        GameMedia.entries.associateWith {
            fetchedImages
                .kept(it)
                .byGame
                .collectAsState()
                .value
        }
    val ui =
        GameUi(
            records.favorites,
            download,
            missing,
            customCovers,
            fetched,
            fetchImage,
            onLaunch,
            onToggleFavorite,
        ) { game, opener ->
            openedMenu = OpenedMenu(game, opener)
        }
    val openedStates = statesGame
    if (openedStates != null) {
        SaveStatesScreen(openedStates, states, saveFolderVersion, onChooseSaveFolder) { statesGame = null }
        return
    }
    val openedCoverSearch = coverSearchGame
    if (openedCoverSearch != null) {
        CoverSearchScreen(openedCoverSearch, coverSearch, covers) { coverSearchGame = null }
        return
    }
    val openedBackups = backupsGame
    if (openedBackups != null) {
        SaveBackupsScreen(openedBackups, backups, saveFolderVersion, onChooseSaveFolder) { backupsGame = null }
        return
    }
    val openedAddOns = state.games.firstOrNull { it.key.text == addOnsKey }
    if (openedAddOns != null) {
        AddOnsScreen(openedAddOns, addOns) { addOnsKey = null }
        return
    }
    val canPin = canPinShortcut(LocalContext.current) && !television
    val addToHomeOf = { game: Game -> offered(canPin) { onAddToHome(game) } }
    val pageGame = state.games.firstOrNull { it.key.text == pageKey }
    if (pageGame != null) {
        val playedHere = remember(pageGame) { canDiagnose(pageGame) }
        val hasAddOns = playedHere && pickerAvailable && pageGame.system == THREE_DS_SYSTEM
        val actions =
            GamePageActions(
                onPlay = { onLaunch(pageGame) },
                onToggleFavorite = { onToggleFavorite(pageGame) },
                onSaveStates = { statesGame = pageGame },
                onRestoreSave = { backupsGame = pageGame },
                onExportConfig = offered(pickerAvailable) { configShare.export(pageGame) },
                onImportConfig = offered(pickerAvailable) { configShare.import(pageGame) },
                onSearchCover = offered(canSearchCover) { coverSearchGame = pageGame },
                onChooseCover = offered(pickerAvailable) { coverPicker.choose(pageGame) },
                onRemoveCover = offered(customCovers[pageGame.key] != null) { coverPicker.remove(pageGame) },
                onAddOns = offered(hasAddOns) { addOnsKey = pageGame.key.text },
                onDiagnose = offered(playedHere) { onDiagnose(pageGame) },
                onAddToHome = addToHomeOf(pageGame),
                onBack = { pageKey = null },
            )
        val facts =
            GamePageFacts(
                lastPlayed = records.launchedAt[pageGame.key],
                playedHere = playedHere,
                importCount = configShare.importCount,
                arcadeGameOf = arcadeGameOf,
                companions = companions,
            )
        GamePage(pageGame, ui, facts, actions, message, pageScroll, pageRow) { pageRow = it }
        return
    }
    // The grid has a choice of its own; the group of another theme waits for its return.
    val inGroup = groupId != null && appearance.theme?.staging != Staging.Grid
    BackHandler(enabled = settingsOpen || inGroup) {
        if (settingsOpen) {
            settingsOpen = false
        } else {
            leaveGroup()
        }
    }
    openedMenu?.let { menu ->
        val game = menu.game
        // Null until it is known: an entry added to an open menu would push the last one off the screen.
        val hasNewerCompanion by produceState<Boolean?>(null, menu) {
            value = canDiagnose(game) && companions.hasNewer(game)
        }
        val actions =
            GameMenuActions(
                onPlay = { onLaunch(game) },
                onToggleFavorite = { onToggleFavorite(game) },
                onSaveStates = { statesGame = game },
                onAddToHome = addToHomeOf(game),
                onOpenPage = {
                    pageRow = GamePageRow.Play
                    pageKey = game.key.text
                },
                onUpdateCompanion = offered(hasNewerCompanion == true) { companions.startInstall(game) },
                onDismiss = { openedMenu = null },
            )
        if (hasNewerCompanion != null) {
            GameMenu(game, ui.isFavorite(game), menu.opener, actions)
        }
    }
    LaunchedEffect(unfocusedStart) {
        unfocusedStart.collect { settingsOpen = !settingsOpen }
    }
    val settingsIcon = remember(appearance) { settingsIconOf(appearance) }
    val settingsAccess = SettingsAccess(settingsIcon) { settingsOpen = true }
    // The room of a theme is drawn behind the bars of the system, and keeps its controls clear of them.
    var insets = WindowInsets.safeDrawing
    if (appearance.theme != null && !settingsOpen) {
        insets = WindowInsets(0)
    }
    Scaffold(
        modifier =
            Modifier.onPreviewKeyEvent { event ->
                val isStart = switchesSettings(event.key.nativeKeyCode)
                if (isStart && event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) {
                    settingsOpen = !settingsOpen
                }
                // Its other events stay here too: left alone, Android turns START into a press of OK.
                isStart
            },
        contentWindowInsets = insets,
    ) { padding ->
        Column(Modifier.padding(padding)) {
            if (message != null) {
                Text(
                    message,
                    Modifier
                        .windowInsetsPadding(
                            WindowInsets.safeDrawing.only(
                                WindowInsetsSides.Horizontal + WindowInsetsSides.Top,
                            ),
                        ).padding(horizontal = 16.dp),
                )
            }
            if (settingsOpen) {
                SettingsScreen(
                    onBack = { settingsOpen = false },
                    appearance,
                    onAppearanceChange,
                    openRom,
                    updateState,
                    onCheckUpdates,
                    saveSync,
                )
                return@Column
            }
            val onGroupChange = { next: GameGroup? ->
                if (next == null) {
                    leaveGroup()
                } else {
                    groupId = next.id
                }
            }
            val group = groupId?.let(::groupOf)
            val groupReturn = groupReturnId?.let(::groupOf)
            val theme = appearance.theme
            when (theme?.staging) {
                null ->
                    ClassicGroups(
                        state,
                        records,
                        group,
                        groupReturn,
                        groupsList,
                        ui,
                        settingsAccess,
                        onGroupChange,
                        onReturnHandled = { groupReturnId = null },
                    )
                Staging.Grid ->
                    GridGroups(
                        state,
                        records,
                        ui,
                        remember(appearance.dressing) { gridDressingOf(appearance.dressing) },
                        settingsAccess,
                        shelves,
                    )
                Staging.Bedroom ->
                    BedroomGroups(
                        state,
                        records,
                        group,
                        ui,
                        rememberBedroomStyle(theme, appearance.dressing),
                        settingsAccess,
                        shelves,
                        countStates = { states.countOf(it) },
                        onGroupChange,
                    )
                Staging.Magazine ->
                    MagazineGroups(
                        state,
                        records,
                        group,
                        ui,
                        rememberMagazineStyle(theme, appearance.dressing),
                        settingsAccess,
                        shelves,
                        onGroupChange,
                    )
                Staging.Selection ->
                    SelectionGroups(
                        state,
                        records,
                        group,
                        ui,
                        rememberSelectionStyle(theme, appearance.dressing),
                        settingsAccess,
                        shelves,
                        countStates = { states.countOf(it) },
                        onGroupChange,
                    )
            }
        }
    }
}
