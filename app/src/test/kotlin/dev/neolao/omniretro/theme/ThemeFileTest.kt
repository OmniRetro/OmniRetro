package dev.neolao.omniretro.theme

import org.json.JSONException
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ThemeFileTest {
    private val bedroom = File("src/main/assets/themes/bedroom/theme.json").readText()

    private fun changed(change: JSONObject.() -> Unit): String = JSONObject(bedroom).apply(change).toString()

    private fun failure(text: String): String =
        assertThrows(JSONException::class.java) { parseTheme("trial", text) }.message.orEmpty()

    @Test
    fun `reads a theme with its staging, colours, texts and settings`() {
        val theme = parseTheme("bedroom", bedroom)

        assertEquals("bedroom", theme.id)
        assertEquals(Staging.Bedroom, theme.staging)
        assertEquals("La chambre", theme.name.of("fr"))
        assertEquals(0xFF1B110C, theme.palette.background)
        assertEquals("Insert and play", theme.texts.getValue("play").of("en"))
        assertEquals(listOf("wood", "wall", "screen", "sound"), theme.settings.map { it.id })
    }

    @Test
    fun `refuses another version of the format`() {
        assertEquals("format 2 is not 1", failure(changed { put("format", 2) }))
    }

    @Test
    fun `refuses a staging the app does not have`() {
        assertEquals("unknown staging spaceship", failure(changed { put("staging", "spaceship") }))
    }

    @Test
    fun `refuses a colour that is not one`() {
        assertEquals("red is not a colour", failure(changed { getJSONObject("colors").put("text", "red") }))
    }

    @Test
    fun `refuses a missing colour`() {
        assertTrue(failure(changed { getJSONObject("colors").remove("text") }).contains("text"))
    }

    @Test
    fun `refuses a text without English`() {
        assertEquals("a text has no English", failure(changed { getJSONObject("name").remove("en") }))
    }

    @Test
    fun `refuses a setting without an option`() {
        val text = changed { getJSONArray("settings").getJSONObject(0).put("options", org.json.JSONArray()) }

        assertEquals("a setting has no option", failure(text))
    }

    @Test
    fun `refuses what is not JSON`() {
        assertThrows(JSONException::class.java) { parseTheme("trial", "a theme") }
    }
}
