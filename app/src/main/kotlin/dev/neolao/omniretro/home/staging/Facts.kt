package dev.neolao.omniretro.home.staging

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import dev.neolao.omniretro.R
import dev.neolao.omniretro.home.EmptyLibrary
import dev.neolao.omniretro.home.ScanProgress
import dev.neolao.omniretro.home.SettingsAccess
import dev.neolao.omniretro.home.SettingsButton
import dev.neolao.omniretro.home.groupName
import dev.neolao.omniretro.home.playedText
import dev.neolao.omniretro.library.Game
import dev.neolao.omniretro.library.GameGroup
import dev.neolao.omniretro.library.GameRecords
import dev.neolao.omniretro.library.LibraryState
import dev.neolao.omniretro.library.key
import dev.neolao.omniretro.ui.ScreenHeader
import dev.neolao.omniretro.ui.startFocus
import dev.neolao.omniretro.ui.systemName
import kotlinx.coroutines.delay

// Changing game quickly does not read the save folder for each one passed.
private const val COUNT_DELAY_MILLIS = 300L

/** What is known of the chosen [game]: when it was played last, or its console among games of several, and how many save states it has. */
@Composable
fun factsOf(
    game: Game,
    group: GameGroup,
    records: GameRecords,
    countStates: suspend (Game) -> Int,
): List<String> {
    val stateCount by produceState(0, game) {
        value = 0
        delay(COUNT_DELAY_MILLIS)
        value = countStates(game)
    }
    var about = lastPlayedText(records.launchedAt[game.key])
    if (group !is GameGroup.OfSystem) {
        about = systemName(game.system)
    }
    if (stateCount == 0) {
        return listOf(about)
    }
    return listOf(about, pluralStringResource(R.plurals.library_state_count, stateCount, stateCount))
}

@Composable
private fun lastPlayedText(time: Long?): String {
    if (time == null) {
        return stringResource(R.string.library_never_played)
    }
    return playedText(time)
}

/** What a staging shows of a library without a game. */
@Composable
fun EmptyStage(
    state: LibraryState,
    settings: SettingsAccess,
) {
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        ScreenHeader(stringResource(R.string.library_tab_systems)) { SettingsButton(settings) }
        ScanProgress(state)
        EmptyLibrary(state, settings)
    }
}

/** What a staging shows of a [group] whose last game has gone. */
@Composable
fun EmptyGroup(
    group: GameGroup,
    settings: SettingsAccess,
    onBack: () -> Unit,
) {
    ScreenHeader(groupName(group), Modifier.safeDrawingPadding().startFocus(), onBack = onBack) {
        SettingsButton(settings)
    }
}
