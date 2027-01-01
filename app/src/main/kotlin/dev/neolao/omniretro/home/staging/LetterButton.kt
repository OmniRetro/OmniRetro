package dev.neolao.omniretro.home.staging

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.neolao.omniretro.R
import dev.neolao.omniretro.library.Game
import dev.neolao.omniretro.library.GameGroup
import dev.neolao.omniretro.ui.AppButton
import dev.neolao.omniretro.ui.ButtonKind
import dev.neolao.omniretro.ui.FOCUS_RING_ROOM
import dev.neolao.omniretro.ui.startFocus

/** The letter of [chosen], which opens the letters [games] are filed under; [onJump] gets the place of the first game of the picked one. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LetterButton(
    group: GameGroup,
    games: List<Game>,
    chosen: Game,
    onJump: (Int) -> Unit,
    /** The button in the look of the staging: its letter, what a press does and the modifier it takes. */
    button: @Composable (String, () -> Unit, Modifier) -> Unit,
) {
    val places = remember(games) { initialsOf(games) }
    // The games played last are in the order of their dates.
    if (group == GameGroup.Recent || places.size < 2) {
        return
    }
    val current = initialOf(chosen.title)
    val label = stringResource(R.string.library_go_to_letter)
    var open by remember { mutableStateOf(false) }
    button(current, { open = true }, Modifier.semantics { contentDescription = "$label, $current" })
    if (!open) {
        return
    }
    AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(label) },
        text = {
            FlowRow(
                Modifier.verticalScroll(rememberScrollState()).padding(FOCUS_RING_ROOM),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                for ((letter, place) in places) {
                    var kind = ButtonKind.Secondary
                    if (letter == current) {
                        kind = ButtonKind.Primary
                    }
                    AppButton(
                        kind,
                        onClick = {
                            open = false
                            onJump(place)
                        },
                        Modifier.startFocus(enabled = letter == current),
                    ) { Text(letter) }
                }
            }
        },
        confirmButton = {
            AppButton(ButtonKind.Text, { open = false }) { Text(stringResource(R.string.settings_cancel)) }
        },
    )
}
