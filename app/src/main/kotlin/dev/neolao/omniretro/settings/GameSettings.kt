package dev.neolao.omniretro.settings

import android.content.Context
import android.util.Log
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import dev.neolao.omniretro.R
import dev.neolao.omniretro.display.wonderSwanView
import dev.neolao.omniretro.game.TiltSensor
import dev.neolao.omniretro.game.controlAmong
import dev.neolao.omniretro.game.offeredTiltControls
import dev.neolao.omniretro.library.ArcadeGame
import dev.neolao.omniretro.library.Game
import dev.neolao.omniretro.library.key
import dev.neolao.omniretro.options.CoreOption
import dev.neolao.omniretro.options.GameOverrides
import dev.neolao.omniretro.options.MULTITAPS
import dev.neolao.omniretro.options.effectiveMultitap
import dev.neolao.omniretro.options.listedOptions
import dev.neolao.omniretro.options.optionRows
import dev.neolao.omniretro.options.withOption
import dev.neolao.omniretro.rom.ScreenKind
import dev.neolao.omniretro.rom.screenOf
import dev.neolao.omniretro.touch.GameShape
import dev.neolao.omniretro.touch.ProfileOption
import dev.neolao.omniretro.touch.gameShapeAtStart
import dev.neolao.omniretro.touch.profileOptions
import dev.neolao.omniretro.ui.isTelevision
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private const val LOG_TAG = "GameSettings"

/** [game] as the config stores know it, played with the core chosen for its console. */
fun gameIdOf(
    context: Context,
    game: Game,
): GameId {
    val core = Settings(context).chosenCore(game.system)?.id.orEmpty()
    return GameId(game.system, game.key.text, game.fileName, game.title, core)
}

/** What depends on how the phone is held. */
private class OrientationSettings(
    val shape: GameShape,
    val profiles: List<ProfileOption>,
)

/** What a [GameSettings] read: [catalog] is empty until the core ran once. */
private data class ReadSettings(
    val start: GameStart,
    val catalog: List<CoreOption>,
    val portrait: OrientationSettings,
    val landscape: OrientationSettings,
) {
    fun half(inLandscape: Boolean): OrientationSettings {
        if (inLandscape) {
            return landscape
        }
        return portrait
    }
}

/**
 * The settings of one [game], changed while it is not running: what the pause menu changes, kept at the same places, so
 * the next start of the game has them. A change shows at once and is written after the ones before it, even when the
 * screen is left meanwhile; one that cannot be written is said and the settings are read again.
 */
class GameSettings(
    private val context: Context,
    private val game: Game,
    private val scope: CoroutineScope,
    private val arcadeGameOf: (Game) -> ArcadeGame?,
) {
    private val writes = Mutex()
    private val profiles = touchProfiles(context)
    private val lastScreens = DsLastScreens(settingsFile(context))
    private val television = isTelevision(context)
    private val tiltAvailable = TiltSensor.isAvailable(context)
    private var loaded by mutableStateOf<ReadSettings?>(null)
    private var waitingWrites = 0

    /** Null until the settings are read. */
    val isReachable: Boolean? get() = loaded?.start?.reached

    suspend fun load() = writes.withLock { refresh() }

    /** A change still to be written stays shown: its own write refreshes again. */
    private suspend fun refresh() {
        val fresh = readSettings()
        if (waitingWrites == 0) {
            loaded = fresh
        }
    }

    private suspend fun readSettings(): ReadSettings {
        val id = gameIdOf(context, game)
        val start = loadGameStart(activeConfigStore(context), id)
        return withContext(Dispatchers.IO) {
            val catalog = CoreOptionsStore(settingsFile(context)).catalog(id.core)
            val arcadeGame = arcadeGameOf(game)
            val portrait = shapeOf(start, arcadeGame, landscape = false)
            val landscape = shapeOf(start, arcadeGame, landscape = true)
            ReadSettings(
                start = start,
                catalog = listedOptions(catalog, game.system),
                portrait = OrientationSettings(portrait, profilesOf(portrait.padId, landscape = false)),
                landscape = OrientationSettings(landscape, profilesOf(landscape.padId, landscape = true)),
            )
        }
    }

    private fun change(edit: (GameOverrides) -> GameOverrides) {
        val before = loaded
        if (before == null) {
            return
        }
        loaded = before.copy(start = before.start.copy(overrides = edit(before.start.overrides)))
        enqueue { write(edit) }
    }

    private fun enqueue(write: suspend () -> Unit) {
        waitingWrites++
        // Started at once: a screen left right after the change would cancel it before its first line.
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            withContext(NonCancellable) {
                writes.withLock {
                    write()
                    waitingWrites--
                    refresh()
                }
            }
        }
    }

    private suspend fun write(edit: (GameOverrides) -> GameOverrides) {
        val result = activeConfigStore(context).changeGame(gameIdOf(context, game), edit)
        if (result is ConfigResult.Unreachable) {
            Log.w(LOG_TAG, "Cannot write the settings of ${game.fileName}", result.cause)
            Toast.makeText(context, R.string.config_folder_unreachable, Toast.LENGTH_LONG).show()
        }
    }

    /** What the rows of the options show and do; null until the settings are read or when they cannot be reached. */
    fun actions(inLandscape: Boolean): GameOptionsActions? {
        val current = loaded
        if (current == null || !current.start.reached) {
            return null
        }
        val start = current.start
        val overrides = start.overrides
        val tiltControls = offeredTiltControls(game.system, tiltAvailable, television)
        val shape = current.half(inLandscape).shape
        return GameOptionsActions(
            rows = optionRows(current.catalog, start.values, overrides),
            display = overrides.display,
            saved = true,
            systemDisplay = start.systemDisplay,
            screen = screenOf(game.system) ?: ScreenKind.Handheld,
            gameSize = shape.size,
            twoScreens = shape.twoScreens?.core,
            hasConsoleHeld = wonderSwanView(game.system, overrides.display.consoleHeld) != null,
            tiltControls = tiltControls,
            tilt = overrides.tilt.copy(control = overrides.tilt.controlAmong(tiltControls)),
            multitaps = MULTITAPS[game.system].orEmpty(),
            multitap = effectiveMultitap(game.system, overrides.multitap),
            gamepadPresent = false,
            onOption = { option, value -> change { withOption(it, option.key, value) } },
            onDisplay = { display -> change { it.copy(display = display) } },
            onTilt = { setting -> change { it.copy(tilt = setting) } },
            onMultitap = { adapter -> change { it.copy(multitap = adapter) } },
            television = television,
        )
    }

    fun followConsoleDisplay() = change { it.copy(display = it.display.followingConsole()) }

    fun followConsoleOptions() = change { it.copy(options = emptyMap()) }

    /** The touch profiles this game can use in portrait or [landscape]; empty where there are no touch controls. */
    fun touchProfiles(landscape: Boolean): List<ProfileOption> {
        val current = loaded
        if (current == null || !current.start.reached) {
            return emptyList()
        }
        return current.half(landscape).profiles
    }

    /** Gives [option] to the game; the default of the console is no choice of its own. */
    fun pickTouchProfile(
        landscape: Boolean,
        option: ProfileOption,
    ) {
        val current = loaded
        if (current == null) {
            return
        }
        val padId = current.half(landscape).shape.padId
        enqueue {
            withContext(Dispatchers.IO) {
                if (option.isDefault) {
                    profiles.unassign(padId, landscape, game.key.text)
                } else {
                    profiles.assign(padId, landscape, game.key.text, game.title, option.id)
                }
            }
        }
    }

    private fun profilesOf(
        padId: String,
        landscape: Boolean,
    ): List<ProfileOption> {
        if (television || screenOf(game.system) == null) {
            return emptyList()
        }
        val used = profiles.resolve(padId, game.key.text, landscape)
        return profileOptions(profiles.list(padId, landscape), profiles.defaultId(padId, landscape), used.id)
    }

    private fun shapeOf(
        start: GameStart,
        arcadeGame: ArcadeGame?,
        landscape: Boolean,
    ): GameShape {
        val display = start.overrides.display
        return gameShapeAtStart(
            game.system,
            display.over(start.systemDisplay),
            display.consoleHeld,
            lastScreens.get(game.key.text),
            arcadeGame,
            landscape,
        )
    }
}

/** The settings of [game], read again each time [version] changes. */
@Composable
fun rememberGameSettings(
    game: Game,
    version: Any,
    arcadeGameOf: (Game) -> ArcadeGame?,
): GameSettings {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val settings = remember(game) { GameSettings(context, game, scope, arcadeGameOf) }
    LaunchedEffect(settings, version) { settings.load() }
    return settings
}
