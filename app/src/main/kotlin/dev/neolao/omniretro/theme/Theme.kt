package dev.neolao.omniretro.theme

import dev.neolao.omniretro.cover.GameMedia
import dev.neolao.omniretro.ui.Palette

/** A way to show the consoles and the games, built into the app; a theme picks one and dresses it. */
enum class Staging(
    val id: String,
    /** What it shows of a game being played, the preferred first; the next only stands in for one the game has not. */
    val played: List<GameMedia>,
) {
    /** The consoles in a row above the covers of the games of the chosen one, from still pictures only. */
    Grid("grid", emptyList()),

    /** Consoles on a shelf, the covers of the games on shelves beside a device of their days. */
    Bedroom("bedroom", listOf(GameMedia.Video, GameMedia.Screenshot)),

    /** Each console on the cover of an issue, its games on a contents page beside the cover and a photo of the chosen one. */
    Magazine("magazine", listOf(GameMedia.Video, GameMedia.Screenshot)),

    /** The consoles in slanted bands, then the games as the characters of a fighting game, the chosen one large beside them. */
    Selection("selection", listOf(GameMedia.Video, GameMedia.Screenshot)),
}

/** What [theme] shows of a game being played; nothing for the Classic look. */
fun playedMediaOf(theme: Theme?): List<GameMedia> = theme?.staging?.played.orEmpty()

/** The theme of a player who never chose one. */
const val DEFAULT_THEME_ID = "grid"

/** What is stored for the Classic look, which is no theme. */
const val CLASSIC_ID = "classic"

/** The theme of [themes] stored as [id], null for the Classic look; the default one when never chosen or gone. */
fun chosenTheme(
    themes: List<Theme>,
    id: String?,
): Theme? {
    if (id == CLASSIC_ID) {
        return null
    }
    return themes.firstOrNull { it.id == id } ?: themes.first { it.id == DEFAULT_THEME_ID }
}

/** The language every text of a theme exists in. */
const val DEFAULT_LANGUAGE = "en"

/** A text of a theme in several languages, by language tag ("fr", "pt-BR"). */
data class ThemeText(
    val byLanguage: Map<String, String>,
) {
    /** The text for the language [tag]: that language in its country, the language alone, else English. */
    fun of(tag: String): String {
        val exact = byLanguage[tag]
        if (exact != null) {
            return exact
        }
        val sameLanguage = byLanguage[tag.substringBefore('-')]
        if (sameLanguage != null) {
            return sameLanguage
        }
        return byLanguage.getValue(DEFAULT_LANGUAGE)
    }
}

/** One value of a [ThemeSetting]; [dressing] replaces the entries of the theme's own while it is chosen. */
data class ThemeOption(
    val id: String,
    val name: ThemeText,
    val dressing: Map<String, String>,
)

/** A setting a theme offers; its first option is the default. */
data class ThemeSetting(
    val id: String,
    val name: ThemeText,
    val options: List<ThemeOption>,
) {
    /** The option stored as [id]; the default for a missing or unknown one. */
    fun optionOf(id: String?): ThemeOption = options.firstOrNull { it.id == id } ?: options.first()
}

/** A look of the whole app, read from a theme file: a [staging] and what dresses it. */
data class Theme(
    val id: String,
    val name: ThemeText,
    val staging: Staging,
    /** Whether the icons of the system bars are light. */
    val dark: Boolean,
    val palette: Palette,
    /** The radius of the small corners, in dp. */
    val corner: Int,
    /** The font file of the titles, beside the theme file. */
    val titleFont: String,
    /** The materials of the staging, by the names it reads. */
    val dressing: Map<String, String>,
    /** The words the staging shows, by the names it reads. */
    val texts: Map<String, ThemeText>,
    val settings: List<ThemeSetting>,
) {
    /** The dressing with the option of each setting that [storedOption] gives for its id. */
    fun dressingWith(storedOption: (settingId: String) -> String?): Map<String, String> =
        settings.fold(dressing) { worn, setting -> worn + setting.optionOf(storedOption(setting.id)).dressing }
}
