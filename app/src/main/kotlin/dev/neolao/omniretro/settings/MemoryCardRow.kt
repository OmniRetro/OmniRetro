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
import dev.neolao.omniretro.rom.PS2_SYSTEM
import dev.neolao.omniretro.save.MemoryCardChoice
import dev.neolao.omniretro.save.saveLock
import dev.neolao.omniretro.save.sharedCardName
import dev.neolao.omniretro.save.sharedCardPath
import dev.neolao.omniretro.ui.GroupNote
import dev.neolao.omniretro.ui.ListRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException

private const val LOG_TAG = "OmniRetro"

/**
 * The memory card of the games of [system], one of [dev.neolao.omniretro.save.MEMORY_CARD_SYSTEMS]: one each, or one for all, whose file is
 * then named; on PlayStation 2, also the copy of the saves to it.
 */
@Composable
fun MemoryCardRow(system: String) {
    val settings = Settings(LocalContext.current)
    var card by remember { mutableStateOf(settings.memoryCardChoice(system)) }
    var isCopyOpen by remember { mutableStateOf(false) }
    ChoiceRow(
        title = stringResource(R.string.settings_memory_card),
        values = MemoryCardChoice.entries,
        current = card,
        labelOf = { stringResource(labelOf(it)) },
        onPick = {
            isCopyOpen = it != card
            card = it
            settings.setMemoryCardChoice(system, it)
        },
        valueBelow = true,
    )
    if (card == MemoryCardChoice.SHARED) {
        SharedCardNote(system)
    }
    if (system == PS2_SYSTEM) {
        CopySaves(card, open = isCopyOpen, onOpenChange = { isCopyOpen = it })
    }
}

/** The row that starts the copy of the saves to [card], and its dialogs while [open]. */
@Composable
private fun CopySaves(
    card: MemoryCardChoice,
    open: Boolean,
    onOpenChange: (Boolean) -> Unit,
) {
    ListRow(
        label = stringResource(R.string.settings_ps2_copy),
        supporting = stringResource(copyDirectionOf(card)),
        onClick = { onOpenChange(true) },
    )
    if (open) {
        Ps2SaveCopyDialogs(to = card, onClose = { onOpenChange(false) })
    }
}

private fun labelOf(card: MemoryCardChoice): Int =
    when (card) {
        MemoryCardChoice.PER_GAME -> R.string.settings_memory_card_per_game
        MemoryCardChoice.SHARED -> R.string.settings_memory_card_shared
    }

private fun copyDirectionOf(card: MemoryCardChoice): Int =
    when (card) {
        MemoryCardChoice.PER_GAME -> R.string.settings_ps2_copy_per_game
        MemoryCardChoice.SHARED -> R.string.settings_ps2_copy_shared
    }

@Composable
private fun SharedCardNote(system: String) {
    val context = LocalContext.current
    val file by produceState<SharedCardFile?>(null) {
        value = withContext(Dispatchers.IO) { saveLock.withLock { sharedCardFile(context, system) } }
    }
    when (val current = file) {
        is SharedCardFile.At -> GroupNote(stringResource(R.string.settings_memory_card_shared_note, current.path))
        SharedCardFile.Unusable ->
            GroupNote(
                stringResource(R.string.settings_memory_card_unusable, sharedCardName(system)),
            )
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
private fun sharedCardFile(
    context: Context,
    system: String,
): SharedCardFile {
    try {
        val path = sharedCardPath(system, saveRoot(context))
        if (path == null) {
            return SharedCardFile.Unusable
        }
        return SharedCardFile.At(path)
    } catch (e: IOException) {
        Log.w(LOG_TAG, "Cannot look for the shared memory card", e)
        return SharedCardFile.Unusable
    }
}
