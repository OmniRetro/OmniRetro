package dev.neolao.omniretro.game

private const val SEPARATOR = " · "

/** The parts of the line over the game that exist, in order; the graphics API shows only along with a speed. */
fun measuresLine(
    recording: String?,
    api: String?,
    speed: String?,
): String {
    var shownApi = api
    if (speed == null) {
        shownApi = null
    }
    return listOfNotNull(recording, shownApi, speed).joinToString(SEPARATOR)
}
