package dev.neolao.omniretro.settings

import android.content.Context
import android.hardware.input.InputManager
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.neolao.omniretro.R
import dev.neolao.omniretro.gamepad.AnalogTriggers
import dev.neolao.omniretro.gamepad.Assignment
import dev.neolao.omniretro.gamepad.InputTexts
import dev.neolao.omniretro.gamepad.PadMapping
import dev.neolao.omniretro.gamepad.Role
import dev.neolao.omniretro.gamepad.RowOpens
import dev.neolao.omniretro.gamepad.SwapCheck
import dev.neolao.omniretro.gamepad.canSwap
import dev.neolao.omniretro.gamepad.editedPad
import dev.neolao.omniretro.gamepad.inputName
import dev.neolao.omniretro.gamepad.keyCodeOf
import dev.neolao.omniretro.gamepad.onlyPicksPad
import dev.neolao.omniretro.gamepad.padNameOf
import dev.neolao.omniretro.gamepad.rowOpens
import dev.neolao.omniretro.touch.InputDeviceInfo
import dev.neolao.omniretro.touch.PadButton
import dev.neolao.omniretro.touch.PlayStationSymbol
import dev.neolao.omniretro.touch.buttonFaces
import dev.neolao.omniretro.touch.isPad
import dev.neolao.omniretro.touch.isPadKey
import dev.neolao.omniretro.touch.padsInOrder
import dev.neolao.omniretro.touch.symbolOrNull
import dev.neolao.omniretro.ui.AppButton
import dev.neolao.omniretro.ui.ButtonKind
import dev.neolao.omniretro.ui.GroupNote
import dev.neolao.omniretro.ui.ListRow
import dev.neolao.omniretro.ui.ScreenHeader
import dev.neolao.omniretro.ui.SettingsGroup
import dev.neolao.omniretro.ui.StatusKind
import dev.neolao.omniretro.ui.StatusLine
import dev.neolao.omniretro.ui.faceName
import dev.neolao.omniretro.ui.readingWidth
import dev.neolao.omniretro.ui.systemName

private sealed interface Step {
    data object Idle : Step

    data class Choose(
        val role: Role,
        val pad: String,
    ) : Step

    data class Capture(
        val role: Role,
        val pad: String,
        val held: Set<Int>,
    ) : Step

    data class Swap(
        val role: Role,
        val pad: String,
        val input: Int,
        val holder: Role,
    ) : Step

    data class Reset(
        val pad: String,
    ) : Step

    data class Chord(
        val pad: String,
        val held: Set<Int>,
    ) : Step
}

/**
 * The buttons of the gamepad being edited, each on a button the player presses: those of [system], or the general ones
 * every console follows when it is null, with the choice of the gamepad.
 */
@Composable
fun GamepadScreen(
    system: String?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val texts = remember(context) { inputTexts(context) }
    val settings = remember { Settings(context) }
    val store = remember(system) { mappingsOf(context, settings, system) }
    var chosenPad by remember { mutableStateOf(settings.chosenPad) }
    val connected = rememberConnectedPads(context, chosenPad)
    var lastPressed by remember { mutableStateOf<String?>(null) }
    val held = remember { mutableSetOf<Pair<String, Int>>() }
    val triggers = remember { AnalogTriggers() }
    var version by remember { mutableIntStateOf(0) }
    var step by remember { mutableStateOf<Step>(Step.Idle) }
    var confirmation by remember { mutableStateOf<String?>(null) }
    val pad = editedPad(lastPressed, connected)
    val mapping = remember(pad, version) { store.mapping(pad.orEmpty()) }
    val default = remember(pad) { store.default(pad.orEmpty()) }
    val storedPads = remember(version) { store.padNames() }
    val rootFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { rootFocus.requestFocus() }
    TriggerEffect(triggers) { name, edge ->
        val triggerPad = padNameOf(name)
        if (triggerPad != null && edge.pressed) {
            lastPressed = triggerPad
        }
    }

    Column(
        modifier
            .focusRequester(rootFocus)
            .onPreviewKeyEvent { event ->
                val key = event.nativeKeyEvent
                val keyPad = padNameOf(key.device?.name)
                if (keyPad == null || !isPadKey(key.keyCode, key.source, keyPad, chosenPad)) {
                    return@onPreviewKeyEvent false
                }
                trackKey(key, keyPad, held, triggers)
                if (key.action == KeyEvent.ACTION_DOWN) {
                    lastPressed = keyPad
                }
                onlyPicksPad(key.keyCode)
            }.focusable()
            .verticalScroll(rememberScrollState()),
    ) {
        Column(Modifier.readingWidth()) {
            ScreenHeader(gamepadTitle(system), onBack = onBack)
            if (system == null) {
                PadChoiceGroup(
                    chosenPad = chosenPad,
                    onChoose = { name ->
                        settings.chosenPad = name
                        chosenPad = name
                        lastPressed = null
                    },
                )
            }
            PadLine(pad)
            BindingNote(system, own = pad in storedPads)
            confirmation?.let {
                StatusLine(
                    StatusKind.Success,
                    it,
                    Modifier
                        .padding(
                            horizontal = 24.dp,
                            vertical = 4.dp,
                        ).semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            SettingsGroup(stringResource(R.string.gamepad_buttons)) {
                for ((role, input) in mapping.inputs) {
                    val label = roleLabel(context, system, role)
                    ListRow(
                        label = label,
                        symbol = roleSymbol(system, role),
                        trailing = inputText(input, texts),
                        enabled = pad != null,
                        onClick = {
                            if (pad != null) {
                                step = openStep(role, pad, held)
                            }
                        },
                    )
                }
                PauseChordRows(
                    mapping = mapping,
                    default = default,
                    texts = texts,
                    enabled = pad != null,
                    onEdit = { if (pad != null) step = Step.Chord(pad, heldOf(pad, held)) },
                    onReset = { defaultChord ->
                        if (pad != null) {
                            store.setPauseChord(pad, defaultChord)
                            version += 1
                        }
                    },
                )
                AppButton(
                    ButtonKind.Secondary,
                    onClick = { if (pad != null) step = Step.Reset(pad) },
                    modifier = Modifier.padding(8.dp),
                    enabled = pad in storedPads,
                ) { Text(resetLabel(system)) }
            }
            if (storedPads.isNotEmpty()) {
                SettingsGroup(stringResource(R.string.gamepad_configured)) {
                    for (name in storedPads) {
                        ListRow(
                            label = name,
                            trailing = stringResource(R.string.gamepad_reset),
                            onClick = { step = Step.Reset(name) },
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    val announce = { text: String -> confirmation = text }
    val close = { step = Step.Idle }
    when (val open = step) {
        Step.Idle -> Unit
        is Step.Choose ->
            ChooseDialog(
                label = roleLabel(context, system, open.role),
                hasInput = mapping.inputs[open.role] != null,
                onAssign = { step = Step.Capture(open.role, open.pad, heldOf(open.pad, held)) },
                onNone = {
                    store.clear(open.pad, open.role)
                    version += 1
                    announce(context.getString(R.string.gamepad_cleared, roleLabel(context, system, open.role)))
                    close()
                },
                onDismiss = close,
            )
        is Step.Capture ->
            PadCaptureDialog(
                label = roleLabel(context, system, open.role),
                pad = open.pad,
                chosenPad = chosenPad,
                held = open.held,
                onInput = { input ->
                    val outcome = store.assign(open.pad, open.role, input)
                    when (outcome) {
                        is Assignment.Taken -> step = Step.Swap(open.role, open.pad, input, outcome.role)
                        is Assignment.InChord -> {
                            announce(context.getString(R.string.gamepad_in_chord))
                            close()
                        }
                        is Assignment.Done -> {
                            version += 1
                            announce(
                                context.getString(
                                    R.string.gamepad_assigned,
                                    roleLabel(context, system, open.role),
                                    inputName(input, texts),
                                ),
                            )
                            close()
                        }
                    }
                },
                onCancel = close,
            )
        is Step.Swap ->
            SwapDialog(
                holder = roleLabel(context, system, open.holder),
                input = inputName(open.input, texts),
                check = canSwap(mapping, open.role, open.input),
                onSwap = {
                    store.swap(open.pad, open.role, open.input)
                    version += 1
                    announce(
                        context.getString(
                            R.string.gamepad_assigned,
                            roleLabel(context, system, open.role),
                            inputName(open.input, texts),
                        ),
                    )
                    close()
                },
                onDismiss = close,
            )
        is Step.Chord ->
            ChordCaptureDialog(
                pad = open.pad,
                chosenPad = chosenPad,
                held = open.held,
                mapping = mapping,
                texts = texts,
                roleLabel = { roleLabel(context, system, it) },
                onConfirm = { chord ->
                    store.setPauseChord(open.pad, chord)
                    version += 1
                    close()
                },
                onCancel = close,
            )
        is Step.Reset ->
            ConfirmDialog(
                text = resetQuestion(system, open.pad),
                confirmLabel = resetLabel(system),
                onConfirm = {
                    store.reset(open.pad)
                    version += 1
                    close()
                },
                onDismiss = close,
            )
    }
}

private fun mappingsOf(
    context: Context,
    settings: Settings,
    system: String?,
): PadMappings {
    val file = settingsFile(context.applicationContext)
    val general = generalPadMappings(file, settings)
    if (system == null) {
        return general
    }
    return consolePadMappings(file, general, system, settings.rewindEnabled)
}

@Composable
private fun gamepadTitle(system: String?): String {
    if (system == null) {
        return stringResource(R.string.settings_gamepad)
    }
    return stringResource(R.string.gamepad_title, systemName(system))
}

@Composable
private fun resetLabel(system: String?): String {
    if (system == null) {
        return stringResource(R.string.gamepad_reset)
    }
    return stringResource(R.string.gamepad_follow_general)
}

@Composable
private fun resetQuestion(
    system: String?,
    pad: String,
): String {
    if (system == null) {
        return stringResource(R.string.gamepad_reset_general_confirm, pad)
    }
    return stringResource(R.string.gamepad_follow_general_confirm, systemName(system), pad)
}

/** Says what these buttons apply to: every console, or this one, which follows the general ones unless it has its [own]. */
@Composable
private fun BindingNote(
    system: String?,
    own: Boolean,
) {
    val text =
        when {
            system == null -> R.string.gamepad_general_note
            own -> R.string.gamepad_own_note
            else -> R.string.gamepad_follows_note
        }
    GroupNote(stringResource(text), Modifier.padding(horizontal = 24.dp))
}

private fun openStep(
    role: Role,
    pad: String,
    held: Set<Pair<String, Int>>,
): Step {
    if (rowOpens(role) == RowOpens.Choice) {
        return Step.Choose(role, pad)
    }
    return Step.Capture(role, pad, heldOf(pad, held))
}

private fun heldOf(
    pad: String,
    held: Set<Pair<String, Int>>,
): Set<Int> = held.filter { it.first == pad }.map { it.second }.toSet()

private fun trackKey(
    key: KeyEvent,
    pad: String,
    held: MutableSet<Pair<String, Int>>,
    triggers: AnalogTriggers,
) {
    if (key.action == KeyEvent.ACTION_DOWN) {
        held += pad to key.keyCode
        triggers.keyDown(key.deviceId, key.keyCode, key.repeatCount)
    } else {
        held -= pad to key.keyCode
    }
}

/** The pause combination row, and the way back to the default one when it was changed. */
@Composable
private fun PauseChordRows(
    mapping: PadMapping,
    default: PadMapping,
    texts: InputTexts,
    enabled: Boolean,
    onEdit: () -> Unit,
    onReset: (Pair<Int, Int>) -> Unit,
) {
    val chord = mapping.pauseChord
    val defaultChord = default.pauseChord
    if (chord == null || defaultChord == null) {
        return
    }
    ListRow(
        label = stringResource(R.string.gamepad_chord),
        trailing = chordText(chord, texts),
        enabled = enabled,
        onClick = onEdit,
    )
    if (chord != defaultChord) {
        AppButton(
            ButtonKind.Text,
            onClick = { onReset(defaultChord) },
            modifier = Modifier.padding(horizontal = 8.dp),
            enabled = enabled,
        ) {
            Text(stringResource(R.string.gamepad_chord_reset, chordText(defaultChord, texts)))
        }
    }
}

@Composable
private fun PadLine(pad: String?) {
    if (pad == null) {
        GroupNote(stringResource(R.string.gamepad_no_pad), Modifier.padding(horizontal = 24.dp))
        return
    }
    GroupNote(stringResource(R.string.gamepad_editing, pad), Modifier.padding(horizontal = 24.dp))
}

@Composable
private fun inputText(
    input: Int?,
    texts: InputTexts,
): String {
    if (input == null) {
        return stringResource(R.string.gamepad_none)
    }
    return inputName(input, texts)
}

private fun inputTexts(context: Context): InputTexts =
    InputTexts(
        mode = context.getString(R.string.gamepad_input_mode),
        back = context.getString(R.string.gamepad_input_back),
        button = { context.getString(R.string.gamepad_input_button, it) },
    )

/** The name of a game button, as a gamepad prints it when no console is given, and its name when the console is held the other way when the console has two pads. */
private fun gameButtonText(
    context: Context,
    system: String?,
    button: PadButton,
): String {
    val key = keyCodeOf(button)
    if (system == null && key != null) {
        return inputName(key, inputTexts(context))
    }
    val names = buttonFaces(system.orEmpty(), button).map { faceName(context, it) }
    if (names.size == 2) {
        return context.getString(R.string.gamepad_button_both_pads, names[0], names[1])
    }
    return names.single()
}

/** The symbol drawn before the name of [role], when it is one button shown the same on every pad of [system]. */
private fun roleSymbol(
    system: String?,
    role: Role,
): PlayStationSymbol? {
    if (system == null || role !is Role.Game) {
        return null
    }
    return buttonFaces(system, role.button).singleOrNull()?.symbolOrNull
}

private fun roleLabel(
    context: Context,
    system: String?,
    role: Role,
): String =
    when (role) {
        is Role.Game -> gameButtonText(context, system, role.button)
        Role.Pause -> context.getString(R.string.gamepad_pause)
        Role.FastForward -> context.getString(R.string.gamepad_fast_forward)
        Role.Rewind -> context.getString(R.string.gamepad_rewind)
        Role.DsScreen -> context.getString(R.string.gamepad_ds_screen)
    }

@Composable
private fun ChooseDialog(
    label: String,
    hasInput: Boolean,
    onAssign: () -> Unit,
    onNone: () -> Unit,
    onDismiss: () -> Unit,
) {
    var selected = 1
    if (hasInput) {
        selected = 0
    }
    ChoiceDialog(
        title = label,
        labels = listOf(stringResource(R.string.gamepad_assign), stringResource(R.string.gamepad_none)),
        selected = selected,
        onPick = { if (it == 0) onAssign() else onNone() },
        onDismiss = onDismiss,
    )
}

@Composable
private fun SwapDialog(
    holder: String,
    input: String,
    check: SwapCheck,
    onSwap: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (check == SwapCheck.Possible) {
        ConfirmDialog(
            text = stringResource(R.string.gamepad_swap_confirm, input, holder),
            confirmLabel = stringResource(R.string.gamepad_swap),
            onConfirm = onSwap,
            onDismiss = onDismiss,
        )
        return
    }
    val refusal =
        if (check == SwapCheck.InChord) {
            stringResource(R.string.gamepad_in_chord)
        } else {
            stringResource(R.string.gamepad_swap_impossible, holder)
        }
    ConfirmDialog(
        text = refusal,
        confirmLabel = null,
        onConfirm = {},
        onDismiss = onDismiss,
    )
}

/** A question with Cancel, and a confirm button when [confirmLabel] is given; focus starts on Cancel. */
@Composable
private fun ConfirmDialog(
    text: String,
    confirmLabel: String?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val cancelFocus = remember { FocusRequester() }
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { Text(text) },
        dismissButton = {
            AppButton(ButtonKind.Text, onClick = onDismiss, modifier = Modifier.focusRequester(cancelFocus)) {
                Text(stringResource(R.string.settings_cancel))
            }
        },
        confirmButton = {
            if (confirmLabel != null) {
                AppButton(ButtonKind.Text, onClick = onConfirm) { Text(confirmLabel) }
            }
        },
    )
    LaunchedEffect(text) { cancelFocus.requestFocus() }
}

@Composable
private fun rememberConnectedPads(
    context: Context,
    chosenPad: String?,
): List<String> {
    var pads by remember(chosenPad) { mutableStateOf(connectedPads(context, chosenPad)) }
    DisposableEffect(context, chosenPad) {
        val manager = context.getSystemService(InputManager::class.java)
        val listener =
            object : InputManager.InputDeviceListener {
                override fun onInputDeviceAdded(deviceId: Int) {
                    pads = connectedPads(context, chosenPad)
                }

                override fun onInputDeviceRemoved(deviceId: Int) {
                    pads = connectedPads(context, chosenPad)
                }

                override fun onInputDeviceChanged(deviceId: Int) {
                    pads = connectedPads(context, chosenPad)
                }
            }
        manager.registerInputDeviceListener(listener, null)
        onDispose { manager.unregisterInputDeviceListener(listener) }
    }
    return pads
}

private fun connectedPads(
    context: Context,
    chosenPad: String?,
): List<String> {
    val manager = context.getSystemService(InputManager::class.java)
    val names =
        manager.inputDeviceIds
            .toList()
            .mapNotNull { manager.getInputDevice(it) }
            .filter { isPad(InputDeviceInfo(it.sources, it.isVirtual, it.name), chosenPad) }
            .mapNotNull { padNameOf(it.name) }
    return padsInOrder(names, chosenPad)
}
