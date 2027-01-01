package dev.neolao.omniretro.settings

import android.content.Context
import android.hardware.input.InputManager
import android.view.KeyEvent
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.neolao.omniretro.R
import dev.neolao.omniretro.gamepad.choosesDevice
import dev.neolao.omniretro.gamepad.isDirection
import dev.neolao.omniretro.gamepad.padNameOf
import dev.neolao.omniretro.touch.hasButtons
import dev.neolao.omniretro.touch.isGamepad
import dev.neolao.omniretro.touch.isVolumeKey
import dev.neolao.omniretro.touch.padsInOrder
import dev.neolao.omniretro.ui.AppButton
import dev.neolao.omniretro.ui.ButtonKind
import dev.neolao.omniretro.ui.ListRow
import dev.neolao.omniretro.ui.SettingsGroup

/** The device used as the gamepad, and the dialog to choose another one; [onChoose] gets its name, null for automatic. */
@Composable
internal fun PadChoiceGroup(
    chosenPad: String?,
    onChoose: (String?) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    SettingsGroup(stringResource(R.string.gamepad_used)) {
        ListRow(
            label = chosenPad ?: stringResource(R.string.gamepad_automatic),
            showChevron = true,
            onClick = { open = true },
        )
    }
    if (open) {
        PadChoiceDialog(
            chosenPad = chosenPad,
            onChoose = {
                onChoose(it)
                open = false
            },
            onDismiss = { open = false },
        )
    }
}

/**
 * The devices with buttons, gamepads first, whatever Android says they are: the player picks one in the list or presses
 * one of its buttons.
 */
@Composable
private fun PadChoiceDialog(
    chosenPad: String?,
    onChoose: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val connected = remember { devicesWithButtons(context, chosenPad) }
    val choices = (listOf(null, chosenPad) + connected).distinct()
    val focus = remember { FocusRequester() }
    val currentFocus = remember { FocusRequester() }
    var moved by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.gamepad_used)) },
        text = {
            Column(
                Modifier
                    .focusRequester(focus)
                    .onPreviewKeyEvent { event ->
                        val key = event.nativeKeyEvent
                        if (isDirection(key.keyCode) && key.action == KeyEvent.ACTION_DOWN && !moved) {
                            moved = true
                            currentFocus.requestFocus()
                            return@onPreviewKeyEvent true
                        }
                        val device = pressedDevice(key, moved)
                        if (device != null) {
                            onChoose(device)
                        }
                        device != null
                    }.focusable()
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(stringResource(R.string.gamepad_used_hint), Modifier.padding(bottom = 8.dp))
                for (name in choices) {
                    PadChoice(
                        name = name,
                        connected = name == null || name in connected,
                        selected = name == chosenPad,
                        onClick = { onChoose(name) },
                        currentFocus = currentFocus,
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            AppButton(ButtonKind.Text, onClick = onDismiss) { Text(stringResource(R.string.settings_cancel)) }
        },
    )
}

/** One line of the list: the device [name], or automatic when it is null. [currentFocus] leads to the line in force. */
@Composable
private fun PadChoice(
    name: String?,
    connected: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    currentFocus: FocusRequester,
) {
    var modifier: Modifier = Modifier
    if (selected) {
        modifier = Modifier.focusRequester(currentFocus)
    }
    var description: String? = null
    if (!connected) {
        description = stringResource(R.string.gamepad_not_connected)
    }
    Choice(name ?: stringResource(R.string.gamepad_automatic), selected, onClick, modifier, description)
}

/** The name of the device a fresh press of [key] chooses, null when the key does something else. */
private fun pressedDevice(
    key: KeyEvent,
    moved: Boolean,
): String? {
    if (key.action != KeyEvent.ACTION_DOWN || key.repeatCount > 0 || isVolumeKey(key.keyCode)) {
        return null
    }
    if (!choosesDevice(key.keyCode, moved)) {
        return null
    }
    return padNameOf(key.device?.name)
}

private fun devicesWithButtons(
    context: Context,
    chosenPad: String?,
): List<String> {
    val manager = context.getSystemService(InputManager::class.java)
    val devices =
        manager.inputDeviceIds
            .toList()
            .mapNotNull { manager.getInputDevice(it) }
            .filter { !it.isVirtual && hasButtons(it.sources) }
            .sortedBy { !isGamepad(it.sources) }
    return padsInOrder(devices.mapNotNull { padNameOf(it.name) }.distinct(), chosenPad)
}
