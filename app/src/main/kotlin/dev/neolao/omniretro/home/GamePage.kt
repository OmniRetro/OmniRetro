package dev.neolao.omniretro.home

import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.neolao.omniretro.R
import dev.neolao.omniretro.cover.coverUrl
import dev.neolao.omniretro.library.ArcadeGame
import dev.neolao.omniretro.library.Game
import dev.neolao.omniretro.options.OptionSource
import dev.neolao.omniretro.settings.ChoiceRow
import dev.neolao.omniretro.settings.GameCoreOptionRows
import dev.neolao.omniretro.settings.GameDisplayRows
import dev.neolao.omniretro.settings.GameOptionsActions
import dev.neolao.omniretro.settings.GamePlayRows
import dev.neolao.omniretro.settings.GameSettings
import dev.neolao.omniretro.settings.profileOptionLabel
import dev.neolao.omniretro.settings.rememberGameSettings
import dev.neolao.omniretro.ui.AppButton
import dev.neolao.omniretro.ui.BackButton
import dev.neolao.omniretro.ui.ButtonKind
import dev.neolao.omniretro.ui.COVER_RATIO
import dev.neolao.omniretro.ui.GameCover
import dev.neolao.omniretro.ui.GroupNote
import dev.neolao.omniretro.ui.ListRow
import dev.neolao.omniretro.ui.ScreenHeader
import dev.neolao.omniretro.ui.SettingsGroup
import dev.neolao.omniretro.ui.StatusKind
import dev.neolao.omniretro.ui.StatusLine
import dev.neolao.omniretro.ui.WIDE_WINDOW_DP
import dev.neolao.omniretro.ui.readingWidth
import dev.neolao.omniretro.ui.startFocus
import dev.neolao.omniretro.ui.systemName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val COVER_WIDTH = 132.dp
private val COMPACT_COVER_WIDTH = 96.dp
private val SIDE_WIDTH = 304.dp
private const val NARROW_WINDOW_DP = 400

/** The companion beside a game; [name] and [author] are empty when it does not say them, and it is not [isReadable] when its description is damaged. */
data class CompanionCard(
    val name: String,
    val author: String,
    val isReadable: Boolean,
)

/** What the page of a game can be left by: the focus comes back to it. */
enum class GamePageRow { Play, Display, Options, SaveStates, RestoreSave, SearchCover, AddOns }

/** What the page of a game can do; a null action is not offered on this device or for this game, and its row is not shown. */
class GamePageActions(
    val onPlay: () -> Unit,
    val onToggleFavorite: () -> Unit,
    val onSaveStates: () -> Unit,
    val onRestoreSave: () -> Unit,
    val onExportConfig: (() -> Unit)?,
    val onImportConfig: (() -> Unit)?,
    val onSearchCover: (() -> Unit)?,
    val onChooseCover: (() -> Unit)?,
    /** Null when no custom cover is set. */
    val onRemoveCover: (() -> Unit)?,
    val onAddOns: (() -> Unit)?,
    val onDiagnose: (() -> Unit)?,
    val onAddToHome: (() -> Unit)?,
    val onBack: () -> Unit,
)

/** What the page of a game reads about it: [lastPlayed] in milliseconds since 1970, null when not known; not [playedHere] when another emulator app opens it; a new [importCount] reads the settings again. */
class GamePageFacts(
    val lastPlayed: Long?,
    val playedHere: Boolean,
    val importCount: Int,
    val arcadeGameOf: (Game) -> ArcadeGame?,
    /** Null without a companion; blocking. */
    val companionOf: (Game) -> CompanionCard?,
)

/**
 * Everything about one [game]: what it is, its settings, its saves, its companion and the actions on it. A game played
 * in another emulator app has no settings nor companion here. [returnRow] is the row the page was left by, which takes the focus.
 */
@Composable
fun GamePage(
    game: Game,
    ui: GameUi,
    facts: GamePageFacts,
    actions: GamePageActions,
    message: String?,
    scroll: ScrollState,
    returnRow: GamePageRow,
    onLeave: (GamePageRow) -> Unit,
) {
    var section by rememberSaveable { mutableStateOf<GamePageRow?>(null) }
    var resumes by remember { mutableIntStateOf(0) }
    // The pause menu of the game changes the same settings.
    LifecycleResumeEffect(game) {
        resumes++
        onPauseOrDispose { }
    }
    val settings = rememberGameSettings(game, resumes to facts.importCount, facts.arcadeGameOf)
    val window = LocalConfiguration.current
    val landscape = window.screenWidthDp > window.screenHeightDp
    val options = settings.actions(landscape)
    if (options != null && section == GamePageRow.Display) {
        DisplayPage(game, options, settings, onBack = { section = null })
        return
    }
    if (options != null && section == GamePageRow.Options) {
        OptionsPage(game, options, settings, onBack = { section = null })
        return
    }
    BackHandler(onBack = actions.onBack)
    val open = { row: GamePageRow, action: () -> Unit ->
        onLeave(row)
        action()
    }
    val play = { open(GamePageRow.Play, actions.onPlay) }
    val groups: @Composable ColumnScope.() -> Unit = {
        if (facts.playedHere) {
            SettingsRows(settings, options, returnRow, onOpen = { row -> open(row) { section = row } })
        }
        SavesRows(actions, returnRow, open)
        if (facts.playedHere) {
            CompanionRows(game, facts.companionOf)
        }
        CoverRows(actions, returnRow, open)
        ToolRows(actions)
    }
    val sideBySide = landscape && window.screenWidthDp >= WIDE_WINDOW_DP
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        if (sideBySide) {
            Row {
                Column(Modifier.width(SIDE_WIDTH).fillMaxHeight().verticalScroll(rememberScrollState())) {
                    GameHeader(game, ui, facts, actions, play, message, returnRow, compact = true)
                }
                Column(Modifier.weight(1f).verticalScroll(scroll).padding(bottom = 16.dp), content = groups)
            }
        } else {
            Column(Modifier.verticalScroll(scroll).readingWidth().padding(bottom = 16.dp)) {
                GameHeader(
                    game,
                    ui,
                    facts,
                    actions,
                    play,
                    message,
                    returnRow,
                    compact =
                        window.screenWidthDp < NARROW_WINDOW_DP,
                )
                groups()
            }
        }
    }
}

/** [compact] is for the side column of a landscape phone and for a narrow phone: a smaller cover, and the details under it, keep Play on the screen. */
@Composable
private fun GameHeader(
    game: Game,
    ui: GameUi,
    facts: GamePageFacts,
    actions: GamePageActions,
    onPlay: () -> Unit,
    message: String?,
    returnRow: GamePageRow,
    compact: Boolean,
) {
    var coverWidth = COVER_WIDTH
    if (compact) {
        coverWidth = COMPACT_COVER_WIDTH
    }
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BackButton(actions.onBack)
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            GameCover(
                game.title,
                game.coverUrl(),
                ui.download,
                ui.missing,
                MaterialTheme.shapes.medium,
                ui.keptCoverOf(game),
                ui.onMissingCoverOf(game),
                Modifier.width(coverWidth).aspectRatio(COVER_RATIO),
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    game.title,
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                )
                if (!compact) {
                    GameDetails(game, facts.lastPlayed)
                }
            }
        }
        if (compact) {
            Column { GameDetails(game, facts.lastPlayed) }
        }
        if (message != null) {
            Text(message)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            AppButton(
                ButtonKind.Primary,
                onPlay,
                Modifier.weight(1f).startFocus(enabled = returnRow == GamePageRow.Play),
            ) { Text(stringResource(R.string.game_menu_play)) }
            FavoriteStar(ui.isFavorite(game), actions.onToggleFavorite)
        }
    }
}

@Composable
private fun GameDetails(
    game: Game,
    lastPlayed: Long?,
) {
    Detail(systemName(game.system))
    if (lastPlayed != null) {
        Detail(stringResource(R.string.game_page_last_played, playedText(lastPlayed)))
    }
    Detail(game.fileName)
}

@Composable
private fun Detail(text: String) {
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
}

/** "Yesterday, 21:14" for a close day, else the date. */
@Composable
private fun playedText(time: Long): String =
    DateUtils
        .getRelativeDateTimeString(LocalContext.current, time, DateUtils.DAY_IN_MILLIS, 2 * DateUtils.DAY_IN_MILLIS, 0)
        .toString()

@Composable
private fun SettingsRows(
    settings: GameSettings,
    options: GameOptionsActions?,
    returnRow: GamePageRow,
    onOpen: (GamePageRow) -> Unit,
) {
    SettingsGroup(stringResource(R.string.game_page_settings)) {
        if (settings.isReachable == false) {
            StatusLine(StatusKind.Error, stringResource(R.string.config_folder_unreachable), Modifier.padding(8.dp))
        }
        if (options != null) {
            ListRow(
                stringResource(R.string.pause_display),
                onClick = { onOpen(GamePageRow.Display) },
                modifier = Modifier.startFocus(enabled = returnRow == GamePageRow.Display),
                supporting = ownSettingsText(options.display.ownCount()),
                showChevron = true,
            )
            ListRow(
                stringResource(R.string.pause_game_options),
                onClick = { onOpen(GamePageRow.Options) },
                modifier = Modifier.startFocus(enabled = returnRow == GamePageRow.Options),
                supporting = ownSettingsText(options.rows.count { it.source == OptionSource.Game }),
                showChevron = true,
            )
            TouchProfileRow(settings, landscape = false, R.string.game_page_touch_profile_portrait)
            TouchProfileRow(settings, landscape = true, R.string.game_page_touch_profile_landscape)
            GamePlayRows(options)
        }
    }
}

@Composable
private fun ownSettingsText(count: Int): String {
    if (count == 0) {
        return stringResource(R.string.game_page_like_console)
    }
    return pluralStringResource(R.plurals.game_page_own_settings, count, count)
}

@Composable
private fun TouchProfileRow(
    settings: GameSettings,
    landscape: Boolean,
    title: Int,
) {
    val profiles = settings.touchProfiles(landscape)
    val used = profiles.firstOrNull { it.checked }
    if (used == null) {
        return
    }
    ChoiceRow(
        title = stringResource(title),
        values = profiles,
        current = used,
        labelOf = { profileOptionLabel(it) },
        onPick = { settings.pickTouchProfile(landscape, it) },
        valueBelow = true,
    )
}

@Composable
private fun SavesRows(
    actions: GamePageActions,
    returnRow: GamePageRow,
    open: (GamePageRow, () -> Unit) -> Unit,
) {
    SettingsGroup(stringResource(R.string.game_page_saves)) {
        OpeningRow(R.string.game_menu_save_states, GamePageRow.SaveStates, returnRow, open, actions.onSaveStates)
        OpeningRow(R.string.game_menu_restore_save, GamePageRow.RestoreSave, returnRow, open, actions.onRestoreSave)
        actions.onAddOns?.let { OpeningRow(R.string.game_menu_add_ons, GamePageRow.AddOns, returnRow, open, it) }
    }
}

@Composable
private fun OpeningRow(
    label: Int,
    row: GamePageRow,
    returnRow: GamePageRow,
    open: (GamePageRow, () -> Unit) -> Unit,
    action: () -> Unit,
) {
    ListRow(
        stringResource(label),
        onClick = { open(row, action) },
        modifier = Modifier.startFocus(enabled = returnRow == row),
        showChevron = true,
    )
}

@Composable
private fun CompanionRows(
    game: Game,
    companionOf: (Game) -> CompanionCard?,
) {
    var companion by remember(game) { mutableStateOf<CompanionCard?>(null) }
    LaunchedEffect(game) { companion = withContext(Dispatchers.IO) { companionOf(game) } }
    val found = companion
    if (found == null) {
        return
    }
    SettingsGroup(stringResource(R.string.game_page_companion)) {
        if (!found.isReadable) {
            GroupNote(stringResource(R.string.game_page_companion_unreadable))
        } else {
            var author: String? = null
            if (found.author.isNotBlank()) {
                author = stringResource(R.string.game_page_companion_author, found.author)
            }
            ListRow(found.name.ifBlank { game.title }, onClick = null, supporting = author)
        }
    }
}

@Composable
private fun CoverRows(
    actions: GamePageActions,
    returnRow: GamePageRow,
    open: (GamePageRow, () -> Unit) -> Unit,
) {
    val rows = listOfNotNull(actions.onSearchCover, actions.onChooseCover, actions.onRemoveCover, actions.onAddToHome)
    if (rows.isEmpty()) {
        return
    }
    var title = R.string.game_page_cover_and_shortcut
    if (actions.onAddToHome == null) {
        title = R.string.game_page_cover
    }
    SettingsGroup(stringResource(title)) {
        actions.onSearchCover?.let {
            OpeningRow(
                R.string.cover_search_title,
                GamePageRow.SearchCover,
                returnRow,
                open,
                it,
            )
        }
        actions.onChooseCover?.let { chooseCover ->
            var label = R.string.game_menu_choose_cover
            if (actions.onRemoveCover != null) {
                label = R.string.game_menu_change_cover
            }
            ListRow(stringResource(label), onClick = chooseCover)
        }
        actions.onRemoveCover?.let { ListRow(stringResource(R.string.game_menu_remove_cover), onClick = it) }
        actions.onAddToHome?.let { ListRow(stringResource(R.string.game_menu_add_to_home), onClick = it) }
    }
}

@Composable
private fun ToolRows(actions: GamePageActions) {
    val rows = listOfNotNull(actions.onExportConfig, actions.onImportConfig, actions.onDiagnose)
    if (rows.isEmpty()) {
        return
    }
    SettingsGroup(stringResource(R.string.game_page_tools)) {
        actions.onExportConfig?.let { ListRow(stringResource(R.string.game_menu_export_config), onClick = it) }
        actions.onImportConfig?.let { ListRow(stringResource(R.string.game_menu_import_config), onClick = it) }
        actions.onDiagnose?.let { ListRow(stringResource(R.string.game_menu_diagnose), onClick = it) }
    }
}

@Composable
private fun DisplayPage(
    game: Game,
    options: GameOptionsActions,
    settings: GameSettings,
    onBack: () -> Unit,
) {
    GameSettingsPage(
        stringResource(R.string.pause_display),
        game,
        hasOwn = options.display.ownCount() > 0,
        onFollowConsole = settings::followConsoleDisplay,
        onBack = onBack,
    ) { GameDisplayRows(options) }
}

@Composable
private fun OptionsPage(
    game: Game,
    options: GameOptionsActions,
    settings: GameSettings,
    onBack: () -> Unit,
) {
    GameSettingsPage(
        stringResource(R.string.pause_game_options),
        game,
        hasOwn = options.rows.any { it.source == OptionSource.Game },
        onFollowConsole = settings::followConsoleOptions,
        onBack = onBack,
    ) {
        if (options.rows.isEmpty()) {
            GroupNote(stringResource(R.string.core_options_none))
        }
        GameCoreOptionRows(options.rows, options.onOption)
    }
}

/** The settings [title] of [game] in [rows]; when it [hasOwn] ones, a button gives them all back to the console once confirmed. */
@Composable
private fun GameSettingsPage(
    title: String,
    game: Game,
    hasOwn: Boolean,
    onFollowConsole: () -> Unit,
    onBack: () -> Unit,
    rows: @Composable ColumnScope.() -> Unit,
) {
    var confirming by remember { mutableStateOf(false) }
    BackHandler(onBack = onBack)
    Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState())) {
        Column(Modifier.readingWidth().padding(bottom = 16.dp)) {
            ScreenHeader(title, onBack = onBack)
            Column(Modifier.startFocus()) {
                SettingsGroup(game.title, content = rows)
                AppButton(
                    ButtonKind.Secondary,
                    onClick = { confirming = true },
                    Modifier.fillMaxWidth().padding(16.dp),
                    enabled = hasOwn,
                ) { Text(stringResource(R.string.game_page_follow_console)) }
            }
        }
    }
    if (confirming) {
        FollowConsoleDialog(
            onConfirm = {
                confirming = false
                onFollowConsole()
            },
            onDismiss = { confirming = false },
        )
    }
}

@Composable
private fun FollowConsoleDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.game_page_follow_console_title)) },
        text = { Text(stringResource(R.string.game_page_follow_console_message)) },
        confirmButton = {
            AppButton(ButtonKind.Text, onConfirm) { Text(stringResource(R.string.game_options_reset_confirm)) }
        },
        dismissButton = {
            AppButton(ButtonKind.Text, onDismiss) { Text(stringResource(R.string.settings_cancel)) }
        },
    )
}
