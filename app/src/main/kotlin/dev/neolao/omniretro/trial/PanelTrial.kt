package dev.neolao.omniretro.trial

import android.annotation.SuppressLint
import android.net.Uri
import android.os.Build
import android.os.Debug
import android.util.Base64
import android.util.Log
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebMessage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import dev.neolao.omniretro.touch.Rect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.random.Random

/** Trial only (item 114), never merged: what an HTML panel costs beside a game. */
private const val STEP_MILLIS = 30_000L

// The tag the performance report keeps.
private const val TAG = "libretrodroid"

enum class PanelStep(
    val label: String,
    val updatesPerSecond: Int,
) {
    None("no panel", 0),
    Slow("panel 10/s", 10),
    Fast("panel 60/s", 60),
}

private var suffixSet = false

/** The step in force: it changes every 30 seconds while [recording], none otherwise. */
@Composable
fun panelStep(recording: Boolean): PanelStep {
    var index by remember(recording) { mutableIntStateOf(0) }
    LaunchedEffect(recording) {
        while (recording) {
            delay(STEP_MILLIS)
            index += 1
        }
    }
    return PanelStep.entries[index % PanelStep.entries.size]
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun TrialPanel(
    step: PanelStep,
    place: Rect,
) {
    if (step == PanelStep.None) {
        return
    }
    var page by remember { mutableStateOf<WebView?>(null) }
    AndroidView(
        factory = { context ->
            if (!suffixSet && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                WebView.setDataDirectorySuffix("game")
            }
            suffixSet = true
            val web = WebView(context)
            web.apply {
                settings.javaScriptEnabled = true
                settings.blockNetworkLoads = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                isFocusable = false
                webViewClient =
                    object : WebViewClient() {
                        override fun onPageFinished(
                            view: WebView,
                            url: String,
                        ) {
                            page = view
                        }
                    }
                webChromeClient =
                    object : WebChromeClient() {
                        override fun onConsoleMessage(message: ConsoleMessage): Boolean {
                            Log.w(TAG, "Panel: ${message.message()}")
                            return true
                        }
                    }
                val html =
                    context.assets
                        .open("trial/panel.html")
                        .bufferedReader()
                        .use { it.readText() }
                loadDataWithBaseURL("https://panel.invalid/", html, "text/html", "utf-8", null)
            }
            // A WebView alone draws its background over the whole window.
            FrameLayout(context).apply {
                clipChildren = true
                addView(
                    web,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT,
                    ),
                )
            }
        },
        modifier =
            Modifier
                .offset(place.left.dp, place.top.dp)
                .size(place.width.dp, place.height.dp)
                .clipToBounds(),
        onRelease = {
            page = null
            val web = it.getChildAt(0) as WebView
            it.removeAllViews()
            web.destroy()
        },
    )
    val ready = page
    LaunchedEffect(ready, step) {
        if (ready == null) {
            return@LaunchedEffect
        }
        val version = if (Build.VERSION.SDK_INT >= 26) WebView.getCurrentWebViewPackage()?.versionName else "?"
        Log.w(TAG, "Panel: ${step.label}, WebView $version, game process ${Debug.getPss() / 1024} MB")
        val memory = Random.nextBytes(65_536)
        var next = System.nanoTime()
        while (true) {
            val text =
                withContext(Dispatchers.Default) {
                    Random.nextBytes(memory, 0, 64)
                    Base64.encodeToString(memory, Base64.NO_WRAP)
                }
            ready.postWebMessage(WebMessage(text), Uri.EMPTY)
            next += 1_000_000_000L / step.updatesPerSecond
            delay(((next - System.nanoTime()) / 1_000_000).coerceAtLeast(1))
        }
    }
}

/** Under the picture in portrait, on the right in landscape; the touch controls are drawn over it. */
fun panelPlace(
    content: Rect,
    picture: Rect,
): Rect {
    if (content.width > content.height) {
        return Rect(content.width * 0.68f, 0f, content.width, content.height)
    }
    val top = picture.bottom.coerceAtMost(content.height * 0.7f)
    return Rect(0f, top, content.width, top + content.height * 0.28f)
}
