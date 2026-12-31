package dev.neolao.omniretro.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.core.os.ConfigurationCompat

/** The text in the language of the app. */
@Composable
fun ThemeText.shown(): String {
    val locale = ConfigurationCompat.getLocales(LocalConfiguration.current)[0]
    if (locale == null) {
        return of(DEFAULT_LANGUAGE)
    }
    val tag = "${locale.language}-${locale.country}"
    return of(tag)
}
