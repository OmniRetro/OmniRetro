package dev.neolao.omniretro.game

import dev.neolao.omniretro.state.StateKind

// The wording of the journal the game process keeps for the crash report (ADR 069): the game screen tells what happened.

const val FIRST_IMAGE_EVENT = "First image"
const val BACK_PRESSED_EVENT = "Back pressed"
const val APP_LEFT_EVENT = "App left the screen"
const val APP_ON_SCREEN_EVENT = "App on screen"
const val IN_GAME_SAVE_WRITTEN_EVENT = "In-game save written"
const val IN_GAME_SAVE_FAILED_EVENT = "In-game save failed"
const val REWIND_USED_EVENT = "Rewind used"
const val RESTARTED_EVENT = "Game restarted"
const val RECORDING_STARTED_EVENT = "Performance recording started"
const val RECORDING_STOPPED_EVENT = "Performance recording stopped"

fun gameLoadedEvent(
    coreId: String,
    graphicsApiChosen: String,
) = "Game loaded: $coreId, graphics API chosen: $graphicsApiChosen"

fun gameStateEvent(stateName: String?) = "Game state: $stateName"

fun screenTurnedEvent(turn: Any) = "Screen turned: $turn"

fun windowTurnedEvent(landscape: Boolean): String {
    if (landscape) {
        return "Window turned to landscape"
    }
    return "Window turned to portrait"
}

fun stateActionEvent(
    saving: Boolean,
    succeeded: Boolean,
    kind: StateKind,
): String {
    var action = "load"
    if (saving) {
        action = "save"
    }
    var outcome = "failed"
    if (succeeded) {
        outcome = "done"
    }
    return "State $action $outcome: ${stateKindName(kind)}"
}

private fun stateKindName(kind: StateKind): String =
    when (kind) {
        is StateKind.Slot -> "slot ${kind.number}"
        StateKind.Quick -> "quick state"
        StateKind.Auto -> "automatic state"
    }

/** [disc] counts from 0, the player's disc number from 1. */
fun discChangedEvent(disc: Int) = "Disc changed to disc ${disc + 1}"

fun fastForwardEvent(on: Boolean): String {
    if (on) {
        return "Fast forward on"
    }
    return "Fast forward off"
}

fun pictureAppliedEvent(picture: String) = "Picture settings applied: $picture"

fun gamepadsEvent(connected: Int) = "Gamepads connected: $connected"

fun optionChangedEvent(
    label: String,
    key: String,
    before: String,
    after: String,
) = "Option changed: $label ($key): $before -> $after"
