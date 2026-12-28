package dev.neolao.omniretro.game

import dev.neolao.omniretro.report.SettingChange

/** The changes between two looks at the settings, each with the second of play of the look that saw it. */
class SettingsChangeLog {
    private val seen = mutableListOf<SettingChange>()
    private var lastLook: Map<String, String>? = null

    val changes: List<SettingChange> get() = seen.toList()

    /** [settings] by name at [second]: the first look is the starting point, a setting missing from either look is skipped. */
    fun look(
        second: Int,
        settings: Map<String, String>,
    ) {
        val before = lastLook
        if (before != null) {
            for ((name, to) in settings) {
                val from = before[name]
                if (from != null && from != to) {
                    seen.add(SettingChange(second, name, from, to))
                }
            }
        }
        lastLook = settings.toMap()
    }
}
