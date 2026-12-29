package dev.neolao.omniretro.report

import java.io.IOException
import java.io.StringReader
import java.io.StringWriter
import java.util.Properties

private const val LAUNCH_ID = "launch_id"
private const val LAUNCHED_AT = "launched_at"
private const val ENGINE_NAME = "engine_name"
private const val ENGINE_VERSION = "engine_version"
private const val LIBRARY_FILE = "library_file"
private const val API_USED = "graphics_api_used"
private const val API_CHOSEN = "graphics_api_chosen"
private const val PICTURE = "picture"
private const val REWIND = "rewind"
private const val REFRESH_RATE = "refresh_rate_hz"
private const val FRAME_RATE = "announced_frames_per_second"
private const val OPTION_COUNT = "option_count"
private const val OPTION_LABEL = "option_label_"
private const val OPTION_KEY = "option_key_"
private const val OPTION_VALUE = "option_value_"

/**
 * What the game process knew about itself while it lived, for the crash report: the process is dead when the report is
 * written. A fact not known yet is null.
 */
data class GameFacts(
    val launchId: String,
    /** Wall clock time of the launch, in milliseconds. */
    val launchedAtMillis: Long,
    val engineName: String? = null,
    val engineVersion: String? = null,
    val libraryFile: String? = null,
    val graphicsApiUsed: String? = null,
    val graphicsApiChosen: String? = null,
    val picture: String? = null,
    val rewindOn: Boolean? = null,
    val refreshRateHz: Float? = null,
    val announcedFramesPerSecond: Double? = null,
    val options: List<ChangedOption> = emptyList(),
)

fun factsText(facts: GameFacts): String {
    val properties = Properties()
    properties.setProperty(LAUNCH_ID, facts.launchId)
    properties.setProperty(LAUNCHED_AT, facts.launchedAtMillis.toString())
    putText(properties, ENGINE_NAME, facts.engineName)
    putText(properties, ENGINE_VERSION, facts.engineVersion)
    putText(properties, LIBRARY_FILE, facts.libraryFile)
    putText(properties, API_USED, facts.graphicsApiUsed)
    putText(properties, API_CHOSEN, facts.graphicsApiChosen)
    putText(properties, PICTURE, facts.picture)
    putText(properties, REWIND, facts.rewindOn?.toString())
    putText(properties, REFRESH_RATE, facts.refreshRateHz?.toString())
    putText(properties, FRAME_RATE, facts.announcedFramesPerSecond?.toString())
    properties.setProperty(OPTION_COUNT, facts.options.size.toString())
    for ((position, option) in facts.options.withIndex()) {
        properties.setProperty(OPTION_LABEL + position, onOneLine(option.label))
        properties.setProperty(OPTION_KEY + position, onOneLine(option.key))
        properties.setProperty(OPTION_VALUE + position, onOneLine(option.value))
    }
    val writer = StringWriter()
    properties.store(writer, null)
    return writer.toString()
}

private fun putText(
    properties: Properties,
    key: String,
    value: String?,
) {
    if (value != null) {
        properties.setProperty(key, onOneLine(value))
    }
}

/** The facts of [text] when they are those of the launch [launchId] and readable, else null. */
fun parseFacts(
    text: String,
    launchId: String,
): GameFacts? {
    val properties = Properties()
    try {
        properties.load(StringReader(text))
    } catch (_: IOException) {
        return null
    } catch (_: IllegalArgumentException) {
        return null
    }
    val launchedAt = properties.getProperty(LAUNCHED_AT)?.toLongOrNull()
    if (properties.getProperty(LAUNCH_ID) != launchId || launchedAt == null) {
        return null
    }
    val options = mutableListOf<ChangedOption>()
    val count = properties.getProperty(OPTION_COUNT)?.toIntOrNull() ?: 0
    for (position in 0 until count) {
        val label = properties.getProperty(OPTION_LABEL + position)
        val key = properties.getProperty(OPTION_KEY + position)
        val value = properties.getProperty(OPTION_VALUE + position)
        if (label != null && key != null && value != null) {
            options.add(ChangedOption(label, key, value))
        }
    }
    return GameFacts(
        launchId,
        launchedAt,
        properties.getProperty(ENGINE_NAME),
        properties.getProperty(ENGINE_VERSION),
        properties.getProperty(LIBRARY_FILE),
        properties.getProperty(API_USED),
        properties.getProperty(API_CHOSEN),
        properties.getProperty(PICTURE),
        properties.getProperty(REWIND)?.toBooleanStrictOrNull(),
        properties.getProperty(REFRESH_RATE)?.toFloatOrNull(),
        properties.getProperty(FRAME_RATE)?.toDoubleOrNull(),
        options,
    )
}
