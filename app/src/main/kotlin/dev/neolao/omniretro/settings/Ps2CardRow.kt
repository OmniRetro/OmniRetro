package dev.neolao.omniretro.settings

import android.content.Context
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import dev.neolao.omniretro.R
import dev.neolao.omniretro.save.PCSX2_FIRST_CARD
import dev.neolao.omniretro.save.Ps2CardChoice
import dev.neolao.omniretro.save.ps2SharedCardPath
import dev.neolao.omniretro.save.saveLock
import dev.neolao.omniretro.ui.GroupNote
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException

private const val LOG_TAG = "OmniRetro"

/** The memory card of the PlayStation 2 games: one each, or one for all, whose file is then named. */
@Composable
fun Ps2CardRow() {
    val settings = Settings(LocalContext.current)
    var card by remember { mutableStateOf(settings.ps2CardChoice) }
    ChoiceRow(
        title = stringResource(R.string.settings_ps2_card),
        values = Ps2CardChoice.entries,
        current = card,
        labelOf = { stringResource(labelOf(it)) },
        onPick = {
            card = it
            settings.ps2CardChoice = it
        },
        valueBelow = true,
    )
    if (card == Ps2CardChoice.SHARED) {
        SharedCardNote()
    }
}

private fun labelOf(card: Ps2CardChoice): Int =
    when (card) {
        Ps2CardChoice.PER_GAME -> R.string.settings_ps2_card_per_game
        Ps2CardChoice.SHARED -> R.string.settings_ps2_card_shared
    }

@Composable
private fun SharedCardNote() {
    val context = LocalContext.current
    val file by produceState<SharedCardFile?>(null) {
        value = withContext(Dispatchers.IO) { saveLock.withLock { sharedCardFile(context) } }
    }
    when (val current = file) {
        is SharedCardFile.At -> GroupNote(stringResource(R.string.settings_ps2_card_shared_note, current.path))
        SharedCardFile.Unusable -> GroupNote(stringResource(R.string.settings_ps2_card_unusable, PCSX2_FIRST_CARD))
        null -> Unit
    }
}

private sealed interface SharedCardFile {
    data class At(
        val path: String,
    ) : SharedCardFile

    data object Unusable : SharedCardFile
}

/** Blocking, under the save lock. */
private fun sharedCardFile(context: Context): SharedCardFile {
    try {
        val path = ps2SharedCardPath(saveRoot(context))
        if (path == null) {
            return SharedCardFile.Unusable
        }
        return SharedCardFile.At(path)
    } catch (e: IOException) {
        Log.w(LOG_TAG, "Cannot look for the shared memory card", e)
        return SharedCardFile.Unusable
    }
}
