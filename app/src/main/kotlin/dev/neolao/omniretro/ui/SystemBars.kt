package dev.neolao.omniretro.ui

import android.graphics.Color
import android.os.Build
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

// The androidx default scrim: below API 26 the system cannot draw dark navigation icons, so the bar gets this scrim.
private const val DARK_SCRIM = 0x801B1B1B.toInt()

/** Draws behind the system bars and picks their icon colour for the [dark] or light theme. */
@Composable
fun EdgeToEdgeBars(dark: Boolean) {
    val activity = LocalContext.current as ComponentActivity
    SideEffect { activity.showBars(dark) }
}

/** The system bars over a page of its own colours, light on a [darkPage]; those of a look that [isDark] come back after it. */
@Composable
fun BarsOver(
    darkPage: Boolean,
    isDark: Boolean,
) {
    val activity = LocalContext.current as ComponentActivity
    SideEffect { activity.showBars(darkPage) }
    DisposableEffect(isDark) { onDispose { activity.showBars(isDark) } }
}

private fun ComponentActivity.showBars(dark: Boolean) {
    var style = SystemBarStyle.light(Color.TRANSPARENT, DARK_SCRIM)
    if (dark) {
        style = SystemBarStyle.dark(Color.TRANSPARENT)
    }
    enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
}

/** An activity whose system bars are hidden and come back with a swipe, as on the game screen. */
abstract class HiddenBarsActivity : ComponentActivity() {
    // Leaving for Home or opening the keyboard brings the bars back.
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            hideSystemBars()
        }
    }

    protected fun hideSystemBars() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            // Before Android 11, the stable layout flag set by edge-to-edge keeps the hidden bars' room in the insets.
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility =
                window.decorView.systemUiVisibility and View.SYSTEM_UI_FLAG_LAYOUT_STABLE.inv()
        }
    }
}
