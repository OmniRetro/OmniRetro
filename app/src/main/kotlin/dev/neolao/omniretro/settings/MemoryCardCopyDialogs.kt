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
import dev.neolao.omniretro.rom.DREAMCAST_SYSTEM
import dev.neolao.omniretro.save.ListedSave
import dev.neolao.omniretro.save.MemoryCardChoice
import dev.neolao.omniretro.save.MemoryCardConflict
import dev.neolao.omniretro.save.MemoryCardCopyReport
import dev.neolao.omniretro.save.MemoryCardCopyResult
import dev.neolao.omniretro.save.MemoryCardGame
import dev.neolao.omniretro.save.OwnerProposal
import dev.neolao.omniretro.ui.AppButton
import dev.neolao.omniretro.ui.BusySpinner
import dev.neolao.omniretro.ui.ButtonKind
import dev.neolao.omniretro.ui.CheckboxRow

/**
 * Offers to copy the saves of [system] [to] the card in force, asks the game of each save when the saves do not say it and which
 * one to keep when both sides have a save, copies, and tells what was done.
 */
@Composable
fun MemoryCardCopyDialogs(
    system: String,
    to: MemoryCardChoice,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val action = remember { MemoryCardCopyAction(context, system) }
    var accepted by remember { mutableStateOf(false) }
    var answers by remember { mutableStateOf(emptyMap<MemoryCardConflict, Boolean>()) }
    var owners by remember { mutableStateOf(emptyMap<ListedSave, String?>()) }
    var outcome by remember { mutableStateOf<MemoryCardCopyOutcome?>(null) }
    if (!accepted) {
        OfferDialog(system, to, onRefuse = onClose, onAccept = { accepted = true })
        return
    }
    LaunchedEffect(answers, owners) { outcome = action.copy(to, answers, owners) }
    when (val current = outcome) {
        null -> CopyingDialog()
        is MemoryCardCopyOutcome.Ran ->
            CopyResultDialog(
                current,
                onAnswered = {
                    outcome = null
                    answers = answers + it
                },
                onOwnersChosen = {
                    outcome = null
                    owners = owners + it
                },
                onClose = onClose,
            )
        MemoryCardCopyOutcome.GameOpen -> ResultDialog(listOf(stringResource(R.string.card_copy_game_open)), onClose)
        MemoryCardCopyOutcome.FolderUnreachable ->
            ResultDialog(
                listOf(stringResource(R.string.card_copy_unreachable)),
                onClose,
            )
        MemoryCardCopyOutcome.Failed -> ResultDialog(listOf(stringResource(R.string.card_copy_failed)), onClose)
    }
}

@Composable
private fun CopyResultDialog(
    ran: MemoryCardCopyOutcome.Ran,
    onAnswered: (Map<MemoryCardConflict, Boolean>) -> Unit,
    onOwnersChosen: (Map<ListedSave, String?>) -> Unit,
    onClose: () -> Unit,
) {
    when (val result = ran.result) {
        is MemoryCardCopyResult.Ask -> ConflictsDialog(result.conflicts, onCancel = onClose, onAnswered = onAnswered)
        is MemoryCardCopyResult.Owners ->
            OwnersDialog(
                result.saves,
                ran.games,
                onCancel = onClose,
                onChosen = onOwnersChosen,
            )
        is MemoryCardCopyResult.Done -> ResultDialog(reportLines(result.report), onClose)
    }
}

@Composable
private fun OfferDialog(
    system: String,
    to: MemoryCardChoice,
    onRefuse: () -> Unit,
    onAccept: () -> Unit,
) {
    val message =
        when (to) {
            MemoryCardChoice.PER_GAME -> R.string.card_copy_offer_per_game
            MemoryCardChoice.SHARED -> R.string.card_copy_offer_shared
        }
    val lines = mutableListOf(stringResource(message))
    if (system == DREAMCAST_SYSTEM) {
        when (to) {
            MemoryCardChoice.PER_GAME -> lines += stringResource(R.string.card_copy_offer_owners)
            MemoryCardChoice.SHARED -> lines += stringResource(R.string.card_copy_offer_small_card)
        }
    }
    val refuseFocus = remember { FocusRequester() }
    AlertDialog(
        onDismissRequest = onRefuse,
        title = { Text(stringResource(R.string.card_copy_offer_title)) },
        text = { ScrollingTexts(lines) },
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
                Text(stringResource(R.string.card_copy_running))
            }
        },
        confirmButton = {},
    )
}

/** Asks about [conflicts] one after the other; [onAnswered] gets whether to replace each. */
@Composable
private fun ConflictsDialog(
    conflicts: List<MemoryCardConflict>,
    onCancel: () -> Unit,
    onAnswered: (Map<MemoryCardConflict, Boolean>) -> Unit,
) {
    var answers by remember { mutableStateOf(emptyMap<MemoryCardConflict, Boolean>()) }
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
        title = { Text(stringResource(R.string.card_copy_conflict_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                conflict.gameTitle?.let { Text(it, style = MaterialTheme.typography.titleSmall) }
                Text(stringResource(R.string.card_copy_conflict_present, formatTakenAt(conflict.targetModified)))
                Text(stringResource(R.string.card_copy_conflict_source, formatTakenAt(conflict.sourceModified)))
                Text(stringResource(R.string.card_copy_conflict_name, conflict.name, index + 1, conflicts.size))
                if (following > 0) {
                    CheckboxRow(
                        pluralStringResource(R.plurals.card_copy_conflict_same, following, following),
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
                Text(stringResource(R.string.card_copy_keep))
            }
        },
        confirmButton = {
            AppButton(
                ButtonKind.Text,
                onClick = { answer(replace = true) },
            ) { Text(stringResource(R.string.card_copy_replace)) }
        },
    )
    LaunchedEffect(index) { keepFocus.requestFocus() }
}

/** Asks the game of each save of [proposals] among [games], the proposed one first shown; [onChosen] gets the card of the game of each, null for none. */
@Composable
private fun OwnersDialog(
    proposals: List<OwnerProposal>,
    games: List<MemoryCardGame>,
    onCancel: () -> Unit,
    onChosen: (Map<ListedSave, String?>) -> Unit,
) {
    var chosen by remember { mutableStateOf(proposals.associate { it.save to it.proposedGame }) }
    val firstFocus = remember { FocusRequester() }
    val doNotCopy = stringResource(R.string.card_copy_owner_none)
    val titles = games.associate { it.saveBaseName to it.title }
    val cards = listOf<String?>(null) + titles.keys.sortedBy { titles[it] }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.card_copy_owners_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.card_copy_owners_message))
                for ((index, proposal) in proposals.withIndex()) {
                    var focus: Modifier = Modifier
                    if (index == 0) {
                        focus = Modifier.focusRequester(firstFocus)
                    }
                    ChoiceRow(
                        title = proposal.save.label,
                        values = cards,
                        current = chosen[proposal.save],
                        labelOf = { titles[it] ?: doNotCopy },
                        onPick = { chosen = chosen + (proposal.save to it) },
                        modifier = focus,
                        valueBelow = true,
                    )
                }
            }
        },
        dismissButton = {
            AppButton(ButtonKind.Text, onClick = onCancel) { Text(stringResource(R.string.settings_cancel)) }
        },
        confirmButton = {
            AppButton(ButtonKind.Text, onClick = { onChosen(chosen) }) { Text(stringResource(R.string.settings_copy)) }
        },
    )
    LaunchedEffect(Unit) { firstFocus.requestFocus() }
}

@Composable
private fun reportLines(report: MemoryCardCopyReport): List<String> {
    val lines = mutableListOf<String>()
    if (report.copied == 0) {
        lines += stringResource(R.string.card_copy_none)
    } else {
        lines += pluralStringResource(R.plurals.card_copy_done, report.copied, report.copied)
    }
    if (report.kept > 0) {
        lines += pluralStringResource(R.plurals.card_copy_kept, report.kept, report.kept)
    }
    if (report.withoutRoom.isNotEmpty()) {
        lines += stringResource(R.string.card_copy_without_room, report.withoutRoom.joinToString(", "))
    }
    if (report.olderVersions.isNotEmpty()) {
        lines += stringResource(R.string.card_copy_older, report.olderVersions.joinToString(", "))
    }
    if (report.withoutGame.isNotEmpty()) {
        lines += stringResource(R.string.card_copy_without_game, report.withoutGame.joinToString(", "))
    }
    if (report.unusableCards.isNotEmpty()) {
        lines += stringResource(R.string.card_copy_unusable, report.unusableCards.joinToString(", ") { it.name })
    }
    if (report.setAsideCards.isNotEmpty()) {
        lines += stringResource(R.string.card_copy_set_aside, report.setAsideCards.joinToString(", "))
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
        title = { Text(stringResource(R.string.card_copy_title)) },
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
