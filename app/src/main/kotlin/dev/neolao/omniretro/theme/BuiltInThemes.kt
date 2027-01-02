package dev.neolao.omniretro.theme

import android.content.res.AssetManager
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily

private const val THEMES_DIR = "themes"
private const val THEME_FILE = "theme.json"

/** The themes shipped with the app, in the order Settings lists them. */
val BUILT_IN_THEME_IDS = listOf(DEFAULT_THEME_ID, "bedroom", "magazine", "selection")

fun loadBuiltInThemes(assets: AssetManager): List<Theme> =
    BUILT_IN_THEME_IDS.map { id ->
        val text = assets.open("${themeDir(id)}/$THEME_FILE").use { it.readBytes().decodeToString() }
        parseTheme(id, text)
    }

/** The folder of the theme [id] in the assets. */
fun themeDir(id: String): String = "$THEMES_DIR/$id"

/** The font in [file] of the theme [id]. */
fun themeFont(
    id: String,
    file: String,
    assets: AssetManager,
): FontFamily = FontFamily(Font("${themeDir(id)}/$file", assets))

/** The address the image loader reads the asset at [path] at. */
fun assetAddress(path: String): String = "file:///android_asset/$path"

/** The address the image loader reads [file] of the theme [id] at. */
fun themeAddress(
    id: String,
    file: String,
): String = assetAddress("${themeDir(id)}/$file")

/** The address the image loader reads the preview of the look [id] at. */
fun previewAddress(id: String): String = themeAddress(id, "preview.webp")
