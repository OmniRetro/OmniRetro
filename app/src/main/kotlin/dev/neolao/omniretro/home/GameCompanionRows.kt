package dev.neolao.omniretro.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.neolao.omniretro.R
import dev.neolao.omniretro.companion.CompanionAnswer
import dev.neolao.omniretro.library.Game
import dev.neolao.omniretro.ui.GroupNote
import dev.neolao.omniretro.ui.ListRow
import dev.neolao.omniretro.ui.SettingsGroup
import dev.neolao.omniretro.ui.StatusKind
import dev.neolao.omniretro.ui.StatusLine
import dev.neolao.omniretro.update.Version
import kotlinx.coroutines.launch

/** The companion of [game] on its page: what it is, and its newer version when there is one. Nothing without a companion. */
@Composable
fun GameCompanionRows(
    game: Game,
    companions: CompanionsSource,
) {
    val install by companions.install.collectAsState()
    val installing = install == CompanionInstall.Running
    var card by remember(game) { mutableStateOf<CompanionCard?>(null) }
    var newer by remember(game) { mutableStateOf<Version?>(null) }
    var answer by remember(game) { mutableStateOf<CompanionAnswer?>(null) }
    var asking by remember(game) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(game, installing) {
        // Read again once it ended: meanwhile the file can be missing for a moment.
        if (installing) {
            return@LaunchedEffect
        }
        card = companions.cardOf(game)
        newer = companions.look(game)
    }

    suspend fun ask() {
        asking = true
        answer = null
        val given = companions.ask(game)
        if (given is CompanionAnswer.Newer) {
            newer = given.release.version
        }
        answer = given
        asking = false
    }
    val found = card
    if (found == null) {
        return
    }
    SettingsGroup(stringResource(R.string.game_page_companion)) {
        if (!found.isReadable) {
            GroupNote(stringResource(R.string.game_page_companion_unreadable))
            return@SettingsGroup
        }
        ListRow(found.name.ifBlank { game.title }, onClick = null, supporting = detailsOf(found))
        if (found.isFollowed) {
            // One row for both, so that the focus stays on it when a search finds a version.
            UpdateRow(
                newer = newer,
                asking = asking,
                onInstall = {
                    answer = null
                    companions.startInstall(game)
                },
                onAsk = { scope.launch { ask() } },
            )
            AnswerLine(answer)
        }
    }
}

@Composable
private fun detailsOf(card: CompanionCard): String? {
    val lines = mutableListOf<String>()
    if (card.author.isNotBlank()) {
        lines.add(stringResource(R.string.game_page_companion_author, card.author))
    }
    if (card.version != null) {
        lines.add(stringResource(R.string.game_page_companion_version, card.version.toString()))
    }
    if (lines.isEmpty()) {
        return null
    }
    return lines.joinToString("\n")
}

@Composable
private fun UpdateRow(
    newer: Version?,
    asking: Boolean,
    onInstall: () -> Unit,
    onAsk: () -> Unit,
) {
    var label = stringResource(R.string.game_page_companion_search)
    var onClick = onAsk
    if (newer != null) {
        label = stringResource(R.string.game_page_companion_install, newer.toString())
        onClick = onInstall
    }
    if (asking) {
        label = stringResource(R.string.settings_update_checking)
    }
    ListRow(label, onClick = onClick, busy = asking)
}

@Composable
private fun AnswerLine(answer: CompanionAnswer?) {
    Column(Modifier.padding(horizontal = 8.dp).semantics { liveRegion = LiveRegionMode.Polite }) {
        if (answer == CompanionAnswer.UpToDate) {
            StatusLine(StatusKind.Info, stringResource(R.string.game_page_companion_current))
        }
        if (answer == CompanionAnswer.Unreachable) {
            StatusLine(StatusKind.Error, stringResource(R.string.settings_update_failed))
        }
    }
}
