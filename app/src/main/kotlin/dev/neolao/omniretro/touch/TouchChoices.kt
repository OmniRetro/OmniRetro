package dev.neolao.omniretro.touch

/**
 * The actions a player can add as a button: the states ones need a core with states, rewind needs rewind on, the
 * screen switch needs a Nintendo DS or 3DS game drawing one screen ([oneScreen]).
 */
fun availableActions(
    statesSupported: Boolean,
    rewindEnabled: Boolean,
    oneScreen: Boolean,
): List<TouchAction> =
    TouchAction.entries.filter {
        when (it) {
            TouchAction.QuickSave, TouchAction.QuickLoad -> statesSupported
            TouchAction.Rewind -> rewindEnabled
            TouchAction.Screen -> oneScreen
            TouchAction.FastForward, TouchAction.Menu -> true
        }
    }

/** Whether [checked] buttons make a combination. */
fun isCombo(checked: Set<PadButton>): Boolean = checked.size >= 2

private const val START_SHORT = "ST"
private const val SELECT_SHORT = "SE"

/** What each button of a combination shows, in PadButton order (A, B, X, Y, L, R, L2, R2, Start, Select), Start and Select shortened to fit the circle. */
fun comboFaces(
    buttons: Set<PadButton>,
    system: String,
): List<ButtonFace> =
    buttons.sorted().map {
        when (it) {
            PadButton.Start -> ButtonFace.Text(START_SHORT)
            PadButton.Select -> ButtonFace.Text(SELECT_SHORT)
            else -> buttonFace(system, it)
        }
    }

/** The text on a combination button whose [faces] are all texts, its members joined by "+"; null when one is a symbol. */
fun comboText(faces: List<ButtonFace>): String? {
    val texts = faces.filterIsInstance<ButtonFace.Text>()
    if (texts.size < faces.size) {
        return null
    }
    return texts.joinToString("+") { it.text }
}

/** The short text or symbol on an action button; [quickSave] and [quickLoad] are the texts of the two states ones. */
fun actionLabel(
    action: TouchAction,
    quickSave: String,
    quickLoad: String,
): String =
    when (action) {
        TouchAction.QuickSave -> quickSave
        TouchAction.QuickLoad -> quickLoad
        TouchAction.FastForward -> "▶▶"
        TouchAction.Rewind -> "◀◀"
        TouchAction.Screen -> "▭"
        TouchAction.Menu -> "☰"
    }
