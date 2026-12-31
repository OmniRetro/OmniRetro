package dev.neolao.omniretro.settings

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import dev.neolao.omniretro.OmniRetroApplication
import dev.neolao.omniretro.theme.Theme
import dev.neolao.omniretro.theme.themeAddress
import dev.neolao.omniretro.theme.themeDir
import dev.neolao.omniretro.ui.Look
import dev.neolao.omniretro.ui.classicLook

private const val SETTINGS_ICON = "settingsIcon"

/** How the player wants the app to look. */
@Immutable
data class Appearance(
    val themes: List<Theme>,
    /** Null for the Classic look. */
    val theme: Theme?,
    /** Of the Classic look only. */
    val brightness: Brightness,
    /** The materials of the theme with the options chosen; empty for the Classic look. */
    val dressing: Map<String, String>,
)

/** The appearance the settings hold; a theme that is gone gives the Classic look. */
fun appearanceOf(context: Context): Appearance {
    val settings = Settings(context)
    val themes = (context.applicationContext as OmniRetroApplication).themes
    val themeId = settings.themeId
    val theme = themes.firstOrNull { it.id == themeId }
    var dressing = emptyMap<String, String>()
    if (theme != null) {
        dressing = theme.dressingWith { settings.themeOption(theme.id, it) }
    }
    return Appearance(themes, theme, settings.brightness, dressing)
}

/** The address of the icon the theme gives the settings, null for the one of the app. */
fun settingsIconOf(appearance: Appearance): String? {
    val file = appearance.dressing[SETTINGS_ICON]
    if (appearance.theme == null || file == null) {
        return null
    }
    return themeAddress(appearance.theme.id, file)
}

@Composable
fun rememberLook(appearance: Appearance): Look =
    rememberLookOf(appearance.theme, isDark(appearance.brightness, isSystemInDarkTheme()))

/** The look of the menus over a game: the theme's, else the dark Classic one. */
@Composable
fun rememberGameLook(appearance: Appearance): Look = rememberLookOf(appearance.theme, dark = true)

@Composable
private fun rememberLookOf(
    theme: Theme?,
    dark: Boolean,
): Look {
    val assets = LocalContext.current.assets
    return remember(theme, dark) {
        if (theme == null) {
            classicLook(dark)
        } else {
            val titleFont = FontFamily(Font("${themeDir(theme.id)}/${theme.titleFont}", assets))
            Look(theme.dark, theme.palette, titleFont, theme.corner)
        }
    }
}
