package dev.neolao.omniretro.options

import org.junit.Assert.assertEquals
import org.junit.Test

class ThreeDsLanguageTest {
    @Test
    fun `each language the core knows is named as the core spells it`() {
        val expected =
            mapOf(
                "en-US" to "English",
                "ja" to "Japanese",
                "fr-CA" to "French",
                "es-MX" to "Spanish",
                "de" to "German",
                "it" to "Italian",
                "nl-BE" to "Dutch",
                "pt-BR" to "Portuguese",
                "ru" to "Russian",
                "ko" to "Korean",
            )
        assertEquals(expected, expected.keys.associateWith { threeDsLanguageOf(it) })
    }

    @Test
    fun `Chinese is traditional for a traditional script or the regions that write it, simplified otherwise`() {
        assertEquals("Traditional Chinese", threeDsLanguageOf("zh-Hant"))
        assertEquals("Traditional Chinese", threeDsLanguageOf("zh-TW"))
        assertEquals("Traditional Chinese", threeDsLanguageOf("zh-HK"))
        assertEquals("Traditional Chinese", threeDsLanguageOf("zh-Hant-MO"))
        assertEquals("Simplified Chinese", threeDsLanguageOf("zh-CN"))
        assertEquals("Simplified Chinese", threeDsLanguageOf("zh-Hans-SG"))
        assertEquals("Simplified Chinese", threeDsLanguageOf("zh"))
    }

    @Test
    fun `a language the core does not know is English`() {
        assertEquals("English", threeDsLanguageOf("sv"))
        assertEquals("English", threeDsLanguageOf("und"))
        assertEquals("English", threeDsLanguageOf(""))
    }
}
