package dev.neolao.omniretro.settings

/** Which palette the Classic look uses: a fixed one, or the phone's. */
enum class Brightness(
    val id: String,
) {
    LIGHT("light"),
    DARK("dark"),
    AUTOMATIC("automatic"),
}

/** The brightness stored as [id]; automatic for a missing or unknown one. */
fun brightnessOf(id: String?): Brightness = Brightness.entries.firstOrNull { it.id == id } ?: Brightness.AUTOMATIC

/** Whether [choice] gives the dark palette, [systemIsDark] being the phone's dark mode. */
fun isDark(
    choice: Brightness,
    systemIsDark: Boolean,
): Boolean =
    when (choice) {
        Brightness.LIGHT -> false
        Brightness.DARK -> true
        Brightness.AUTOMATIC -> systemIsDark
    }
