package dev.neolao.omniretro.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.neolao.omniretro.R
import dev.neolao.omniretro.formatTakenAt
import dev.neolao.omniretro.save.MemoryCardChoice
import dev.neolao.omniretro.save.Ps2CopyReport
import dev.neolao.omniretro.save.Ps2CopyResult
import dev.neolao.omniretro.save.Ps2SaveConflict
import dev.neolao.omniretro.ui.AppButton
import dev.neolao.omniretro.ui.BusySpinner
import dev.neolao.omniretro.ui.ButtonKind
import dev.neolao.omniretro.ui.CheckboxRow

/** Offers to copy the PlayStation 2 saves [to] the card in force, asks about each save both sides have, copies, and tells what was done. */
@Composable
fun Ps2SaveCopyDialogs(
    to: MemoryCardChoice,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val action = remember { Ps2SaveCopyAction(context) }
    var accepted by remember { mutableStateOf(false) }
    var answers by remember { mutableStateOf(emptyMap<Ps2SaveConflict, Boolean>()) }
    var outcome by remember { mutableStateOf<Ps2CopyOutcome?>(null) }
    if (!accepted) {
        OfferDialog(to, onRefuse = onClose, onAccept = { accepted = true })
        return
    }
    LaunchedEffect(answers) { outcome = action.copy(to, answers) }
    when (val current = outcome) {
        null -> CopyingDialog()
        is Ps2CopyOutcome.Ran ->
            CopyResultDialog(
                current.result,
                onAnswered = {
                    outcome = null
                    answers = answers + it
                },
                onClose = onClose,
            )
        Ps2CopyOutcome.GameOpen -> ResultDialog(listOf(stringResource(R.string.ps2_copy_game_open)), onClose)
        Ps2CopyOutcome.FolderUnreachable -> ResultDialog(listOf(stringResource(R.string.ps2_copy_unreachable)), onClose)
        Ps2CopyOutcome.Failed -> ResultDialog(listOf(stringResource(R.string.ps2_copy_failed)), onClose)
    }
}

@Composable
private fun CopyResultDialog(
    result: Ps2CopyResult,
    onAnswered: (Map<Ps2SaveConflict, Boolean>) -> Unit,
    onClose: () -> Unit,
) {
    when (result) {
        is Ps2CopyResult.Ask -> ConflictsDialog(result.conflicts, onCancel = onClose, onAnswered = onAnswered)
        is Ps2CopyResult.Done -> ResultDialog(reportLines(result.report), onClose)
    }
}

@Composable
private fun OfferDialog(
    to: MemoryCardChoice,
    onRefuse: () -> Unit,
    onAccept: () -> Unit,
) {
    val message =
        when (to) {
            MemoryCardChoice.PER_GAME -> R.string.ps2_copy_offer_per_game
            MemoryCardChoice.SHARED -> R.string.ps2_copy_offer_shared
        }
    val refuseFocus = remember { FocusRequester() }
    AlertDialog(
        onDismissRequest = onRefuse,
        title = { Text(stringResource(R.string.ps2_copy_offer_title)) },
        text = { ScrollingTexts(listOf(stringResource(message))) },
        dismissButton = {
            AppButton(ButtonKind.Text, onClick = onRefuse, modifier = Modifier.focusRequester(refuseFocus)) {
                Text(stringResource(R.string.settings_not_now))
            }
        },
        confirmButton = {
            AppButton(ButtonKind.Text, onClick = onAccept) { Text(stringResource(R.string.settings_copy)) }
        },
    )
    LaunchedEffect(Unit) { refuseFocus.requestFocus() }
}

/** Cannot be closed: the cards are being written. */
@Composable
private fun CopyingDialog() {
    AlertDialog(
        onDismissRequest = {},
        text = {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                BusySpinner()
                Text(stringResource(R.string.ps2_copy_running))
            }
        },
        confirmButton = {},
    )
}

/** Asks about [conflicts] one after the other; [onAnswered] gets whether to replace each. */
@Composable
private fun ConflictsDialog(
    conflicts: List<Ps2SaveConflict>,
    onCancel: () -> Unit,
    onAnswered: (Map<Ps2SaveConflict, Boolean>) -> Unit,
) {
    var answers by remember { mutableStateOf(emptyMap<Ps2SaveConflict, Boolean>()) }
    var sameForNext by remember { mutableStateOf(false) }
    val keepFocus = remember { FocusRequester() }
    val index = answers.size
    val conflict = conflicts[index]
    val following = conflicts.size - index - 1

    fun answer(replace: Boolean) {
        var answered = listOf(conflict)
        if (sameForNext) {
            answered = conflicts.drop(index)
        }
        val all = answers + answered.associateWith { replace }
        if (all.size == conflicts.size) {
            onAnswered(all)
        } else {
            answers = all
        }
    }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.ps2_copy_conflict_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                conflict.gameTitle?.let { Text(it, style = MaterialTheme.typography.titleSmall) }
                Text(stringResource(R.string.ps2_copy_conflict_present, formatTakenAt(conflict.targetModified)))
                Text(stringResource(R.string.ps2_copy_conflict_source, formatTakenAt(conflict.sourceModified)))
                Text(stringResource(R.string.ps2_copy_conflict_name, conflict.name, index + 1, conflicts.size))
                if (following > 0) {
                    CheckboxRow(
                        pluralStringResource(R.plurals.ps2_copy_conflict_same, following, following),
                        checked = sameForNext,
                        onCheckedChange = { sameForNext = it },
                    )
                }
            }
        },
        dismissButton = {
            AppButton(
                ButtonKind.Text,
                onClick = { answer(replace = false) },
                modifier = Modifier.focusRequester(keepFocus),
            ) {
                Text(stringResource(R.string.ps2_copy_keep))
            }
        },
        confirmButton = {
            AppButton(
                ButtonKind.Text,
                onClick = { answer(replace = true) },
            ) { Text(stringResource(R.string.ps2_copy_replace)) }
        },
    )
    LaunchedEffect(index) { keepFocus.requestFocus() }
}

@Composable
private fun reportLines(report: Ps2CopyReport): List<String> {
    val lines = mutableListOf<String>()
    if (report.copied == 0) {
        lines += stringResource(R.string.ps2_copy_none)
    } else {
        lines += pluralStringResource(R.plurals.ps2_copy_done, report.copied, report.copied)
    }
    if (report.kept > 0) {
        lines += pluralStringResource(R.plurals.ps2_copy_kept, report.kept, report.kept)
    }
    if (report.withoutRoom.isNotEmpty()) {
        lines += stringResource(R.string.ps2_copy_without_room, report.withoutRoom.joinToString(", "))
    }
    if (report.withoutGame.isNotEmpty()) {
        lines += stringResource(R.string.ps2_copy_without_game, report.withoutGame.joinToString(", "))
    }
    if (report.unusableCards.isNotEmpty()) {
        lines += stringResource(R.string.ps2_copy_unusable, report.unusableCards.joinToString(", ") { it.name })
    }
    if (report.setAsideCards.isNotEmpty()) {
        lines += stringResource(R.string.ps2_copy_set_aside, report.setAsideCards.joinToString(", "))
    }
    return lines
}

@Composable
private fun ResultDialog(
    lines: List<String>,
    onClose: () -> Unit,
) {
    val closeFocus = remember { FocusRequester() }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.ps2_copy_title)) },
        text = { ScrollingTexts(lines) },
        confirmButton = {
            AppButton(ButtonKind.Text, onClick = onClose, modifier = Modifier.focusRequester(closeFocus)) {
                Text(stringResource(R.string.close))
            }
        },
    )
    LaunchedEffect(Unit) { closeFocus.requestFocus() }
}

@Composable
private fun ScrollingTexts(lines: List<String>) {
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (line in lines) {
            Text(line)
        }
    }
}
