package dev.neolao.omniretro.bios

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The state of the BIOS folder setting. */
sealed interface BiosFolderState {
    data object None : BiosFolderState

    data class Chosen(
        val name: String,
    ) : BiosFolderState

    /** A folder is set but cannot be read now. */
    data object Unreachable : BiosFolderState
}

/** One catalog entry as shown: [copyFailed] means it is found but could not be copied to the system directory. */
data class BiosLine(
    val entry: BiosEntry,
    val status: BiosStatus,
    val copyFailed: Boolean,
)

/** What Settings shows; [lines] is empty and [ps2] null until the first refresh ends. */
data class BiosState(
    val lines: List<BiosLine> = emptyList(),
    val folder: BiosFolderState = BiosFolderState.None,
    val refreshing: Boolean = false,
    val ps2: Ps2BiosScan? = null,
)

/** [ps2] is what the BIOS folder holds for the PlayStation 2: no file when no folder is chosen. */
data class BiosSnapshot(
    val outcome: BiosOutcome,
    val folder: BiosFolderState,
    val ps2: Ps2BiosScan,
)

/**
 * The BIOS statuses shown by Settings, kept up to date by background refreshes of [compute] on [scope]. One refresh
 * runs at a time; requests made during it make exactly one more refresh after it. [compute] gets the statuses of
 * the last refresh and may block.
 */
class Bios(
    private val scope: CoroutineScope,
    private val compute: (previous: Map<BiosEntry, BiosStatus>) -> BiosSnapshot,
    private val onError: (Throwable) -> Unit,
) {
    private val lock = Any()
    private var running = false
    private var again = false
    private val mutableState = MutableStateFlow(BiosState())
    val state: StateFlow<BiosState> = mutableState

    private val mutableFolderChoices = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Emits each time the player picks a BIOS folder, to whoever collects at that moment. */
    val folderChoices: SharedFlow<Unit> = mutableFolderChoices

    /** A BIOS folder was picked: announces it, then refreshes. */
    fun folderChosen() {
        mutableFolderChoices.tryEmit(Unit)
        requestRefresh()
    }

    fun requestRefresh() {
        val start = synchronized(lock) { begin() }
        if (start) {
            scope.launch { refreshUntilDone() }
        }
    }

    private fun begin(): Boolean {
        if (running) {
            again = true
            return false
        }
        running = true
        mutableState.update { it.copy(refreshing = true) }
        return true
    }

    private fun refreshUntilDone() {
        try {
            do {
                refreshOnce()
                val more = synchronized(lock) { nextRound() }
            } while (more)
        } finally {
            synchronized(lock) { finish() }
        }
    }

    /** True when a request came during the refresh; call under [lock]. */
    private fun nextRound(): Boolean {
        if (again) {
            again = false
            return true
        }
        return false
    }

    private fun finish() {
        again = false
        running = false
        mutableState.update { it.copy(refreshing = false) }
    }

    private fun refreshOnce() {
        val previous = mutableState.value.lines.associate { it.entry to it.status }
        val snapshot: BiosSnapshot
        try {
            snapshot = compute(previous)
        } catch (e: RuntimeException) {
            onError(e)
            return
        }
        val lines =
            snapshot.outcome.statuses.map { (entry, status) ->
                BiosLine(
                    entry,
                    status,
                    entry in snapshot.outcome.copyFailed,
                )
            }
        mutableState.update { it.copy(lines = lines, folder = snapshot.folder, ps2 = snapshot.ps2) }
    }
}

/** How many BIOS files are usable ([found]) and how many required ones are not ([requiredMissing]). */
data class BiosCounts(
    val found: Int,
    val requiredMissing: Int,
)

/** Found, and prepared for the games. */
val BiosLine.isUsable: Boolean
    get() = status is BiosStatus.Found && !copyFailed

/** The PlayStation 2 counts once: found when one BIOS file is good, else required and missing. [ps2] null: not looked at yet. */
fun biosCounts(
    lines: List<BiosLine>,
    ps2: Ps2BiosScan?,
): BiosCounts {
    val counts =
        BiosCounts(
            found = lines.count { it.isUsable },
            requiredMissing = lines.count { it.entry.required && !it.isUsable },
        )
    if (ps2 == null) {
        return counts
    }
    if (ps2 is Ps2BiosScan.Listed && ps2.files.any { it.check is Ps2BiosCheck.Good }) {
        return counts.copy(found = counts.found + 1)
    }
    return counts.copy(requiredMissing = counts.requiredMissing + 1)
}
