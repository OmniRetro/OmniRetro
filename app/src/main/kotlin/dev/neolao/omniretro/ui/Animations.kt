package dev.neolao.omniretro.ui

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/** Whether the system animator duration scale leaves animations on (0 turns them off). */
fun animationsEnabled(durationScale: Float): Boolean = durationScale > 0f

/** Whether the phone lets the app animate. */
@Composable
fun rememberAnimationsOn(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        val durationScale =
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        animationsEnabled(durationScale)
    }
}
