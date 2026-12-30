package dev.neolao.omniretro.settings

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import dev.neolao.omniretro.R
import dev.neolao.omniretro.rom.ARCADE_SYSTEM
import dev.neolao.omniretro.rom.screenOf
import dev.neolao.omniretro.touch.dsLayoutOfPadId
import dev.neolao.omniretro.touch.touchPadIdsOf
import dev.neolao.omniretro.touch.verticalPadId
import dev.neolao.omniretro.ui.AppButton
import dev.neolao.omniretro.ui.ButtonKind
import dev.neolao.omniretro.ui.GroupSubtitle
import dev.neolao.omniretro.ui.SettingsGroup
import dev.neolao.omniretro.ui.systemName

/** The default touch profile of [system], one per orientation (and per screen layout on a Nintendo DS or 3DS); a change is saved at once. */
@Composable
fun TouchProfilesSection(system: String) {
    if (screenOf(system) == null) {
        return
    }
    val context = LocalContext.current
    val profiles = remember { touchProfiles(context) }
    SettingsGroup(stringResource(R.string.settings_touch_profiles, systemName(system))) {
        val landscapeLabel = stringResource(R.string.settings_orientation_landscape)
        val portraitLabel = stringResource(R.string.settings_orientation_portrait)
        for (padId in touchPadIdsOf(system)) {
            val padLabel = padLabelOf(system, padId)
            var landscapeTitle = landscapeLabel
            var portraitTitle = portraitLabel
            if (padLabel != null) {
                landscapeTitle = stringResource(R.string.settings_touch_profiles_pad, padLabel, landscapeLabel)
                portraitTitle = stringResource(R.string.settings_touch_profiles_pad, padLabel, portraitLabel)
            }
            OrientationProfiles(landscapeTitle, system, padId, landscape = true, profiles)
            OrientationProfiles(portraitTitle, system, padId, landscape = false, profiles)
        }
    }
}

/** What tells the pad [padId] of [system] from the others of the console; null for the console's own pad. */
@Composable
private fun padLabelOf(
    system: String,
    padId: String,
): String? {
    val layout = dsLayoutOfPadId(system, padId)
    if (layout != null) {
        return dsLayoutLabel(layout)
    }
    if (padId != verticalPadId(system)) {
        return null
    }
    if (system == ARCADE_SYSTEM) {
        return stringResource(R.string.touch_edit_vertical_games)
    }
    return stringResource(R.string.touch_edit_held_vertically)
}

@Composable
private fun OrientationProfiles(
    title: String,
    system: String,
    padId: String,
    landscape: Boolean,
    profiles: TouchProfiles,
) {
    val context = LocalContext.current
    val list = remember { profiles.list(padId, landscape) }
    var defaultId by remember { mutableStateOf(profiles.defaultId(padId, landscape)) }
    GroupSubtitle(title)
    for (profile in list) {
        val editDescription = stringResource(R.string.touch_edit_open_description, profile.name, title)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Choice(
                label = profile.name,
                selected = profile.id == defaultId,
                onClick = {
                    defaultId = profile.id
                    profiles.setDefault(padId, landscape, profile.id)
                },
                modifier = Modifier.weight(1f),
            )
            AppButton(
                ButtonKind.Text,
                onClick = {
                    context.startActivity(TouchEditorActivity.intent(context, system, padId, landscape, profile.id))
                },
                modifier = Modifier.semantics { contentDescription = editDescription },
            ) { Text(stringResource(R.string.touch_edit_open)) }
        }
    }
}
