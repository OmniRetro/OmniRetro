package dev.neolao.omniretro.home

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import dev.neolao.omniretro.R
import dev.neolao.omniretro.ui.focusRing

/** The way to the settings; [icon] is the address of the theme's own icon, null for the one of the app. */
class SettingsAccess(
    val icon: String?,
    val onOpen: () -> Unit,
)

@Composable
fun SettingsButton(
    settings: SettingsAccess,
    modifier: Modifier = Modifier,
) {
    val description = stringResource(R.string.settings)
    IconButton(onClick = settings.onOpen, modifier = modifier.focusRing(CircleShape)) {
        if (settings.icon == null) {
            Icon(Icons.Rounded.Settings, description)
        } else {
            AsyncImage(
                settings.icon,
                description,
                Modifier.size(24.dp),
                colorFilter = ColorFilter.tint(LocalContentColor.current),
            )
        }
    }
}
