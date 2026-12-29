package dev.neolao.omniretro.game

// The values of PowerManager.THERMAL_STATUS_*, from NONE (0) to SHUTDOWN (6).
private val STATUS_NAMES = listOf("none", "light", "moderate", "severe", "critical", "emergency", "shutdown")

fun thermalStatusName(status: Int): String = STATUS_NAMES.getOrNull(status) ?: "status $status"

class HighestThermalStatus {
    private var highest: Int? = null

    fun record(status: Int) {
        val seen = highest
        if (seen == null || status > seen) {
            highest = status
        }
    }

    /** The name of the highest status; null when none was seen. */
    fun name(): String? {
        val status = highest ?: return null
        return thermalStatusName(status)
    }
}
