package dev.neolao.omniretro.home.grid

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import dev.neolao.omniretro.home.GameUi
import dev.neolao.omniretro.home.ScanProgress
import dev.neolao.omniretro.home.SettingsAccess
import dev.neolao.omniretro.home.staging.EmptyStage
import dev.neolao.omniretro.home.staging.safeEdges
import dev.neolao.omniretro.library.GameGroup
import dev.neolao.omniretro.library.GameRecords
import dev.neolao.omniretro.library.LibraryState
import dev.neolao.omniretro.library.gamesOf
import dev.neolao.omniretro.library.groupCounts
import dev.neolao.omniretro.ui.FocusForKeys

// The key of what the stage itself keeps, beside those of the groups.
private const val STAGE = "grid"

/**
 * The games played last, the favorites and the consoles in a row, above the covers of the games of the chosen one.
 * Nothing moves, shines nor plays, so that it stays fast on a weak device.
 */
@Composable
fun GridGroups(
    state: LibraryState,
    records: GameRecords,
    ui: GameUi,
    dressing: GridDressing,
    settings: SettingsAccess,
    /** Keeps the group chosen and the game chosen in each one, also while another screen takes the place of this one. */
    choices: SaveableStateHolder,
) {
    val counts = remember(state.games, records) { groupCounts(state.games, records) }
    if (counts.isEmpty()) {
        EmptyStage(state, settings)
        return
    }
    choices.SaveableStateProvider(STAGE) {
        GridStage(state, records, counts, ui, dressing, settings, choices)
    }
}

@Composable
private fun GridStage(
    state: LibraryState,
    records: GameRecords,
    counts: Map<GameGroup, Int>,
    ui: GameUi,
    dressing: GridDressing,
    settings: SettingsAccess,
    choices: SaveableStateHolder,
) {
    val groups = remember(counts) { counts.keys.toList() }
    var chosenId by rememberSaveable { mutableStateOf<String?>(null) }
    val chosen = groups.firstOrNull { it.id == chosenId } ?: groups.first()
    LaunchedEffect(chosen) {
        // The chosen group is gone: it does not take the place of its successor if it comes back.
        if (chosenId != null) {
            chosenId = chosen.id
        }
    }
    val consolesFocus = remember { FocusRequester() }
    val gamesFocus = remember { FocusRequester() }
    // Where the focus of a gamepad was last, to give it back after another screen.
    var inGames by rememberSaveable { mutableStateOf(false) }
    FocusForKeys {
        if (inGames) {
            gamesFocus
        } else {
            consolesFocus
        }
    }
    val withKeys = LocalInputModeManager.current.inputMode == InputMode.Keyboard
    BackHandler(enabled = inGames && withKeys) { consolesFocus.requestFocus() }
    // Going through the consoles with a direction held does not read the games of each one passed.
    var passing by remember { mutableStateOf(false) }
    var shown by remember { mutableStateOf(chosen) }
    LaunchedEffect(chosen, passing) {
        if (!passing) {
            shown = chosen
        }
    }
    val edges = safeEdges()
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        ConsoleRow(
            groups,
            chosen,
            counts.getValue(chosen),
            Color(dressing.groundOf(chosen)),
            edges,
            settings,
            consolesFocus,
            onPassing = { passing = it },
            onFocus = {
                inGames = false
                chosenId = it.id
            },
            onPress = {
                if (it == chosen) {
                    gamesFocus.requestFocus()
                } else {
                    chosenId = it.id
                }
            },
        )
        ScanProgress(state)
        val games = remember(state.games, records, shown) { gamesOf(shown, state.games, records) }
        choices.SaveableStateProvider(shown.id) {
            GameGrid(
                shown,
                games,
                ui,
                Color(dressing.groundOf(shown)),
                edges,
                gamesFocus,
                consolesFocus,
                onFocus = { inGames = true },
                // From then on, a console found by the scan does not take its place.
                onChoose = { chosenId = shown.id },
                Modifier.weight(1f),
            )
        }
    }
}
