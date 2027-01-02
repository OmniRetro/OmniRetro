package dev.neolao.omniretro.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ThemeTest {
    private val text = ThemeText(mapOf("en" to "Open", "fr" to "Ouvrir", "pt-BR" to "Abrir"))
    private val wood =
        ThemeSetting(
            "wood",
            text,
            listOf(
                ThemeOption("walnut", text, mapOf("wood" to "brown")),
                ThemeOption("ebony", text, mapOf("wood" to "black")),
            ),
        )

    private fun themeWith(vararg settings: ThemeSetting): Theme =
        parseTheme("trial", java.io.File("src/main/assets/themes/bedroom/theme.json").readText())
            .copy(dressing = mapOf("wood" to "none", "wall" to "green"), settings = settings.toList())

    @Test
    fun `gives a text in the language and country asked`() = assertEquals("Abrir", text.of("pt-BR"))

    @Test
    fun `gives a text in the language when its country has none`() = assertEquals("Ouvrir", text.of("fr-CA"))

    @Test
    fun `gives a text in English when the language has none`() = assertEquals("Open", text.of("nl-NL"))

    @Test
    fun `wears the first option of a setting never chosen`() {
        val worn = themeWith(wood).dressingWith { null }

        assertEquals(mapOf("wood" to "brown", "wall" to "green"), worn)
    }

    @Test
    fun `wears the option stored for a setting`() {
        assertEquals("black", themeWith(wood).dressingWith { "ebony" }["wood"])
    }

    @Test
    fun `wears the first option when the stored one is gone`() {
        assertEquals("brown", themeWith(wood).dressingWith { "pine" }["wood"])
    }

    @Test
    fun `keeps its own dressing without a setting`() {
        assertEquals("none", themeWith().dressingWith { "ebony" }["wood"])
    }

    @Test
    fun `gives the default theme to a player who never chose one`() {
        assertEquals(DEFAULT_THEME_ID, chosenTheme(builtInThemes(), null)?.id)
    }

    @Test
    fun `gives the theme chosen`() {
        assertEquals("magazine", chosenTheme(builtInThemes(), "magazine")?.id)
    }

    @Test
    fun `gives no theme to a player who chose the Classic look`() {
        assertNull(chosenTheme(builtInThemes(), CLASSIC_ID))
    }

    @Test
    fun `gives the default theme when the chosen one is gone`() {
        assertEquals(DEFAULT_THEME_ID, chosenTheme(builtInThemes(), "removed")?.id)
    }

    @Test
    fun `fetches no picture nor video of a game being played for the default theme`() {
        assertEquals(emptyList<Any>(), playedMediaOf(chosenTheme(builtInThemes(), null)))
    }
}
