package dev.neolao.omniretro.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.neolao.omniretro.R
import dev.neolao.omniretro.library.Game
import dev.neolao.omniretro.library.GameGroup
import dev.neolao.omniretro.library.GameRecords
import dev.neolao.omniretro.library.LibraryState
import dev.neolao.omniretro.library.gamesOf
import dev.neolao.omniretro.library.groupCounts
import dev.neolao.omniretro.ui.AppButton
import dev.neolao.omniretro.ui.ButtonKind
import dev.neolao.omniretro.ui.ListRow
import dev.neolao.omniretro.ui.ScreenHeader
import dev.neolao.omniretro.ui.focusEntersAt
import dev.neolao.omniretro.ui.readingWidth
import dev.neolao.omniretro.ui.startFocus
import dev.neolao.omniretro.ui.systemName

private val LIST_PADDING = PaddingValues(horizontal = 16.dp, vertical = 8.dp)

/** Why the library shows no game, and the way to the settings; nothing while there is one, or while it may still come. */
@Composable
internal fun EmptyLibrary(
    state: LibraryState,
    settings: SettingsAccess,
) {
    if (state.games.isNotEmpty() || !state.showEmptyState) {
        return
    }
    var text = R.string.library_no_folder
    if (state.hasFolders) {
        text = R.string.library_no_game
    }
    Column(Modifier.padding(16.dp).startFocus()) {
        Text(stringResource(text), Modifier.padding(bottom = 16.dp))
        AppButton(ButtonKind.Primary, settings.onOpen) {
            Text(stringResource(R.string.library_open_settings))
        }
    }
}

@Composable
internal fun ScanProgress(state: LibraryState) {
    AnimatedVisibility(state.scanning) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text(
                stringResource(R.string.library_scanning, state.found),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 4.dp))
        }
    }
}

/** The name of [group] in the language of the app. */
@Composable
fun groupName(group: GameGroup): String =
    when (group) {
        GameGroup.Recent -> stringResource(R.string.library_recent)
        GameGroup.Favorites -> stringResource(R.string.library_favorites)
        is GameGroup.OfSystem -> systemName(group.system)
    }

/** The Classic look of the library: the groups of games with their counts; a chosen one shows its games instead. */
@Composable
fun ClassicGroups(
    state: LibraryState,
    records: GameRecords,
    group: GameGroup?,
    /** The group whose games were left last, null once its row took the focus back or on a first visit. */
    returnTo: GameGroup?,
    /** Kept by the caller while the games of a group are shown: Back finds the list where it was. */
    listState: LazyListState,
    ui: GameUi,
    settings: SettingsAccess,
    onGroupChange: (GameGroup?) -> Unit,
    onReturnHandled: () -> Unit,
) {
    val games = state.games
    val listFocus = remember { FocusRequester() }
    if (group != null) {
        val ofGroup = remember(games, records, group) { gamesOf(group, games, records) }
        Column(Modifier.fillMaxSize().focusEntersAt { listFocus }) {
            ScreenHeader(groupName(group), onBack = { onGroupChange(null) }) { SettingsButton(settings) }
            GameList(ofGroup, ui, Modifier.weight(1f).focusRequester(listFocus).startFocus())
        }
        return
    }
    val counts = remember(games, records) { groupCounts(games, records).toList() }
    var enterAt = FocusRequester.Default
    if (counts.isNotEmpty()) {
        enterAt = listFocus
    }
    Column(Modifier.fillMaxSize().focusEntersAt { enterAt }) {
        ScreenHeader(stringResource(R.string.library_tab_systems)) { SettingsButton(settings) }
        ScanProgress(state)
        if (counts.isEmpty()) {
            EmptyLibrary(state, settings)
            return@Column
        }
        // Back from the games of a group, the focus returns once to the row that opened them.
        val returnRow = remember { returnTo }
        var returning by remember { mutableStateOf(returnRow != null) }
        LazyColumn(
            Modifier
                .readingWidth()
                .weight(1f)
                .focusRequester(listFocus)
                .startFocus(enabled = returnRow == null),
            state = listState,
            contentPadding = LIST_PADDING,
        ) {
            items(counts, key = { (entry) -> entry.id }) { (entry, count) ->
                ListRow(
                    groupName(entry),
                    modifier =
                        Modifier
                            .startFocus(enabled = returning && entry == returnRow)
                            .onFocusChanged { focus ->
                                if (returning && focus.hasFocus) {
                                    onReturnHandled()
                                }
                                returning = returning && !focus.hasFocus
                            },
                    onClick = { onGroupChange(entry) },
                    trailing = count.toString(),
                    showChevron = true,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

@Composable
private fun GameList(
    games: List<Game>,
    ui: GameUi,
    modifier: Modifier,
) {
    LazyColumn(modifier.readingWidth(), contentPadding = LIST_PADDING) {
        items(games, key = { "${it.folderId}/${it.path}" }) { game -> GameRow(game, ui) }
    }
}
