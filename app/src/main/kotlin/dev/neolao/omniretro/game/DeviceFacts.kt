package dev.neolao.omniretro.game

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.hardware.display.DisplayManager
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.view.Display
import androidx.core.content.pm.PackageInfoCompat
import dev.neolao.omniretro.report.DeviceInfo
import dev.neolao.omniretro.ui.SYSTEM_NAMES
import java.util.Locale

/** The phone and the app version, as the report states them. */
fun deviceInfo(context: Context): DeviceInfo {
    val info = context.packageManager.getPackageInfo(context.packageName, 0)
    val appVersion = "${info.versionName.orEmpty()} (${PackageInfoCompat.getLongVersionCode(info)})"
    var chip: String? = null
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && Build.SOC_MODEL != Build.UNKNOWN) {
        chip = Build.SOC_MODEL
    }
    var processKind = "32-bit"
    if (android.os.Process.is64Bit()) {
        processKind = "64-bit"
    }
    return DeviceInfo(
        appVersion,
        "${Build.MANUFACTURER} ${Build.MODEL}",
        chip,
        "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
        processKind,
    )
}

/** The console name in English: the report is written in English whatever language the app shows. */
fun englishSystemName(
    context: Context,
    system: String,
): String {
    val name = SYSTEM_NAMES[system] ?: return system
    val english = Configuration(context.resources.configuration)
    english.setLocale(Locale.ENGLISH)
    return context.createConfigurationContext(english).getString(name)
}

/** The battery temperature in degrees; null when Android gives none. */
fun batteryCelsius(context: Context): Float? {
    val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    if (battery == null || !battery.hasExtra(BatteryManager.EXTRA_TEMPERATURE)) {
        return null
    }
    return battery.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f
}

fun batterySaverOn(context: Context): Boolean = context.getSystemService(PowerManager::class.java).isPowerSaveMode

fun screenRefreshRateHz(context: Context): Float =
    context.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY).refreshRate

/** The thermal status of the phone; null before Android 10, which has none. */
fun thermalStatus(context: Context): Int? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
        return null
    }
    return context.getSystemService(PowerManager::class.java).currentThermalStatus
}
