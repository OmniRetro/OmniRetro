package dev.neolao.omniretro.game

import com.swordfish.libretrodroid.Variable
import dev.neolao.omniretro.options.CoreOption
import dev.neolao.omniretro.report.ChangedOption

/** The options with a value list whose [current] value is not the core's default, in the order the core declares them. */
fun changedOptions(
    declared: List<CoreOption>,
    current: Map<String, String>,
): List<ChangedOption> {
    val changed = mutableListOf<ChangedOption>()
    for (option in declared) {
        val value = current[option.key]
        if (option.editable && value != null && value != option.default) {
            changed.add(ChangedOption(option.label, option.key, value))
        }
    }
    return changed
}

private const val PICTURE_NAME = "Picture"

/** The current value of each variable the core gave, by key. */
fun currentValues(variables: Array<Variable>): Map<String, String> {
    val values = LinkedHashMap<String, String>()
    for (variable in variables) {
        val key = variable.key
        val value = variable.value
        if (key != null && value != null) {
            values[key] = value
        }
    }
    return values
}

/**
 * The settings whose change is told in a report, by name: each option with a value list the core gave a value for, as
 * "label (key)", then the picture.
 */
fun trackedSettings(
    declared: List<CoreOption>,
    current: Map<String, String>,
    picture: String,
): Map<String, String> {
    val tracked = LinkedHashMap<String, String>()
    for (option in declared) {
        val value = current[option.key]
        if (option.editable && value != null) {
            tracked["${option.label} (${option.key})"] = value
        }
    }
    tracked[PICTURE_NAME] = picture
    return tracked
}
