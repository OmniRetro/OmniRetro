package dev.neolao.omniretro.game

import dev.neolao.omniretro.state.StateKind
import org.junit.Assert.assertEquals
import org.junit.Test

class JournalEventsTest {
    @Test
    fun `tells a state saved or failed and which one`() {
        assertEquals("State save done: slot 2", stateActionEvent(true, true, StateKind.Slot(2)))
        assertEquals("State save failed: quick state", stateActionEvent(true, false, StateKind.Quick))
        assertEquals("State load done: automatic state", stateActionEvent(false, true, StateKind.Auto))
    }

    @Test
    fun `tells the disc by its number for the player`() {
        assertEquals("Disc changed to disc 2", discChangedEvent(1))
    }

    @Test
    fun `tells an option with its label, key and both values`() {
        assertEquals("Option changed: Resolution (res): 1x -> 2x", optionChangedEvent("Resolution", "res", "1x", "2x"))
    }

    @Test
    fun `tells the window and fast forward in words`() {
        assertEquals("Window turned to landscape", windowTurnedEvent(true))
        assertEquals("Window turned to portrait", windowTurnedEvent(false))
        assertEquals("Fast forward on", fastForwardEvent(true))
        assertEquals("Fast forward off", fastForwardEvent(false))
    }

    @Test
    fun `tells the load, the state and the gamepads`() {
        assertEquals("Game loaded: mgba, graphics API chosen: Vulkan", gameLoadedEvent("mgba", "Vulkan"))
        assertEquals("Game state: Paused", gameStateEvent("Paused"))
        assertEquals("Gamepads connected: 2", gamepadsEvent(2))
    }
}
