package dev.neolao.omniretro.game

import android.content.Context
import android.os.SystemClock
import android.util.Log
import android.webkit.WebView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.neolao.omniretro.companion.CompanionCall
import dev.neolao.omniretro.companion.CompanionConsole
import dev.neolao.omniretro.companion.CompanionContent
import dev.neolao.omniretro.companion.CompanionMessages
import dev.neolao.omniretro.companion.CompanionView
import dev.neolao.omniretro.companion.CompanionWatches
import dev.neolao.omniretro.companion.MAX_WATCHES
import dev.neolao.omniretro.companion.RefusalCode
import dev.neolao.omniretro.companion.companionCallOf
import dev.neolao.omniretro.settings.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException

private const val LOG_TAG = "Companion"
private const val WATCH_PERIOD_MILLIS = 16L

/** A page can ask many times a second: the player is told once in this time. */
private const val NOTICE_PERIOD_MILLIS = 5_000L

/** Each call can hold 1 MB of the game until it is answered. */
private const val MAX_CALLS = 64

/**
 * The companion shown with a running game: answers its page from the memory of [session] and [readGame], and keeps what
 * the player chose for the game [gameKey]. To be called from the main thread. Creating it throws a [RuntimeException] on
 * a device whose web view is missing or disabled.
 */
class GameCompanion(
    context: Context,
    private val scope: CoroutineScope,
    private val companion: CompanionContent,
    private val console: CompanionConsole,
    crc: Long,
    private val session: CoreSession,
    /** Bytes of the game from a start, at most a size. Blocking. */
    private val readGame: (Long, Int) -> ByteArray,
    private val gameKey: String,
    /** A change was refused, as the state of the game before it could not be kept. */
    private val onNoStateKept: () -> Unit,
    /** Its page crashed: it must be closed and forgotten. */
    onGone: () -> Unit,
) {
    private val settings = Settings(context)
    private val watches = CompanionWatches(console)
    private val view =
        CompanionView(
            context,
            companion.files,
            CompanionMessages.hello(companion.manifest, console, crc),
            ::receive,
            onGone,
        )
    private val watching: Job = scope.launch { serveWatches() }
    private val changeLock = Mutex()

    /** One at a time, so that the last choice is the one kept. */
    private val settingWrites = Dispatchers.IO.limitedParallelism(1)
    private var callsInProgress = 0
    private var noticedAt = -NOTICE_PERIOD_MILLIS

    val web: WebView get() = view.web
    val name: String = companion.manifest.name

    var isFolded by mutableStateOf(settings.companionFolded(gameKey))
        private set

    /** The state of the game before the companion changed it for the first time, null while it changed nothing. */
    var stateBeforeChanges by mutableStateOf<ByteArray?>(null)
        private set

    /** Whether the game runs: the page is told, follows nothing and changes nothing while it does not. */
    var isRunning = false
        set(value) {
            if (field != value) {
                field = value
                view.send(CompanionMessages.running(value))
            }
        }

    val pause: CompanionPause
        get() =
            CompanionPause(
                isShown = !isFolded,
                hasChanged = stateBeforeChanges != null,
            )

    fun fold(folded: Boolean) {
        isFolded = folded
        keep { settings.setCompanionFolded(gameKey, folded) }
    }

    /** A choice that cannot be written still holds until the game is left. */
    private fun keep(write: () -> Unit) {
        scope.launch(settingWrites) {
            try {
                write()
            } catch (e: IOException) {
                Log.w(LOG_TAG, "Cannot keep a choice for $gameKey", e)
            }
        }
    }

    /** The game is back in [stateBeforeChanges]. */
    fun forgetChanges() {
        stateBeforeChanges = null
    }

    fun close() {
        watching.cancel()
        view.close()
    }

    private fun receive(text: String) {
        when (val call = companionCallOf(text, console, companion.changes)) {
            is CompanionCall.Watch -> watch(call)
            is CompanionCall.Unwatch -> watches.remove(call.watch)
            is CompanionCall.Read -> launchCall(call.id) { read(call) }
            is CompanionCall.Rom -> launchCall(call.id) { readRom(call) }
            is CompanionCall.Change -> launchCall(call.id) { change(call) }
            is CompanionCall.Refused -> refuse(call.id, call.code, call.reason)
        }
    }

    private fun watch(call: CompanionCall.Watch) {
        if (!watches.add(call)) {
            refuse(call.id, RefusalCode.UNAVAILABLE, "$MAX_WATCHES watches at most")
            return
        }
        view.send(CompanionMessages.answer(call.id))
    }

    /** Runs [work], which answers the call [id], unless [MAX_CALLS] others are not answered yet. */
    private fun launchCall(
        id: Int,
        work: suspend () -> Unit,
    ) {
        if (callsInProgress >= MAX_CALLS) {
            refuse(id, RefusalCode.UNAVAILABLE, "$MAX_CALLS calls at once at most")
            return
        }
        callsInProgress++
        scope.launch {
            try {
                work()
            } finally {
                callsInProgress--
            }
        }
    }

    private fun tellNoStateKept() {
        val now = SystemClock.elapsedRealtime()
        if (now - noticedAt >= NOTICE_PERIOD_MILLIS) {
            noticedAt = now
            onNoStateKept()
        }
    }

    private fun refuse(
        id: Int,
        code: RefusalCode,
        reason: String,
    ) {
        Log.w(LOG_TAG, "Refused, ${code.code}: $reason")
        view.send(CompanionMessages.refusal(id, code, reason))
    }

    /** The memory of the console, null when the core gives none or less than the console has. */
    private suspend fun memory(): ByteArray? = session.systemMemory()?.takeIf { it.size >= console.size }

    private suspend fun read(call: CompanionCall.Read) {
        val memory = memory()
        if (memory == null) {
            refuse(call.id, RefusalCode.UNAVAILABLE, "the game does not answer")
            return
        }
        view.send(CompanionMessages.answer(call.id, console.bytesAt(call.places, memory)))
    }

    private suspend fun readRom(call: CompanionCall.Rom) {
        val bytes =
            try {
                withContext(Dispatchers.IO) { readGame(call.start, call.size) }
            } catch (e: IOException) {
                Log.w(LOG_TAG, "Cannot read the game file", e)
                refuse(call.id, RefusalCode.UNAVAILABLE, "the game file cannot be read")
                return
            }
        view.send(CompanionMessages.answer(call.id, bytes))
    }

    /** One at a time: the state kept before the first change must not hold the second. */
    private suspend fun change(call: CompanionCall.Change) =
        changeLock.withLock {
            if (!isRunning) {
                refuse(call.id, RefusalCode.PAUSED, "not written: the game is stopped")
                return@withLock
            }
            val before = stateBeforeChanges ?: session.serializeState()
            if (before == null) {
                tellNoStateKept()
                refuse(call.id, RefusalCode.UNAVAILABLE, "the state of the game could not be kept")
                return@withLock
            }
            if (!session.writeSystemMemory(call.offsets, call.bytes)) {
                refuse(call.id, RefusalCode.UNAVAILABLE, "the game does not answer")
                return@withLock
            }
            stateBeforeChanges = before
            view.send(CompanionMessages.answer(call.id))
        }

    /** One copy of the memory serves every watch due: they all see the same frame. */
    private suspend fun serveWatches() {
        while (true) {
            delay(WATCH_PERIOD_MILLIS)
            val now = System.nanoTime()
            if (!isRunning || isFolded || !watches.isDue(now)) {
                continue
            }
            val frame = session.pictureCount()?.pictures
            val memory = memory()
            if (frame == null || memory == null) {
                continue
            }
            for (watched in watches.changed(now, memory)) {
                view.send(CompanionMessages.watched(watched, frame))
            }
        }
    }
}
