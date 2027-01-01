package dev.neolao.omniretro.game

import android.view.KeyEvent
import dev.neolao.omniretro.gamepad.PadMapping
import dev.neolao.omniretro.gamepad.Route
import dev.neolao.omniretro.gamepad.gameButtonsOf
import dev.neolao.omniretro.gamepad.keyAtSamePlace
import dev.neolao.omniretro.gamepad.keyCodeOf
import dev.neolao.omniretro.gamepad.routeOf
import dev.neolao.omniretro.rom.THREE_DS_SYSTEM
import dev.neolao.omniretro.settings.PadMappings

/** What each pad does with its inputs: a pad edited for the console or in general follows its table in [stored], any other pad [default]. */
class PadRouting(
    private val default: PadMapping,
    private val stored: Map<String, PadMapping>,
) {
    fun routeOf(
        padName: String?,
        keyCode: Int,
    ): Route {
        if (padName.isNullOrBlank()) {
            return routeOf(default, keyCode)
        }
        return routeOf(stored[padName.trim()] ?: default, keyCode)
    }

    /** The two inputs that open pause on this pad model. */
    fun pauseChordFor(padName: String?): Pair<Int, Int>? {
        if (padName.isNullOrBlank()) {
            return default.pauseChord
        }
        return (stored[padName.trim()] ?: default).pauseChord
    }
}

/** The routing of the console of [mappings], every table read once so that no event reads a file. */
fun padRoutingOf(
    mappings: PadMappings,
    general: PadMappings,
): PadRouting {
    val padNames = general.padNames() + mappings.padNames()
    return PadRouting(mappings.default(padName = ""), padNames.associateWith { mappings.mapping(it) })
}

/** The route each held gamepad key took when it went down, so its release does what its press did. */
class PressedKeys {
    private val routes = mutableMapOf<Pair<Int, Int>, Route>()

    /** The route of a key going down: [current] for a new press, the first press's route for a [repeat]. */
    fun down(
        deviceId: Int,
        keyCode: Int,
        repeat: Boolean,
        current: Route,
    ): Route {
        val key = deviceId to keyCode
        val first = routes[key]
        if (repeat && first != null) {
            return first
        }
        routes[key] = current
        return current
    }

    /** The route the press had, forgotten now; null when no press was seen. */
    fun up(
        deviceId: Int,
        keyCode: Int,
    ): Route? = routes.remove(deviceId to keyCode)
}

/**
 * The keys a core gives a function the app holds itself: on the left stick's click the Nintendo 3DS core swaps the two
 * screens, which would leave the touch area on the wrong one, and on the right one's it touches the lower screen.
 */
private val KEYS_KEPT_FROM_CORE =
    mapOf(THREE_DS_SYSTEM to setOf(KeyEvent.KEYCODE_BUTTON_THUMBL, KeyEvent.KEYCODE_BUTTON_THUMBR))

/**
 * Whether an unmapped [keyCode] is swallowed: it is at the place of a button of [system], which the user
 * moved elsewhere, so forwarding it would press that button a second time, or one of [KEYS_KEPT_FROM_CORE].
 */
fun swallowsUnmapped(
    system: String,
    keyCode: Int,
): Boolean {
    if (keyCode in KEYS_KEPT_FROM_CORE[system].orEmpty()) {
        return true
    }
    return keyAtSamePlace(keyCode) in gameButtonsOf(system).mapNotNull(::keyCodeOf)
}

/**
 * What [route] does in the current state: outside the running game, Pause, the game buttons and Back go to the screen
 * shown (Back keeps navigating the pause panel whatever role it holds), as an unmapped key does.
 */
fun usableRoute(
    route: Route,
    keyCode: Int,
    running: Boolean,
    forwardsToCore: Boolean,
): Route {
    if (route is Route.Game && !forwardsToCore) {
        return Route.Unmapped
    }
    if (running) {
        return route
    }
    if (route == Route.Pause || keyCode == KeyEvent.KEYCODE_BACK) {
        return Route.Unmapped
    }
    return route
}
