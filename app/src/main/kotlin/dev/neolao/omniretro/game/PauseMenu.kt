package dev.neolao.omniretro.game

import dev.neolao.omniretro.state.StateKind

/** The entries of the pause menu; one that acts on the core or resumes the game [needsIdleCore]: it is refused while a pause action runs. */
enum class PauseEntry(
    val needsIdleCore: Boolean = false,
) {
    Resume(needsIdleCore = true),
    FastForward(needsIdleCore = true),
    QuickSave(needsIdleCore = true),
    QuickLoad(needsIdleCore = true),
    SaveSlot(needsIdleCore = true),
    LoadSlot(needsIdleCore = true),
    SwitchScreen,
    ChangeDisc(needsIdleCore = true),
    Display,
    GameOptions,
    TouchControls,
    TouchProfile,
    RecalibrateTilt(needsIdleCore = true),
    CompanionShown,
    CompanionUndo(needsIdleCore = true),
    Recording(needsIdleCore = true),
    Restart(needsIdleCore = true),
    Quit(needsIdleCore = true),
}

/** The pause action running: [slot] is the number of the state slot it works on. */
data class PauseWork(
    val entry: PauseEntry,
    val slot: Int? = null,
)

/** The companion of the game for the pause menu: [hasChanged] tells whether it changed the game. */
data class CompanionPause(
    val isShown: Boolean,
    val hasChanged: Boolean,
)

enum class EntryAvailability { Ready, Busy, Refused }

/** The work of saving the state [kind]. */
fun saveWork(kind: StateKind): PauseWork {
    if (kind is StateKind.Slot) {
        return PauseWork(PauseEntry.SaveSlot, kind.number)
    }
    return PauseWork(PauseEntry.QuickSave)
}

/** The work of loading the state [kind]. */
fun loadWork(kind: StateKind): PauseWork {
    if (kind is StateKind.Slot) {
        return PauseWork(PauseEntry.LoadSlot, kind.number)
    }
    return PauseWork(PauseEntry.QuickLoad)
}

/** [entry] while [work] runs: Busy when it is the work, Refused when it needs the idle core, else Ready. */
fun availability(
    entry: PauseEntry,
    work: PauseWork?,
): EntryAvailability {
    if (work == null || !entry.needsIdleCore) {
        return EntryAvailability.Ready
    }
    if (work.entry == entry) {
        return EntryAvailability.Busy
    }
    return EntryAvailability.Refused
}

/** The slot [number] of [mode] while [work] runs: Busy when it is the one being worked on. */
fun slotAvailability(
    mode: SlotMode,
    number: Int,
    work: PauseWork?,
): EntryAvailability {
    if (work == null) {
        return EntryAvailability.Ready
    }
    var own = loadWork(StateKind.Slot(number))
    if (mode == SlotMode.Save) {
        own = saveWork(StateKind.Slot(number))
    }
    if (work == own) {
        return EntryAvailability.Busy
    }
    return EntryAvailability.Refused
}

/** The menu entries in their four groups, in the order of a single column. */
data class PauseGroups(
    val resume: List<PauseEntry>,
    val states: List<PauseEntry>,
    val settings: List<PauseEntry>,
    val end: List<PauseEntry>,
)

/**
 * The menu entries in groups: Resume; fast forward and states; settings (the touch profile only when [hasProfiles],
 * the screen switch only when [oneScreen], the disc change only from two discs, [discCount]; the tilt recalibration only when [canRecalibrateTilt]; without [touchControls], on a television, none of the touch entries; what the [companion] of the game allows); Restart and Quit.
 */
fun pauseGroups(
    hasProfiles: Boolean,
    oneScreen: Boolean,
    discCount: Int,
    canRecalibrateTilt: Boolean,
    touchControls: Boolean,
    companion: CompanionPause?,
): PauseGroups {
    val settings = mutableListOf<PauseEntry>()
    if (oneScreen) {
        settings.add(PauseEntry.SwitchScreen)
    }
    if (discCount >= 2) {
        settings.add(PauseEntry.ChangeDisc)
    }
    settings.addAll(listOf(PauseEntry.Display, PauseEntry.GameOptions))
    if (touchControls) {
        settings.add(PauseEntry.TouchControls)
        if (hasProfiles) {
            settings.add(PauseEntry.TouchProfile)
        }
        if (canRecalibrateTilt) {
            settings.add(PauseEntry.RecalibrateTilt)
        }
    }
    if (companion != null) {
        settings.add(PauseEntry.CompanionShown)
        if (companion.hasChanged) {
            settings.add(PauseEntry.CompanionUndo)
        }
    }
    settings.add(PauseEntry.Recording)
    return PauseGroups(
        resume = listOf(PauseEntry.Resume),
        states =
            listOf(
                PauseEntry.FastForward,
                PauseEntry.QuickSave,
                PauseEntry.QuickLoad,
                PauseEntry.SaveSlot,
                PauseEntry.LoadSlot,
            ),
        settings = settings,
        end = listOf(PauseEntry.Restart, PauseEntry.Quit),
    )
}

// Room for the usual labels on one line; the longest one, in French or German, may take two.
private const val MIN_COLUMN_DP = 270f
private const val MAX_COLUMNS = 4

/** How many columns the menu has in a window [widthDp] wide: as many as keep its labels readable at [fontScale]. */
fun pauseColumns(
    widthDp: Float,
    fontScale: Float,
): Int = (widthDp / (MIN_COLUMN_DP * fontScale)).toInt().coerceIn(1, MAX_COLUMNS)

/** The [groups] shared between [columns] columns, each from top to bottom; on three, Restart and Quit are under Resume. */
fun inColumns(
    groups: PauseGroups,
    columns: Int,
): List<List<List<PauseEntry>>> {
    val (resume, states, settings, end) = groups
    return when (columns) {
        1 -> listOf(listOf(resume, states, settings, end))
        2 -> listOf(listOf(resume, states), listOf(settings, end))
        3 -> listOf(listOf(resume, end), listOf(states), listOf(settings))
        else -> listOf(listOf(resume), listOf(states), listOf(settings), listOf(end))
    }
}
