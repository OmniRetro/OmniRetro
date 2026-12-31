package dev.neolao.omniretro.game

import dev.neolao.omniretro.settings.SaveEvent
import dev.neolao.omniretro.settings.SaveWrite
import dev.neolao.omniretro.settings.writesOn

/**
 * Lets one leave of the screen save once: Android calls onPause, onStop then onDestroy for the same leave. [claim] says whether
 * the caller saves; [shown] starts a new leave when the game is on screen again.
 */
class LeaveSave {
    private var claimed = false

    /** [finishing] when the screen closes for good: Android does it by itself when the app or another game is opened over it. */
    fun claim(
        choice: SaveWrite,
        finishing: Boolean,
    ): Boolean {
        var event = SaveEvent.LEAVE
        if (finishing) {
            event = SaveEvent.FINISH
        }
        if (claimed || !writesOn(choice, event)) {
            return false
        }
        claimed = true
        return true
    }

    /** The player left by a way of the screen, which saved or was told not to: nothing more to save. */
    fun leftByPlayer() {
        claimed = true
    }

    fun shown() {
        claimed = false
    }
}
