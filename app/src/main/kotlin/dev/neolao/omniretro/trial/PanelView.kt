package dev.neolao.omniretro.trial

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.util.Log
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebMessage
import android.webkit.WebMessagePort
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import dev.neolao.omniretro.game.CoreSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile

// The performance report keeps the lines of this tag.
private const val TAG = "libretrodroid"
private const val HOST = "panel.invalid"
private const val MAX_RATE = 60
private const val MAX_RANGES = 256
private const val MAX_ROM_READ = 1024 * 1024

// The sandbox gives every page an origin of its own: a page cannot take anything from the window of a page inside it.
// Scripts come only from the files of the pack, never from the text of a page.
private const val POLICY =
    "sandbox allow-scripts; default-src 'self' data: blob:; script-src 'self'; style-src 'self' 'unsafe-inline'; " +
        "object-src 'none'; frame-src 'none'; form-action 'none'; base-uri 'none'"

// The policy does not cover WebRTC, which could reach the network: every script file starts by taking it away from the
// page that runs it. On the first line, without a line break, so that the line numbers of the errors stay right.
private const val NO_WEBRTC =
    "for(const n of['RTCPeerConnection','webkitRTCPeerConnection'])Object.defineProperty(globalThis,n,{value:undefined});"
private const val SCRIPT = "text/javascript"

private val HEADERS =
    mapOf(
        "Content-Security-Policy" to POLICY,
        "X-DNS-Prefetch-Control" to "off",
        // A script under another name would not start by taking WebRTC away: only the script type may run.
        "X-Content-Type-Options" to "nosniff",
        // In the sandbox the page has no origin: without this it could not fetch the files of its own pack.
        "Access-Control-Allow-Origin" to "*",
    )

private var suffixSet = false

private class Watch(
    val ranges: List<Pair<Long, Int>>,
    val everyNanos: Long,
) {
    var nextAt = 0L
    var last: ByteArray? = null
}

/** The page of [pack] and its raw answers: it reaches the files of its pack and the memory of the game, nothing else. */
class PanelView(
    context: Context,
    private val scope: CoroutineScope,
    private val pack: PanelPack,
    private val console: PanelConsole,
    private val crc: String,
    private val session: CoreSession,
    private val rom: File,
    /** Asked before each change; the reason of a refusal, null to go on. */
    private val refusalOf: suspend (PanelChange) -> String?,
) {
    private val area = console.areas.single()
    private val changes = changesOf(pack.manifest)
    private val changing = Mutex()

    /** Whether the pack can cheat, if the player lets it. */
    val hasCheats = changes.values.any { it.isCheat }
    private val watches = LinkedHashMap<Int, Watch>()
    private var port: WebMessagePort? = null
    private val gameJs = context.assets.open("panels/game.js").use { it.readBytes() }
    var running = false
        set(value) {
            if (field != value) {
                field = value
                send(JSONObject().put("event", if (value) "resume" else "pause"))
            }
        }

    val web: WebView = newWebView(context)

    init {
        web.loadUrl("https://$HOST/index.html")
        scope.launch { serveWatches() }
    }

    fun close() {
        port?.close()
        port = null
        watches.clear()
        web.destroy()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun newWebView(context: Context): WebView {
        if (!suffixSet && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            WebView.setDataDirectorySuffix("game")
        }
        suffixSet = true
        return WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.blockNetworkLoads = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.setGeolocationEnabled(false)
            setBackgroundColor(android.graphics.Color.BLACK)
            isFocusable = false
            webViewClient = client
            webChromeClient =
                object : WebChromeClient() {
                    override fun onConsoleMessage(message: ConsoleMessage): Boolean {
                        Log.w(TAG, "Panel ${pack.fileName}: ${message.message()} (line ${message.lineNumber()})")
                        return true
                    }
                }
        }
    }

    private val client: WebViewClient
        get() =
            object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView,
                    request: WebResourceRequest,
                ) = true

                override fun shouldInterceptRequest(
                    view: WebView,
                    request: WebResourceRequest,
                ): WebResourceResponse = answerTo(request.url)

                override fun onPageFinished(
                    view: WebView,
                    url: String,
                ) = connect(view)
            }

    private fun answerTo(url: Uri): WebResourceResponse {
        val path = url.path.orEmpty().removePrefix("/")
        var bytes: ByteArray? = null
        if (url.scheme == "https" && url.host == HOST) {
            bytes = if (path == "game.js") gameJs else pack.files[path]
        }
        if (bytes == null) {
            Log.w(TAG, "Panel ${pack.fileName}: refused $path")
            return WebResourceResponse(
                "text/plain",
                "utf-8",
                404,
                "Not in the pack",
                emptyMap(),
                ByteArrayInputStream(ByteArray(0)),
            )
        }
        val type = typeOf(path)
        if (type == SCRIPT) {
            bytes = NO_WEBRTC.toByteArray() + bytes
        }
        return WebResourceResponse(type, "utf-8", 200, "OK", HEADERS, ByteArrayInputStream(bytes))
    }

    private fun typeOf(path: String): String =
        when (path.substringAfterLast('.').lowercase()) {
            "html" -> "text/html"
            "js", "mjs" -> SCRIPT
            "css" -> "text/css"
            "json" -> "application/json"
            "svg" -> "image/svg+xml"
            "png" -> "image/png"
            "jpg", "jpeg" -> "image/jpeg"
            "webp" -> "image/webp"
            "woff2" -> "font/woff2"
            else -> "application/octet-stream"
        }

    private fun connect(view: WebView) {
        if (port != null) {
            return
        }
        val (ours, theirs) = view.createWebMessageChannel()
        ours.setWebMessageCallback(
            object : WebMessagePort.WebMessageCallback() {
                override fun onMessage(
                    port: WebMessagePort,
                    message: WebMessage,
                ) = receive(message.data.orEmpty())
            },
            Handler(Looper.getMainLooper()),
        )
        port = ours
        val areas = JSONArray()
        areas.put(JSONObject().put("name", area.name).put("at", area.start).put("size", area.size))
        val hello =
            JSONObject()
                .put("api", 1)
                .put("manifest", pack.manifest)
                .put("console", console.id)
                .put("crc", crc)
                .put("areas", areas)
                .put("host", "OmniRetro")
        view.postWebMessage(WebMessage(hello.toString(), arrayOf(theirs)), Uri.EMPTY)
    }

    private fun receive(text: String) {
        var id = 0
        try {
            val message = JSONObject(text)
            id = message.optInt("id")
            when (val call = message.getString("call")) {
                "watch" -> {
                    val rate = message.optInt("rate", 10).coerceIn(1, MAX_RATE)
                    watches[message.getInt("watch")] = Watch(rangesOf(message), 1_000_000_000L / rate)
                    answer(id, ByteArray(0))
                }
                "unwatch" -> watches.remove(message.getInt("watch"))
                "read" -> {
                    val ranges = rangesOf(message)
                    scope.launch {
                        val memory = session.systemMemory()
                        if (memory == null) {
                            refuse(id, "the game does not answer")
                        } else {
                            answer(id, gather(ranges, memory))
                        }
                    }
                }
                "change" -> {
                    val change =
                        requireNotNull(changes[message.getString("name")]) { "not in the changes of panel.json" }
                    val writes = writesOf(message.getJSONArray("writes"), change)
                    scope.launch { answerChange(id, change, writes) }
                }
                "rom" -> {
                    val start = message.getLong("start")
                    val size = message.getInt("size")
                    require(size in 0..MAX_ROM_READ && start >= 0) { "1 MB of the ROM at most" }
                    scope.launch { answerRom(id, start, size) }
                }
                else -> refuse(id, "unknown call: $call")
            }
        } catch (e: JSONException) {
            refuse(id, e.message.orEmpty())
        } catch (e: IllegalArgumentException) {
            refuse(id, e.message.orEmpty())
        }
    }

    private class Writes(
        val offsets: IntArray,
        val bytes: ByteArray,
    )

    private fun writesOf(
        given: JSONArray,
        change: PanelChange,
    ): Writes {
        require(given.length() <= MAX_RANGES) { "$MAX_RANGES values at most" }
        val offsets = mutableListOf<Int>()
        val out = ByteArrayOutputStream()
        for (index in 0 until given.length()) {
            val write = given.getJSONArray(index)
            val address = java.lang.Long.decode(write.getString(0))
            val bytes = Base64.decode(write.getString(1), Base64.DEFAULT)
            require(address to bytes.size in change.places) { "this change does not name ${write.getString(0)}" }
            offsets += coreOffsets(area, address, bytes.size)
            out.write(bytes)
        }
        return Writes(offsets.toIntArray(), out.toByteArray())
    }

    /** One at a time: the state kept before the first change must not hold the second. */
    private suspend fun answerChange(
        id: Int,
        change: PanelChange,
        writes: Writes,
    ) = changing.withLock {
        val refusal = refusalOf(change)
        if (refusal != null) {
            refuse(id, refusal)
        } else if (session.writeSystemMemory(writes.offsets, writes.bytes)) {
            answer(id, ByteArray(0))
        } else {
            refuse(id, "the game does not answer")
        }
    }

    private suspend fun answerRom(
        id: Int,
        start: Long,
        size: Int,
    ) {
        try {
            val bytes =
                withContext(Dispatchers.IO) {
                    RandomAccessFile(rom, "r").use {
                        it.seek(start)
                        ByteArray(size).also { bytes -> it.readFully(bytes) }
                    }
                }
            answer(id, bytes)
        } catch (e: IOException) {
            Log.w(TAG, "Panel ${pack.fileName}: cannot read the ROM", e)
            refuse(id, "outside the ROM")
        }
    }

    private fun rangesOf(message: JSONObject): List<Pair<Long, Int>> {
        val given = message.getJSONArray("ranges")
        require(given.length() <= MAX_RANGES) { "$MAX_RANGES ranges at most" }
        val ranges = mutableListOf<Pair<Long, Int>>()
        for (index in 0 until given.length()) {
            val range = given.getJSONArray(index)
            val address = java.lang.Long.decode(range.getString(0))
            val size = range.getInt(1)
            val inside =
                address >= area.start && size > 0 && size <= area.size && address + size <= area.start + area.size
            require(inside) { "outside the memory: ${range.getString(0)}" }
            ranges += address to size
        }
        require(ranges.sumOf { it.second } <= area.size) { "too much memory in one call" }
        return ranges
    }

    private fun gather(
        ranges: List<Pair<Long, Int>>,
        memory: ByteArray,
    ): ByteArray =
        ranges.map { (address, size) -> consoleBytes(area, memory, address, size) }.reduceOrNull(ByteArray::plus)
            ?: ByteArray(0)

    /** One copy of the memory serves every watch due, so that they all see the same frame. */
    private suspend fun serveWatches() {
        while (true) {
            delay(1_000L / MAX_RATE)
            val now = System.nanoTime()
            val due = watches.filterValues { it.nextAt <= now }
            if (!running || due.isEmpty()) {
                continue
            }
            val frame = session.pictureCount()?.pictures ?: continue
            val memory = session.systemMemory() ?: continue
            for ((id, watch) in due) {
                watch.nextAt = now + watch.everyNanos
                val bytes = gather(watch.ranges, memory)
                if (!bytes.contentEquals(watch.last)) {
                    watch.last = bytes
                    send(JSONObject().put("watch", id).put("frame", frame).put("data", encoded(bytes)))
                }
            }
        }
    }

    private fun encoded(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)

    private fun answer(
        id: Int,
        bytes: ByteArray,
    ) = send(JSONObject().put("answer", id).put("data", encoded(bytes)))

    private fun refuse(
        id: Int,
        reason: String,
    ) {
        Log.w(TAG, "Panel ${pack.fileName}: $reason")
        send(JSONObject().put("answer", id).put("error", reason))
    }

    private fun send(message: JSONObject) {
        port?.postMessage(WebMessage(message.toString()))
    }
}
