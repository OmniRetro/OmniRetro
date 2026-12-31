package dev.neolao.omniretro.theme

import android.content.res.AssetManager

private const val THEMES_DIR = "themes"
private const val THEME_FILE = "theme.json"

/** The themes shipped with the app, in the order Settings lists them. */
val BUILT_IN_THEME_IDS = listOf("bedroom")

fun loadBuiltInThemes(assets: AssetManager): List<Theme> =
    BUILT_IN_THEME_IDS.map { id ->
        val text = assets.open("${themeDir(id)}/$THEME_FILE").use { it.readBytes().decodeToString() }
        parseTheme(id, text)
    }

/** The folder of the theme [id] in the assets. */
fun themeDir(id: String): String = "$THEMES_DIR/$id"

/** The address the image loader reads [file] of the theme [id] at. */
fun themeAddress(
    id: String,
    file: String,
): String = "file:///android_asset/${themeDir(id)}/$file"

/** The address the image loader reads the preview of the look [id] at. */
fun previewAddress(id: String): String = themeAddress(id, "preview.webp")
