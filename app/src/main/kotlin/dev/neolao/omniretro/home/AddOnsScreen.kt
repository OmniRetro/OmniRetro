package dev.neolao.omniretro.home

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.neolao.omniretro.R
import dev.neolao.omniretro.library.Game
import dev.neolao.omniretro.library.key
import dev.neolao.omniretro.rom.CiaKind
import dev.neolao.omniretro.save.InstalledContent
import dev.neolao.omniretro.ui.AppButton
import dev.neolao.omniretro.ui.ButtonKind
import dev.neolao.omniretro.ui.ListRow
import dev.neolao.omniretro.ui.ScreenHeader
import dev.neolao.omniretro.ui.StatusKind
import dev.neolao.omniretro.ui.StatusLine
import dev.neolao.omniretro.ui.sizeAndLimitText
import dev.neolao.omniretro.ui.sizeText

/**
 * The updates and DLC added to the 3DS [game] from `.cia` files: one row per installed content, a button to add one. The
 * installation lives in [addOns], so a turn of the screen does not stop it; leaving the screen while it runs asks first.
 */
@Composable
fun AddOnsScreen(
    game: Game,
    addOns: AddOnsSource,
    onBack: () -> Unit,
) {
    val key = game.key.text
    val state by addOns.state.collectAsState()
    val progress = state.progressFor(key)
    val installing = state.progress != null
    val busy = state.busy
    var load by remember { mutableStateOf<AddOnsLoad?>(null) }
    var removing by remember { mutableStateOf<InstalledContent?>(null) }
    var stopAsked by remember { mutableStateOf(false) }
    val ready = load as? AddOnsLoad.Ready
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                addOns.install(game, uri)
            }
        }
    LaunchedEffect(game, busy) {
        if (!installing) {
            stopAsked = false
        }
        load = addOns.load(game)
    }
    val leave = {
        if (installing) {
            stopAsked = true
        } else {
            addOns.dismissNotice()
            onBack()
        }
    }
    BackHandler(onBack = leave)
    KeepScreenOn(installing)
    val addFocus = remember { FocusRequester() }
    val cancelFocus = remember { FocusRequester() }
    val dialogOpen = removing != null || stopAsked
    // The buttons are only there once the contents are read: after a turn of the screen, an installation shows before they are.
    val buttonsShown = ready != null
    LaunchedEffect(buttonsShown, progress != null, dialogOpen, busy) {
        withFrameNanos {}
        if (!buttonsShown || dialogOpen) {
            return@LaunchedEffect
        }
        if (progress != null) {
            cancelFocus.requestFocus()
        } else if (!busy) {
            addFocus.requestFocus()
        }
    }
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        ScreenHeader(stringResource(R.string.addons_title), onBack = leave)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(game.title, style = MaterialTheme.typography.titleMedium)
            val notice = state.noticeFor(key)
            Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
                if (notice != null) {
                    StatusLine(statusKindOf(notice), noticeText(notice))
                }
            }
            when (val current = load) {
                null -> Text(stringResource(R.string.addons_loading))
                AddOnsLoad.Unreachable -> Text(stringResource(R.string.addons_unreachable))
                AddOnsLoad.UnsupportedFile -> Text(stringResource(R.string.addons_unsupported))
                is AddOnsLoad.Ready ->
                    Contents(
                        installed = current.installed,
                        progress = progress,
                        busy = busy,
                        addFocus = addFocus,
                        cancelFocus = cancelFocus,
                        onAdd = { picker.launch(arrayOf("*/*")) },
                        onCancel = addOns::cancel,
                        onPick = { removing = it },
                    )
            }
        }
    }
    removing?.let { content ->
        RemoveDialog(
            kind = content.kind,
            onDismiss = { removing = null },
            onConfirm = {
                removing = null
                val titleId = ready?.titleId
                if (titleId != null) {
                    addOns.remove(game, titleId, content.kind)
                }
            },
        )
    }
    if (stopAsked) {
        StopDialog(
            onKeep = { stopAsked = false },
            onStop = {
                stopAsked = false
                addOns.cancel()
                onBack()
            },
        )
    }
}

@Composable
private fun Contents(
    installed: List<InstalledContent>,
    progress: AddOnsProgress?,
    busy: Boolean,
    addFocus: FocusRequester,
    cancelFocus: FocusRequester,
    onAdd: () -> Unit,
    onCancel: () -> Unit,
    onPick: (InstalledContent) -> Unit,
) {
    AppButton(
        ButtonKind.Primary,
        onClick = onAdd,
        enabled = !busy,
        modifier = Modifier.fillMaxWidth().focusRequester(addFocus),
    ) {
        Text(stringResource(R.string.addons_add))
    }
    if (progress != null) {
        Progress(progress, cancelFocus, onCancel)
    }
    if (installed.isEmpty()) {
        Text(stringResource(R.string.addons_empty))
    }
    val context = LocalContext.current
    for (content in installed) {
        ListRow(
            label = stringResource(kindLabel(content.kind)),
            onClick = { onPick(content) },
            trailing = context.sizeText(content.size),
            showChevron = true,
            enabled = !busy,
        )
    }
    Text(
        stringResource(R.string.addons_note),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall,
    )
}

@Composable
private fun Progress(
    progress: AddOnsProgress,
    cancelFocus: FocusRequester,
    onCancel: () -> Unit,
) {
    val context = LocalContext.current
    Column(
        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(installingText(progress.fileName))
        LinearProgressIndicator(progress = { progress.fraction }, modifier = Modifier.fillMaxWidth())
        Text(
            stringResource(R.string.addons_progress, context.sizeText(progress.done), context.sizeText(progress.total)),
            style = MaterialTheme.typography.bodySmall,
        )
    }
    AppButton(ButtonKind.Secondary, onClick = onCancel, modifier = Modifier.focusRequester(cancelFocus)) {
        Text(stringResource(R.string.settings_cancel))
    }
}

@Composable
private fun installingText(fileName: String): String {
    if (fileName.isEmpty()) {
        return stringResource(R.string.addons_preparing)
    }
    return stringResource(R.string.addons_installing, fileName)
}

@Composable
private fun KeepScreenOn(keep: Boolean) {
    val view = LocalView.current
    DisposableEffect(keep) {
        view.keepScreenOn = keep
        onDispose { view.keepScreenOn = false }
    }
}

@Composable
private fun RemoveDialog(
    kind: CiaKind,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val cancelFocus = remember { FocusRequester() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(removeTitle(kind))) },
        text = { Text(stringResource(R.string.addons_remove_message)) },
        dismissButton = {
            AppButton(ButtonKind.Text, onClick = onDismiss, modifier = Modifier.focusRequester(cancelFocus)) {
                Text(stringResource(R.string.settings_cancel))
            }
        },
        confirmButton = {
            AppButton(ButtonKind.Text, onClick = onConfirm) { Text(stringResource(R.string.addons_remove)) }
        },
    )
    LaunchedEffect(kind) { cancelFocus.requestFocus() }
}

@Composable
private fun StopDialog(
    onKeep: () -> Unit,
    onStop: () -> Unit,
) {
    val keepFocus = remember { FocusRequester() }
    AlertDialog(
        onDismissRequest = onKeep,
        title = { Text(stringResource(R.string.addons_stop_title)) },
        text = { Text(stringResource(R.string.addons_stop_message)) },
        dismissButton = {
            AppButton(ButtonKind.Text, onClick = onStop) { Text(stringResource(R.string.addons_stop)) }
        },
        confirmButton = {
            AppButton(ButtonKind.Text, onClick = onKeep, modifier = Modifier.focusRequester(keepFocus)) {
                Text(stringResource(R.string.addons_keep))
            }
        },
    )
    LaunchedEffect(Unit) { keepFocus.requestFocus() }
}

@StringRes
private fun kindLabel(kind: CiaKind): Int {
    if (kind == CiaKind.UPDATE) {
        return R.string.addons_kind_update
    }
    return R.string.addons_kind_dlc
}

@StringRes
private fun removeTitle(kind: CiaKind): Int {
    if (kind == CiaKind.UPDATE) {
        return R.string.addons_remove_title_update
    }
    return R.string.addons_remove_title_dlc
}

private fun statusKindOf(notice: AddOnsNotice): StatusKind {
    if (notice.isSuccess) {
        return StatusKind.Success
    }
    return StatusKind.Error
}

@Composable
private fun noticeText(notice: AddOnsNotice): String {
    val context = LocalContext.current
    return when (notice) {
        is AddOnsNotice.Added -> stringResource(addedText(notice))
        is AddOnsNotice.Removed -> stringResource(removedText(notice.kind))
        AddOnsNotice.Encrypted -> stringResource(R.string.addons_encrypted)
        AddOnsNotice.AnotherGame -> stringResource(R.string.addons_another_game)
        AddOnsNotice.IsGame -> stringResource(R.string.addons_is_game)
        AddOnsNotice.OtherKind -> stringResource(R.string.addons_other_kind)
        AddOnsNotice.Damaged -> stringResource(R.string.addons_damaged)
        is AddOnsNotice.NotEnoughRoom -> {
            val (needed, free) = context.sizeAndLimitText(notice.needed, notice.free)
            stringResource(R.string.addons_no_room, needed, free)
        }
        AddOnsNotice.Zip -> stringResource(R.string.addons_zip)
        AddOnsNotice.Failed -> stringResource(R.string.addons_failed)
        AddOnsNotice.RemoveFailed -> stringResource(R.string.addons_remove_failed)
        AddOnsNotice.GameOpen -> stringResource(R.string.addons_game_open)
    }
}

@StringRes
private fun addedText(notice: AddOnsNotice.Added): Int {
    if (notice.kind == CiaKind.UPDATE && notice.replaced) {
        return R.string.addons_replaced_update
    }
    if (notice.kind == CiaKind.UPDATE) {
        return R.string.addons_added_update
    }
    if (notice.replaced) {
        return R.string.addons_replaced_dlc
    }
    return R.string.addons_added_dlc
}

@StringRes
private fun removedText(kind: CiaKind): Int {
    if (kind == CiaKind.UPDATE) {
        return R.string.addons_removed_update
    }
    return R.string.addons_removed_dlc
}
