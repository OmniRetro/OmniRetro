package dev.neolao.omniretro.game

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.neolao.omniretro.R
import dev.neolao.omniretro.options.needsRestart
import dev.neolao.omniretro.settings.GameCoreOptionRows
import dev.neolao.omniretro.settings.GameDisplayRows
import dev.neolao.omniretro.settings.GameOptionsActions
import dev.neolao.omniretro.settings.GamePlayRows
import dev.neolao.omniretro.ui.AppButton
import dev.neolao.omniretro.ui.ButtonKind
import dev.neolao.omniretro.ui.GroupNote
import dev.neolao.omniretro.ui.GroupSubtitle
import dev.neolao.omniretro.ui.startFocus

/** The options of the running game only; [onReset] opens the reset confirmation and [onBack] leaves the screen. */
@Composable
fun GameOptionsScreen(
    actions: GameOptionsActions,
    onReset: () -> Unit,
    onBack: () -> Unit,
) {
    var restartNeeded by remember { mutableStateOf(false) }
    PausePage(stringResource(R.string.pause_game_options), onBack, contentModifier = Modifier.startFocus()) {
        if (actions.rows.isEmpty()) {
            GroupNote(stringResource(R.string.core_options_empty), Modifier.padding(4.dp))
        }
        GameCoreOptionRows(actions.rows) { option, value ->
            actions.onOption(option, value)
            restartNeeded = restartNeeded || option.needsRestart
        }
        if (!actions.saved) {
            Text(
                stringResource(R.string.config_unreachable_options),
                Modifier.padding(8.dp),
                color = MaterialTheme.colorScheme.error,
            )
        }
        if (restartNeeded) {
            Text(
                stringResource(R.string.core_option_restart_needed),
                Modifier.padding(8.dp),
                color = MaterialTheme.colorScheme.error,
            )
        }
        GamePlayRows(actions)
        GroupSubtitle(stringResource(R.string.game_options_display))
        GameDisplayRows(actions)
        AppButton(ButtonKind.Secondary, onReset, Modifier.padding(top = 12.dp)) {
            Text(stringResource(R.string.game_options_reset))
        }
    }
}
