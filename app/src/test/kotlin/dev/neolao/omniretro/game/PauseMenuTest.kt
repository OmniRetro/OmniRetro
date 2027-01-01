package dev.neolao.omniretro.game

import dev.neolao.omniretro.state.StateKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class PauseMenuTest {
    private fun entriesOf(groups: PauseGroups): List<PauseEntry> = inColumns(groups, 1).flatten().flatten()

    @Test
    fun `groups hold resume alone, then states, then settings, then restart and quit`() {
        val expected =
            PauseGroups(
                resume = listOf(PauseEntry.Resume),
                states =
                    listOf(
                        PauseEntry.FastForward,
                        PauseEntry.QuickSave,
                        PauseEntry.QuickLoad,
                        PauseEntry.SaveSlot,
                        PauseEntry.LoadSlot,
                    ),
                settings =
                    listOf(
                        PauseEntry.Display,
                        PauseEntry.GameOptions,
                        PauseEntry.TouchControls,
                        PauseEntry.TouchProfile,
                        PauseEntry.Recording,
                    ),
                end = listOf(PauseEntry.Restart, PauseEntry.Quit),
            )
        assertEquals(
            expected,
            pauseGroups(
                hasProfiles = true,
                oneScreen = false,
                discCount = 0,
                canRecalibrateTilt = false,
                touchControls = true,
                companion = null,
            ),
        )
    }

    @Test
    fun `groups leave out the touch profile when there are no profiles and keep the other entries`() {
        val settings =
            pauseGroups(
                hasProfiles = false,
                oneScreen = false,
                discCount = 0,
                canRecalibrateTilt = false,
                touchControls = true,
                companion = null,
            ).settings
        assertEquals(
            listOf(PauseEntry.Display, PauseEntry.GameOptions, PauseEntry.TouchControls, PauseEntry.Recording),
            settings,
        )
        assertEquals(
            listOf(PauseEntry.Restart, PauseEntry.Quit),
            pauseGroups(
                hasProfiles = false,
                oneScreen = false,
                discCount = 0,
                canRecalibrateTilt = false,
                touchControls = true,
                companion = null,
            ).end,
        )
    }

    @Test
    fun `groups offer the screen switch first among the settings only on one screen`() {
        val withSwitch =
            pauseGroups(
                hasProfiles = false,
                oneScreen = true,
                discCount = 0,
                canRecalibrateTilt = false,
                touchControls = true,
                companion = null,
            )

        assertEquals(
            listOf(
                PauseEntry.SwitchScreen,
                PauseEntry.Display,
                PauseEntry.GameOptions,
                PauseEntry.TouchControls,
                PauseEntry.Recording,
            ),
            withSwitch.settings,
        )
        val entries =
            entriesOf(
                pauseGroups(
                    hasProfiles = true,
                    oneScreen = false,
                    discCount = 0,
                    canRecalibrateTilt = false,
                    touchControls = true,
                    companion = null,
                ),
            )
        assertFalse(entries.contains(PauseEntry.SwitchScreen))
    }

    @Test
    fun `groups offer the disc change after the screen switch only with two discs or more`() {
        val two =
            pauseGroups(
                hasProfiles = false,
                oneScreen = true,
                discCount = 2,
                canRecalibrateTilt = false,
                touchControls = true,
                companion = null,
            )
        val three =
            pauseGroups(
                hasProfiles = false,
                oneScreen = false,
                discCount = 3,
                canRecalibrateTilt = false,
                touchControls = true,
                companion = null,
            )

        assertEquals(
            listOf(
                PauseEntry.SwitchScreen,
                PauseEntry.ChangeDisc,
                PauseEntry.Display,
                PauseEntry.GameOptions,
                PauseEntry.TouchControls,
                PauseEntry.Recording,
            ),
            two.settings,
        )
        assertEquals(PauseEntry.ChangeDisc, three.settings.first())
    }

    @Test
    fun `groups leave out the disc change with one disc and with none`() {
        for (count in listOf(0, 1)) {
            val entries =
                entriesOf(
                    pauseGroups(
                        hasProfiles = true,
                        oneScreen = false,
                        discCount = count,
                        canRecalibrateTilt = false,
                        touchControls = true,
                        companion = null,
                    ),
                )
            assertFalse(entries.contains(PauseEntry.ChangeDisc))
        }
    }

    @Test
    fun `recording is the last settings entry whatever the console offers`() {
        for (touchControls in listOf(true, false)) {
            for (discCount in listOf(0, 2)) {
                val settings =
                    pauseGroups(
                        hasProfiles = true,
                        oneScreen = true,
                        discCount = discCount,
                        canRecalibrateTilt = true,
                        touchControls = touchControls,
                        companion = null,
                    ).settings
                assertEquals(PauseEntry.Recording, settings.last())
            }
        }
    }

    @Test
    fun `recording is busy while its own work runs`() {
        assertEquals(EntryAvailability.Busy, availability(PauseEntry.Recording, PauseWork(PauseEntry.Recording)))
    }

    @Test
    fun `as many columns as the width gives readable buttons`() {
        assertEquals(1, pauseColumns(widthDp = 411f, fontScale = 1f))
        assertEquals(2, pauseColumns(widthDp = 640f, fontScale = 1f))
        assertEquals(3, pauseColumns(widthDp = 866f, fontScale = 1f))
        assertEquals(4, pauseColumns(widthDp = 1280f, fontScale = 1f))
        assertEquals(1, pauseColumns(widthDp = 539f, fontScale = 1f))
        assertEquals(2, pauseColumns(widthDp = 540f, fontScale = 1f))
    }

    @Test
    fun `a larger text takes fewer columns`() {
        assertEquals(1, pauseColumns(widthDp = 640f, fontScale = 1.3f))
        assertEquals(2, pauseColumns(widthDp = 866f, fontScale = 1.3f))
    }

    @Test
    fun `never less than one column nor more than one per group`() {
        assertEquals(1, pauseColumns(widthDp = 0f, fontScale = 1f))
        assertEquals(4, pauseColumns(widthDp = 3000f, fontScale = 1f))
    }

    @Test
    fun `the groups share the columns in their order, Restart and Quit under Resume on three`() {
        val resume = listOf(PauseEntry.Resume)
        val states = listOf(PauseEntry.QuickSave)
        val settings = listOf(PauseEntry.Display)
        val end = listOf(PauseEntry.Quit)
        val groups = PauseGroups(resume, states, settings, end)
        assertEquals(listOf(listOf(resume, states, settings, end)), inColumns(groups, 1))
        assertEquals(listOf(listOf(resume, states), listOf(settings, end)), inColumns(groups, 2))
        assertEquals(listOf(listOf(resume, end), listOf(states), listOf(settings)), inColumns(groups, 3))
        assertEquals(listOf(listOf(resume), listOf(states), listOf(settings), listOf(end)), inColumns(groups, 4))
    }

    @Test
    fun `groups end the settings with the tilt recalibration only when asked`() {
        val with =
            pauseGroups(
                hasProfiles = true,
                oneScreen = false,
                discCount = 0,
                canRecalibrateTilt = true,
                touchControls = true,
                companion = null,
            )
        val without =
            pauseGroups(
                hasProfiles = true,
                oneScreen = false,
                discCount = 0,
                canRecalibrateTilt = false,
                touchControls = true,
                companion = null,
            )

        assertEquals(without.settings.dropLast(1) + PauseEntry.RecalibrateTilt + PauseEntry.Recording, with.settings)
        assertFalse(entriesOf(without).contains(PauseEntry.RecalibrateTilt))
    }

    @Test
    fun `groups leave out every touch entry without touch controls`() {
        val entries =
            pauseGroups(
                hasProfiles = true,
                oneScreen = false,
                discCount = 0,
                canRecalibrateTilt = true,
                touchControls = false,
                companion = null,
            )
        assertEquals(listOf(PauseEntry.Display, PauseEntry.GameOptions, PauseEntry.Recording), entries.settings)
    }

    @Test
    fun `groups keep the other settings without touch controls`() {
        val groups =
            pauseGroups(
                hasProfiles = false,
                oneScreen = true,
                discCount = 2,
                canRecalibrateTilt = false,
                touchControls = false,
                companion = null,
            )
        assertEquals(
            listOf(
                PauseEntry.SwitchScreen,
                PauseEntry.ChangeDisc,
                PauseEntry.Display,
                PauseEntry.GameOptions,
                PauseEntry.Recording,
            ),
            groups.settings,
        )
    }

    @Test
    fun `every entry is ready while no work runs`() {
        for (entry in PauseEntry.entries) {
            assertEquals(EntryAvailability.Ready, availability(entry, null))
        }
    }

    @Test
    fun `the entry whose work runs is busy and the entries needing the idle core are refused`() {
        val work = PauseWork(PauseEntry.QuickSave)
        assertEquals(EntryAvailability.Busy, availability(PauseEntry.QuickSave, work))
        val refused =
            listOf(
                PauseEntry.Resume,
                PauseEntry.FastForward,
                PauseEntry.QuickLoad,
                PauseEntry.SaveSlot,
                PauseEntry.LoadSlot,
                PauseEntry.ChangeDisc,
                PauseEntry.RecalibrateTilt,
                PauseEntry.Recording,
                PauseEntry.Restart,
                PauseEntry.Quit,
            )
        for (entry in refused) {
            assertEquals(entry.name, EntryAvailability.Refused, availability(entry, work))
        }
    }

    @Test
    fun `the settings entries stay ready while work runs`() {
        val work = PauseWork(PauseEntry.Restart)
        val ready =
            listOf(
                PauseEntry.SwitchScreen,
                PauseEntry.Display,
                PauseEntry.GameOptions,
                PauseEntry.TouchControls,
                PauseEntry.TouchProfile,
            )
        for (entry in ready) {
            assertEquals(entry.name, EntryAvailability.Ready, availability(entry, work))
        }
    }

    @Test
    fun `display and game options stay ready while their own change applies, the others are refused`() {
        for (own in listOf(PauseEntry.Display, PauseEntry.GameOptions)) {
            val work = PauseWork(own)
            assertEquals(EntryAvailability.Ready, availability(own, work))
            assertEquals(EntryAvailability.Refused, availability(PauseEntry.Resume, work))
            assertEquals(EntryAvailability.Refused, availability(PauseEntry.Quit, work))
        }
    }

    @Test
    fun `a slot is busy only for the mode and number being worked`() {
        val work = PauseWork(PauseEntry.SaveSlot, slot = 2)
        assertEquals(EntryAvailability.Busy, slotAvailability(SlotMode.Save, 2, work))
        assertEquals(EntryAvailability.Refused, slotAvailability(SlotMode.Save, 3, work))
        assertEquals(EntryAvailability.Refused, slotAvailability(SlotMode.Load, 2, work))
    }

    @Test
    fun `a slot is ready while no work runs and refused during other work`() {
        assertEquals(EntryAvailability.Ready, slotAvailability(SlotMode.Load, 1, null))
        assertEquals(EntryAvailability.Refused, slotAvailability(SlotMode.Load, 1, PauseWork(PauseEntry.QuickLoad)))
    }

    @Test
    fun `saving and loading a state give the work of their own entry, with the slot number`() {
        assertEquals(PauseWork(PauseEntry.QuickSave), saveWork(StateKind.Quick))
        assertEquals(PauseWork(PauseEntry.SaveSlot, slot = 3), saveWork(StateKind.Slot(3)))
        assertEquals(PauseWork(PauseEntry.QuickLoad), loadWork(StateKind.Quick))
        assertEquals(PauseWork(PauseEntry.LoadSlot, slot = 1), loadWork(StateKind.Slot(1)))
    }

    private fun companionEntries(companion: CompanionPause?): List<PauseEntry> =
        pauseGroups(
            hasProfiles = false,
            oneScreen = false,
            discCount = 0,
            canRecalibrateTilt = false,
            touchControls = false,
            companion = companion,
        ).settings - listOf(PauseEntry.Display, PauseEntry.GameOptions, PauseEntry.Recording)

    @Test
    fun `offers what the companion of the game allows`() {
        val quiet = CompanionPause(isShown = true, hasChanged = false)

        assertEquals(emptyList<PauseEntry>(), companionEntries(null))
        assertEquals(listOf(PauseEntry.CompanionShown), companionEntries(quiet))
        assertEquals(
            listOf(PauseEntry.CompanionShown, PauseEntry.CompanionUndo),
            companionEntries(quiet.copy(hasChanged = true)),
        )
    }
}
