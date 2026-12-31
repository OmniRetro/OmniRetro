package dev.neolao.omniretro.companion

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.webkit.ConsoleMessage
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebMessage
import android.webkit.WebMessagePort
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.annotation.RequiresApi
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import java.io.ByteArrayInputStream

private const val LOG_TAG = "Companion"

/** A name that never exists on the network. */
private const val HOST = "companion.invalid"
private const val API_FILE = "game.js"
private const val SCRIPT_TYPE = "text/javascript"

// The sandbox gives the page an origin of its own, and scripts come only from the files of the companion.
private const val POLICY =
    "sandbox allow-scripts; default-src 'self' data: blob:; script-src 'self'; style-src 'self' 'unsafe-inline'; " +
        "object-src 'none'; frame-src 'none'; form-action 'none'; base-uri 'none'"

// The policy does not cover WebRTC, which reaches the network. The web view runs this before anything of a page, frames
// included: written at the start of the scripts of the companion, they could undo it.
private const val NO_WEBRTC =
    "for(const n of['RTCPeerConnection','webkitRTCPeerConnection'])Object.defineProperty(globalThis,n,{value:undefined});"

private val HEADERS =
    mapOf(
        "Content-Security-Policy" to POLICY,
        "X-DNS-Prefetch-Control" to "off",
        "X-Content-Type-Options" to "nosniff",
        // In the sandbox the page has no origin: without this it could not load its own files.
        "Access-Control-Allow-Origin" to "*",
    )

private val TYPES =
    mapOf(
        "html" to "text/html",
        "js" to SCRIPT_TYPE,
        "mjs" to SCRIPT_TYPE,
        "css" to "text/css",
        "json" to "application/json",
        "svg" to "image/svg+xml",
        "png" to "image/png",
        "jpg" to "image/jpeg",
        "jpeg" to "image/jpeg",
        "gif" to "image/gif",
        "webp" to "image/webp",
        "woff2" to "font/woff2",
    )

/**
 * The page of a companion, written by a stranger: it gets the [files] of the companion and the messages of its port,
 * nothing else. Creating it throws a [RuntimeException] on a device whose web view is missing, disabled or too old to
 * keep the page off the network.
 */
class CompanionView(
    context: Context,
    private val files: Map<String, ByteArray>,
    /** The first message to the page, which comes with its port. */
    private val hello: String,
    private val onMessage: (String) -> Unit,
    /** The page crashed: the view must not be used any more, only closed. */
    private val onGone: () -> Unit,
) {
    private val apiFile = context.assets.open("companion/$API_FILE").use { it.readBytes() }
    private var port: WebMessagePort? = null

    /** Sent before the page was there to get them. */
    private val waiting = mutableListOf<String>()
    val web: WebView = newWebView(context)

    init {
        web.loadUrl("https://$HOST/$COMPANION_PAGE")
    }

    fun send(message: String) {
        val open = port
        if (open == null) {
            waiting += message
            return
        }
        open.postMessage(WebMessage(message))
    }

    fun close() {
        port?.close()
        port = null
        web.destroy()
    }

    // The page needs JavaScript; what it can reach is in the header of the file.
    @SuppressLint("SetJavaScriptEnabled")
    private fun newWebView(context: Context): WebView =
        WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.blockNetworkLoads = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.setGeolocationEnabled(false)
            setBackgroundColor(Color.BLACK)
            // The gamepad stays with the game.
            isFocusable = false
            webViewClient = client()
            webChromeClient = consoleToLog()
            try {
                takeWebRtcAway(this)
            } catch (e: RuntimeException) {
                destroy()
                throw e
            }
        }

    private fun takeWebRtcAway(web: WebView) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            throw UnsupportedOperationException("The web view is too old to take WebRTC away from a page")
        }
        WebViewCompat.addDocumentStartJavaScript(web, NO_WEBRTC, setOf("*"))
    }

    private fun consoleToLog() =
        object : WebChromeClient() {
            override fun onConsoleMessage(message: ConsoleMessage): Boolean {
                Log.i(LOG_TAG, "${message.message()} (${message.sourceId()}, line ${message.lineNumber()})")
                return true
            }
        }

    private fun client() =
        object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest,
            ) = true

            // Called on a thread of the web view.
            override fun shouldInterceptRequest(
                view: WebView,
                request: WebResourceRequest,
            ): WebResourceResponse = answerTo(request.url)

            override fun onPageFinished(
                view: WebView,
                url: String,
            ) = connect()

            // Without this answer Android stops the whole game process.
            @RequiresApi(Build.VERSION_CODES.O)
            override fun onRenderProcessGone(
                view: WebView,
                detail: RenderProcessGoneDetail,
            ): Boolean {
                Log.w(LOG_TAG, "The page is gone, crash: ${detail.didCrash()}")
                onGone()
                return true
            }
        }

    private fun answerTo(url: Uri): WebResourceResponse {
        val path = url.path.orEmpty().removePrefix("/")
        var bytes: ByteArray? = null
        if (url.scheme == "https" && url.host == HOST) {
            bytes = fileAt(path)
        }
        if (bytes == null) {
            Log.w(LOG_TAG, "Refused: $url")
            val nothing = ByteArrayInputStream(ByteArray(0))
            return WebResourceResponse("text/plain", "utf-8", 404, "Not in the companion", emptyMap(), nothing)
        }
        val type = TYPES[path.substringAfterLast('.').lowercase()] ?: "application/octet-stream"
        return WebResourceResponse(type, "utf-8", 200, "OK", HEADERS, ByteArrayInputStream(bytes))
    }

    private fun fileAt(path: String): ByteArray? {
        if (path == API_FILE) {
            return apiFile
        }
        return files[path]
    }

    private fun connect() {
        if (port != null) {
            return
        }
        val (ours, theirs) = web.createWebMessageChannel()
        ours.setWebMessageCallback(
            object : WebMessagePort.WebMessageCallback() {
                override fun onMessage(
                    port: WebMessagePort,
                    message: WebMessage,
                ) = onMessage(message.data.orEmpty())
            },
            Handler(Looper.getMainLooper()),
        )
        port = ours
        // A page in the sandbox has no origin to name.
        web.postWebMessage(WebMessage(hello, arrayOf(theirs)), Uri.EMPTY)
        waiting.forEach { send(it) }
        waiting.clear()
    }
}
