package dev.neolao.omniretro.options

import java.util.Locale

internal const val THREE_DS_LANGUAGE_OPTION = "citra_language_value"

private val TRADITIONAL_CHINESE_REGIONS = setOf("TW", "HK", "MO")

private val THREE_DS_LANGUAGES =
    mapOf(
        "en" to "English",
        "ja" to "Japanese",
        "fr" to "French",
        "es" to "Spanish",
        "de" to "German",
        "it" to "Italian",
        "nl" to "Dutch",
        "pt" to "Portuguese",
        "ru" to "Russian",
        "ko" to "Korean",
    )

/** The language of the 3DS core that speaks the language of [languageTag] (a BCP 47 tag); English when the core has none. */
fun threeDsLanguageOf(languageTag: String): String {
    val locale = Locale.forLanguageTag(languageTag)
    if (locale.language == "zh") {
        return chineseOf(locale)
    }
    return THREE_DS_LANGUAGES[locale.language] ?: "English"
}

private fun chineseOf(locale: Locale): String {
    if (locale.script == "Hant" || locale.country in TRADITIONAL_CHINESE_REGIONS) {
        return "Traditional Chinese"
    }
    return "Simplified Chinese"
}
