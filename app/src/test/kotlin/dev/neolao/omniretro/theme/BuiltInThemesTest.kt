package dev.neolao.omniretro.theme

import dev.neolao.omniretro.rom.KNOWN_SYSTEMS
import dev.neolao.omniretro.ui.DarkPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

// The tests run in the app module directory.
private val ASSETS = File("src/main/assets")

fun builtInThemes(): List<Theme> =
    BUILT_IN_THEME_IDS.map { parseTheme(it, File(ASSETS, "${themeDir(it)}/theme.json").readText()) }

class BuiltInThemesTest {
    // The languages of the app: the folders of its texts, "pt-rBR" for "pt-BR".
    private val languages =
        File("src/main/res")
            .listFiles()
            .orEmpty()
            .filter { it.name.startsWith("values-") && File(it, "strings.xml").exists() }
            .map { it.name.removePrefix("values-").replace("-r", "-") }
            .toSet() + DEFAULT_LANGUAGE

    private fun textsOf(theme: Theme): List<ThemeText> {
        val settings = theme.settings.flatMap { setting -> listOf(setting.name) + setting.options.map { it.name } }
        return listOf(theme.name) + theme.texts.values + settings
    }

    @Test
    fun `every text of a theme exists in every language of the app`() {
        for (theme in builtInThemes()) {
            for (text in textsOf(theme)) {
                assertEquals("${theme.id}: $text", languages, text.byLanguage.keys)
            }
        }
    }

    @Test
    fun `every theme has its files and its preview, as the Classic look`() {
        for (theme in builtInThemes()) {
            val icon = theme.dressing["settingsIcon"]
            assertTrue(theme.id, icon == null || File(ASSETS, "${themeDir(theme.id)}/$icon").exists())
            assertTrue(theme.id, File(ASSETS, "${themeDir(theme.id)}/${theme.titleFont}").exists())
        }
        for (id in BUILT_IN_THEME_IDS + CLASSIC_ID) {
            assertTrue(id, File(ASSETS, "${themeDir(id)}/preview.webp").exists())
        }
    }

    @Test
    fun `every known system has a picture of its console, as the groups of games`() {
        val missing = (KNOWN_SYSTEMS + "recent" + "favorites").filterNot { File(ASSETS, "consoles/$it.webp").exists() }

        assertEquals(emptyList<String>(), missing)
    }

    @Test
    fun `the default theme has the dark palette of the app`() {
        assertEquals(DarkPalette, builtInThemes().first { it.id == DEFAULT_THEME_ID }.palette)
    }
}
