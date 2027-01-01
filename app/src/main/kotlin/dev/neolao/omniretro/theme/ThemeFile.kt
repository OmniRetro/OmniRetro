package dev.neolao.omniretro.theme

import dev.neolao.omniretro.ui.Palette
import dev.neolao.omniretro.untrusted.jsonObjectOf
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** The version of the theme format this app reads. */
const val THEME_FORMAT = 1

private const val ON = "on"
private const val OPAQUE = 0xFF000000L
private const val HEX = 16
private val COLOR = Regex("#[0-9A-Fa-f]{6}")

/**
 * The theme [id] written in [text], a `theme.json`.
 * @throws JSONException naming what is missing or wrong
 */
fun parseTheme(
    id: String,
    text: String,
): Theme {
    val json = jsonObjectOf(text)
    val format = json.getInt("format")
    if (format != THEME_FORMAT) {
        throw JSONException("format $format is not $THEME_FORMAT")
    }
    val stagingId = json.getString("staging")
    val staging = Staging.entries.firstOrNull { it.id == stagingId }
    if (staging == null) {
        throw JSONException("unknown staging $stagingId")
    }
    return Theme(
        id = id,
        name = textOf(json.getJSONObject("name")),
        staging = staging,
        dark = json.getBoolean("dark"),
        palette = paletteOf(json.getJSONObject("colors")),
        corner = json.getInt("corner"),
        titleFont = json.getString("titleFont"),
        dressing = stringsOf(json.getJSONObject("dressing")),
        texts =
            json.getJSONObject("texts").let { texts ->
                texts.keyList().associateWith { textOf(texts.getJSONObject(it)) }
            },
        settings = json.getJSONArray("settings").objects().map(::settingOf),
    )
}

/**
 * The colour written `#RRGGBB`, as `0xFFRRGGBB`.
 * @throws JSONException when it is not one
 */
fun parseColor(text: String): Long {
    if (!COLOR.matches(text)) {
        throw JSONException("$text is not a colour")
    }
    return OPAQUE or text.drop(1).toLong(HEX)
}

/** Whether the switch [name] of a dressing is on. */
fun Map<String, String>.isOn(name: String): Boolean = this[name] == ON

private fun settingOf(json: JSONObject): ThemeSetting {
    val options = json.getJSONArray("options").objects().map(::optionOf)
    if (options.isEmpty()) {
        throw JSONException("a setting has no option")
    }
    return ThemeSetting(json.getString("id"), textOf(json.getJSONObject("name")), options)
}

private fun optionOf(json: JSONObject): ThemeOption =
    ThemeOption(json.getString("id"), textOf(json.getJSONObject("name")), stringsOf(json.getJSONObject("dressing")))

private fun textOf(json: JSONObject): ThemeText {
    val byLanguage = stringsOf(json)
    if (DEFAULT_LANGUAGE !in byLanguage) {
        throw JSONException("a text has no English")
    }
    return ThemeText(byLanguage)
}

private fun paletteOf(json: JSONObject): Palette {
    fun color(name: String): Long = parseColor(json.getString(name))
    return Palette(
        background = color("background"),
        surface = color("surface"),
        surfaceHigh = color("surfaceHigh"),
        text = color("text"),
        textMuted = color("textMuted"),
        border = color("border"),
        outline = color("outline"),
        primary = color("primary"),
        onPrimary = color("onPrimary"),
        primaryContainer = color("primaryContainer"),
        onPrimaryContainer = color("onPrimaryContainer"),
        focus = color("focus"),
        focusHalo = color("focusHalo"),
        error = color("error"),
        onError = color("onError"),
        success = color("success"),
        warning = color("warning"),
        info = color("info"),
        symbolCross = color("symbolCross"),
        symbolCircle = color("symbolCircle"),
        symbolSquare = color("symbolSquare"),
        symbolTriangle = color("symbolTriangle"),
    )
}

private fun stringsOf(json: JSONObject): Map<String, String> = json.keyList().associateWith { json.getString(it) }

private fun JSONObject.keyList(): List<String> = keys().asSequence().toList()

private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }
