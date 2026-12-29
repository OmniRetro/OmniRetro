package dev.neolao.omniretro.game

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Log
import android.view.Display
import android.view.SurfaceView
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.coroutineScope
import com.swordfish.libretrodroid.Controller
import com.swordfish.libretrodroid.LibretroDroid
import com.swordfish.libretrodroid.RetroException
import com.swordfish.libretrodroid.ShaderConfig
import com.swordfish.libretrodroid.Variable
import com.swordfish.libretrodroid.VirtualFile
import com.swordfish.libretrodroid.session.CoreFacts
import com.swordfish.libretrodroid.session.LibretroDroidSession
import com.swordfish.libretrodroid.session.PictureCount
import com.swordfish.libretrodroid.session.SessionConfig
import dev.neolao.omniretro.bios.doesVulkan11
import dev.neolao.omniretro.rom.Core
import dev.neolao.omniretro.rom.PCSX2_CORES
import dev.neolao.omniretro.touch.StylusAction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private const val LOG_TAG = "OmniRetro"
private const val OPENGL_ES_3 = 0x30000
private const val OPENGL_ES_3_2 = 0x30002

/**
 * The states of these cores weigh tens of megabytes and end in unused zeros (Dolphin's in 64 MiB of them): the end is cut off
 * and put back, the file is deflated.
 */
private val LARGE_STATE_CORES: Set<Core> = setOf(Core.DOLPHIN, Core.FLYCAST) + PCSX2_CORES

internal fun hasLargeStates(core: Core): Boolean = core in LARGE_STATE_CORES

/** A state the core could not serialize comes back as an empty array. */
internal fun nonEmptyOrNull(bytes: ByteArray): ByteArray? = bytes.takeIf { it.isNotEmpty() }

/** [reqGlEsVersion] is what the device reports: the major version in the high 16 bits. */
internal fun glesVersionOf(reqGlEsVersion: Int): SessionConfig.GlesVersion {
    if (reqGlEsVersion >= OPENGL_ES_3) {
        return SessionConfig.GlesVersion.GLES_3
    }
    return SessionConfig.GlesVersion.GLES_2
}

/** [reqGlEsVersion] is what the device reports: the major version in the high 16 bits, the minor one in the low 16. */
internal fun doesGles32(reqGlEsVersion: Int): Boolean = reqGlEsVersion >= OPENGL_ES_3_2

private fun reportedGlEsVersion(context: Context): Int =
    context.getSystemService(ActivityManager::class.java).deviceConfigurationInfo.reqGlEsVersion

/** Whether the device does OpenGL ES 3.0: the HD shaders and the engine's ES 3 path need it. */
fun supportsGles3(context: Context): Boolean =
    glesVersionOf(reportedGlEsVersion(context)) == SessionConfig.GlesVersion.GLES_3

/** Whether the device does OpenGL ES 3.2, which the Nintendo 3DS core asks for. */
fun supportsGles32(context: Context): Boolean = doesGles32(reportedGlEsVersion(context))

/** Whether the device does Vulkan 1.1 on Android 8 or later, which the PlayStation 2 and Nintendo 3DS cores draw with. */
@SuppressLint("NewApi") // The feature is only asked from Android 8 (see doesVulkan11).
fun supportsVulkan(context: Context): Boolean =
    doesVulkan11(Build.VERSION.SDK_INT) {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_VERSION, it)
    }

/** The controllers port [port] of [ports] offers, as id and description; those without description are dropped. */
internal fun controllersOf(
    ports: Array<Array<Controller>>,
    port: Int,
): List<Pair<Int, String>> {
    if (port < 0 || port >= ports.size) {
        return emptyList()
    }
    return ports[port].mapNotNull { controller -> controller.description?.let { controller.id to it } }
}

/** Whether the engine stopped because Vulkan did not start or stopped working. */
internal fun isVulkanFailure(error: Throwable): Boolean =
    error is RetroException && error.errorCode == LibretroDroid.ERROR_VULKAN

/** The engine pauses with the screen: it runs only while the screen is resumed and the game is running. */
internal fun shouldRun(
    resumed: Boolean,
    running: Boolean,
): Boolean = resumed && running

/**
 * What the engine must do so it matches [wanted]: null when it already does ([applied] is what it was last told,
 * null before the first time), else the new value (true: start, false: stop). A start that repeats would make the
 * engine recreate its input and drop the held buttons.
 */
internal fun engineChange(
    applied: Boolean?,
    wanted: Boolean,
): Boolean? {
    if (applied == wanted) {
        return null
    }
    return wanted
}

/**
 * The answer of [call]; null when [closed] (not called), when it failed or when it gave nothing within
 * [timeoutMillis] ([onFailure] gets the failure; a stopped engine never runs the call).
 */
internal suspend fun <T : Any> answerOrNull(
    closed: Boolean,
    onFailure: (Exception) -> Unit,
    timeoutMillis: Long = SERIALIZE_TIMEOUT_MS,
    call: suspend () -> T,
): T? {
    if (closed) {
        return null
    }
    try {
        val answer = withTimeoutOrNull(timeoutMillis) { call() }
        if (answer == null) {
            onFailure(IllegalStateException("The engine did not answer within $timeoutMillis ms"))
        }
        return answer
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        onFailure(e)
        return null
    }
}

/** An open document the core reads under [virtualPath], all of it or the [length] bytes from [offset]. */
class DiscDescriptor(
    val virtualPath: String,
    val descriptor: ParcelFileDescriptor,
    val offset: Long,
    val length: Long?,
)

/** A game in a file the core opens by [gameFilePath], or the [discFiles], the first being the game. */
private fun gameSourceOf(
    gameFilePath: String,
    discFiles: List<DiscDescriptor>,
): SessionConfig.GameSource {
    if (discFiles.isEmpty()) {
        return SessionConfig.GameSource.Path(gameFilePath)
    }
    val virtualFiles = discFiles.map { VirtualFile(it.virtualPath, it.descriptor, it.offset, it.length) }
    return SessionConfig.GameSource.VirtualFiles(virtualFiles)
}

/**
 * The only door of the game screen to the emulator, on the process-wide LibretroDroid session. A suspend call waits
 * for the emulation thread; one that fails is logged and answers null (a read) or false ([unserializeState], [reset]).
 * Keys, motions and touches are posted without waiting. A closed session answers nothing: the screen that owned it
 * is gone and the engine may already belong to another. [onAudioUnavailable] is called, on the main thread, when the
 * sound did not come back after a start.
 */
class CoreSession(
    context: Context,
    private val lifecycle: Lifecycle,
    coreFilePath: String,
    gameFilePath: String,
    discFiles: List<DiscDescriptor>,
    systemDirectory: String,
    savesDirectory: String,
    saveRam: ByteArray?,
    shader: ShaderConfig,
    variables: Array<Variable>,
    rumbleEventsEnabled: Boolean,
    private val cutStateEnd: Boolean,
    allowVulkan: Boolean,
    private val onAudioUnavailable: () -> Unit,
) : RewindCore {
    val surface = SurfaceView(context)

    private var closed = false
    private var resumed = false
    private var engineRunning: Boolean? = null

    /** True: frames render continuously and sound plays; false: a frame renders only when asked, silent. */
    override var running: Boolean = true
        set(value) {
            field = value
            whenOpen { LibretroDroidSession.audioEnabled = value }
            syncEngine()
        }

    // The engine pauses with the screen: running again is only taken once the screen is resumed.
    private val lifecycleObserver =
        object : DefaultLifecycleObserver {
            override fun onResume(owner: LifecycleOwner) {
                resumed = true
                syncEngine()
            }

            override fun onPause(owner: LifecycleOwner) {
                resumed = false
                syncEngine()
            }
        }

    init {
        // One engine per process: a screen that starts a game while the previous one is still open takes it over.
        current?.close()
        val gameSource = gameSourceOf(gameFilePath, discFiles)
        val config =
            SessionConfig(
                coreFilePath = coreFilePath,
                game = gameSource,
                systemDirectory = systemDirectory,
                savesDirectory = savesDirectory,
                variables = variables,
                shader = shader,
                rumbleEventsEnabled = rumbleEventsEnabled,
                allowVulkan = allowVulkan,
                glesVersion = glesVersionOf(reportedGlEsVersion(context)),
                refreshRate = refreshRateOf(context),
            )
        // No initial state: the controller is chosen first, then the state is restored (ADR 021).
        LibretroDroidSession.create(config, initialSram = saveRam)
        try {
            LibretroDroidSession.attach(surface)
            current = this
            lifecycle.addObserver(lifecycleObserver)
        } catch (failure: Exception) {
            // The engine is process-wide: left active, it would make every later start fail.
            current = null
            LibretroDroidSession.detach()
            LibretroDroidSession.destroy()
            throw failure
        }
    }

    override var frameSpeed: Int = 1
        set(value) {
            field = value
            whenOpen { LibretroDroidSession.frameSpeed = value }
        }

    var shader: ShaderConfig = shader
        set(value) {
            field = value
            whenOpen { LibretroDroidSession.shader = value }
        }

    /** One event per core step, coalesced if the collector lags; only the steps after subscribing are seen. */
    override val frames: Flow<Unit> = LibretroDroidSession.frames

    /** The rumble requests of the core; none when the session was started without rumble. */
    val rumbleEvents: Flow<RumbleRequest> =
        LibretroDroidSession.rumbleEvents.map { RumbleRequest(it.port, it.strengthWeak, it.strengthStrong) }

    /** Engine failure; the emulation is stopped. */
    val errors: Flow<Throwable> = LibretroDroidSession.errors

    /** True when a frame was drawn within [timeoutMillis] of asking for it. */
    override suspend fun drawFrame(timeoutMillis: Long): Boolean {
        if (closed) {
            return false
        }
        try {
            return withTimeoutOrNull(timeoutMillis) { LibretroDroidSession.drawFrame() } == true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(LOG_TAG, "Cannot draw a frame", e)
            return false
        }
    }

    override suspend fun serializeState(): ByteArray? {
        val state =
            callOrNull("Cannot read the state") {
                if (cutStateEnd) {
                    LibretroDroidSession.serializeStateWithoutTrailingZeros()
                } else {
                    LibretroDroidSession.serializeState()
                }
            }
        return state?.let { nonEmptyOrNull(it) }
    }

    /** The save memory as the core gives it: empty for a game without any; null when the read failed. */
    suspend fun serializeSram(): ByteArray? =
        callOrNull("Cannot read the save memory") { LibretroDroidSession.serializeSRAM() }

    override suspend fun unserializeState(bytes: ByteArray): Boolean {
        val restored =
            callOrNull("Cannot restore the state") {
                if (cutStateEnd) {
                    LibretroDroidSession.unserializeStateWithTrailingZeros(bytes)
                } else {
                    LibretroDroidSession.unserializeState(bytes)
                }
            }
        return restored == true
    }

    /** Makes the core's buffered files reach the disk (the memory card of a PlayStation 2 game); false when closed or the call failed. */
    suspend fun flushFiles(): Boolean =
        callOrNull("Cannot flush the files") { LibretroDroidSession.flushFiles() } != null

    /** False when closed or the call failed. */
    suspend fun reset(): Boolean = callOrNull("Cannot reset the core") { LibretroDroidSession.reset() } != null

    /** Whether the core draws with Vulkan: it uses OpenGL ES when the device cannot. Null without an answer. */
    suspend fun isVulkanActive(): Boolean? =
        callOrNull("Cannot read the graphics API") { LibretroDroidSession.isVulkanActive() }

    /** The new pictures the core gave so far with the time of the reading. Null without an answer. */
    suspend fun pictureCount(): PictureCount? =
        callOrNull("Cannot read the picture count") { LibretroDroidSession.pictureCount() }

    /** A copy of the main memory of the console between two frames, as the core holds it. Null without an answer. */
    suspend fun systemMemory(): ByteArray? =
        callOrNull("Cannot read the console memory") { LibretroDroidSession.systemMemory() }

    /** Writes each of [bytes] at its place of [offsets] in what [systemMemory] gives, all between two frames; false when nothing was written. */
    suspend fun writeSystemMemory(
        offsets: IntArray,
        bytes: ByteArray,
    ): Boolean =
        callOrNull("Cannot write the console memory") {
            LibretroDroidSession.writeSystemMemory(offsets, bytes)
        } == true

    /** The core's name, version and the frame rate of the content in force. Null without an answer. */
    suspend fun coreFacts(): CoreFacts? = callOrNull("Cannot read the core facts") { LibretroDroidSession.coreFacts() }

    /** How many discs the core reports; 0 when it has no disk control or does not answer. */
    suspend fun discCount(): Int {
        val count = callOrNull("Cannot read the disc count") { LibretroDroidSession.getAvailableDisks() }
        return count ?: 0
    }

    /** The index of the disc in the drive; 0 when the core does not answer. */
    suspend fun currentDisc(): Int {
        val index = callOrNull("Cannot read the current disc") { LibretroDroidSession.getCurrentDisk() }
        return index ?: 0
    }

    /** False when closed or the call failed. */
    suspend fun changeDisc(index: Int): Boolean =
        callOrNull("Cannot change the disc") { LibretroDroidSession.changeDisk(index) } != null

    /** The controllers port [port] offers, as id and description. */
    suspend fun offeredControllers(port: Int): List<Pair<Int, String>> {
        val ports = callOrNull("Cannot read the controllers") { LibretroDroidSession.getControllers() }
        if (ports == null) {
            return emptyList()
        }
        return controllersOf(ports, port)
    }

    /** The RetroPad button ids the core declared for port 0, empty when it declared none. */
    suspend fun declaredButtons(): Set<Int> {
        val ids = callOrNull("Cannot read the declared buttons") { LibretroDroidSession.getDeclaredButtons() }
        if (ids == null) {
            return emptySet()
        }
        return ids.toSet()
    }

    /** The errors the core logged while loading the game. */
    suspend fun loadErrors(): List<String> {
        val errors = callOrNull("Cannot read the load errors") { LibretroDroidSession.getLoadErrors() }
        if (errors == null) {
            return emptyList()
        }
        return errors.toList()
    }

    /** False when the sound is not playing; true when the read failed, so a failed read never shows a message. */
    suspend fun audioAvailable(): Boolean {
        val available = callOrNull("Cannot read the audio status") { LibretroDroidSession.isAudioAvailable() }
        return available != false
    }

    suspend fun setControllerType(
        port: Int,
        id: Int,
    ) {
        callOrNull("Cannot set the controller") { LibretroDroidSession.setControllerType(port, id) }
    }

    /** The options the core declares; none when it does not answer. */
    suspend fun variables(): Array<Variable> =
        callOrNull("Cannot read the core options") { LibretroDroidSession.getVariables() } ?: emptyArray()

    suspend fun updateVariable(variable: Variable) {
        callOrNull("Cannot change a core option") { LibretroDroidSession.updateVariables(variable) }
    }

    fun key(
        action: Int,
        keyCode: Int,
        port: Int = 0,
    ) = whenOpen { LibretroDroidSession.sendKeyEvent(action, keyCode, port) }

    fun motion(
        stick: Stick,
        x: Float,
        y: Float,
        port: Int = 0,
    ) = whenOpen { LibretroDroidSession.sendMotionEvent(sourceOf(stick), x, y, port) }

    /** The stylus at [x], [y] pixels of the surface. */
    fun touch(
        action: StylusAction,
        x: Float,
        y: Float,
    ) {
        val point = touchPointOf(action, x, y, surface.width, surface.height)
        whenOpen { LibretroDroidSession.sendTouchEvent(point.x, point.y) }
    }

    /** The destroy waits for the emulation thread: a screen that goes with its process does not call this. */
    fun close() {
        if (closed) {
            return
        }
        closed = true
        lifecycle.removeObserver(lifecycleObserver)
        if (current === this) {
            current = null
        }
        LibretroDroidSession.detach()
        LibretroDroidSession.destroy()
    }

    private fun syncEngine() =
        whenOpen {
            val change = engineChange(engineRunning, shouldRun(resumed, running))
            if (change != null) {
                engineRunning = change
                if (change) {
                    LibretroDroidSession.start()
                    // Read after the start was posted: the sound only reopens with it. The next start tries again.
                    lifecycle.coroutineScope.launch {
                        if (!audioAvailable()) {
                            onAudioUnavailable()
                        }
                    }
                } else {
                    LibretroDroidSession.stop()
                }
            }
        }

    private fun sourceOf(stick: Stick): Int =
        when (stick) {
            Stick.Dpad -> LibretroDroid.MOTION_SOURCE_DPAD
            Stick.Left -> LibretroDroid.MOTION_SOURCE_ANALOG_LEFT
            Stick.Right -> LibretroDroid.MOTION_SOURCE_ANALOG_RIGHT
        }

    private inline fun whenOpen(action: () -> Unit) {
        if (!closed) {
            action()
        }
    }

    private suspend fun <T : Any> callOrNull(
        failure: String,
        call: suspend () -> T,
    ): T? = answerOrNull(closed, { Log.w(LOG_TAG, failure, it) }, call = call)

    private companion object {
        var current: CoreSession? = null

        fun refreshRateOf(context: Context): Float =
            context.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY).refreshRate
    }
}
