package dev.neolao.omniretro.game

import dev.neolao.omniretro.display.DisplaySettings

/** The picture settings that cost speed, as the report names them: HD mode is a heavy shader. */
fun pictureText(
    display: DisplaySettings,
    hdCapable: Boolean,
): String {
    if (display.hdMode && hdCapable) {
        return "${display.filter.id}, HD ${display.hdQuality.id}"
    }
    return display.filter.id
}
