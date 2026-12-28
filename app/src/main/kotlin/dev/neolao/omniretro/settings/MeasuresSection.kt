package dev.neolao.omniretro.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import dev.neolao.omniretro.R
import dev.neolao.omniretro.ui.SwitchRow

/** The switch that shows the measurements over a game. */
@Composable
fun MeasuresSection() {
    val settings = Settings(LocalContext.current)
    var showMeasures by remember { mutableStateOf(settings.showMeasures) }
    SwitchRow(
        label = stringResource(R.string.settings_measures),
        checked = showMeasures,
        onCheckedChange = {
            showMeasures = it
            settings.showMeasures = it
        },
        description = stringResource(R.string.settings_measures_description),
    )
}
