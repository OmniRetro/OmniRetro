package dev.neolao.omniretro.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import dev.neolao.omniretro.R
import dev.neolao.omniretro.theme.CLASSIC_ID
import dev.neolao.omniretro.theme.Theme
import dev.neolao.omniretro.theme.previewAddress
import dev.neolao.omniretro.theme.shown
import dev.neolao.omniretro.ui.AppButton
import dev.neolao.omniretro.ui.ButtonKind
import dev.neolao.omniretro.ui.FOCUS_RING_ROOM
import dev.neolao.omniretro.ui.ListRow
import dev.neolao.omniretro.ui.focusRing

private const val PREVIEW_RATIO = 16f / 9f

/** The theme of the app and its own settings; the Classic look can be light or dark. A change is saved, then [onChange] applies it. */
@Composable
fun ThemeSection(
    appearance: Appearance,
    onChange: () -> Unit,
) {
    val settings = Settings(LocalContext.current)
    val theme = appearance.theme
    var choosing by remember { mutableStateOf(false) }
    ListRow(
        label = stringResource(R.string.settings_theme),
        trailing = themeName(theme),
        showChevron = true,
        onClick = { choosing = true },
    )
    if (choosing) {
        ThemeDialog(
            appearance,
            onPick = {
                settings.themeId = idOf(it)
                choosing = false
                onChange()
            },
            onDismiss = { choosing = false },
        )
    }
    if (theme == null) {
        ChoiceRow(
            title = stringResource(R.string.settings_brightness),
            values = Brightness.entries,
            current = appearance.brightness,
            labelOf = { stringResource(brightnessLabel(it)) },
            onPick = {
                settings.brightness = it
                onChange()
            },
        )
        return
    }
    for (setting in theme.settings) {
        ChoiceRow(
            title = setting.name.shown(),
            values = setting.options,
            current = setting.optionOf(settings.themeOption(theme.id, setting.id)),
            labelOf = { it.name.shown() },
            onPick = {
                settings.setThemeOption(theme.id, setting.id, it.id)
                onChange()
            },
        )
    }
}

@Composable
private fun themeName(theme: Theme?): String {
    if (theme == null) {
        return stringResource(R.string.settings_theme_classic)
    }
    return theme.name.shown()
}

/** The id stored for [theme], whose folder also holds its preview. */
private fun idOf(theme: Theme?): String {
    if (theme == null) {
        return CLASSIC_ID
    }
    return theme.id
}

/** The themes and the Classic look, each with a picture of it; [onPick] gets null for the Classic look. */
@Composable
private fun ThemeDialog(
    appearance: Appearance,
    onPick: (Theme?) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_theme)) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(FOCUS_RING_ROOM),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                for (theme in appearance.themes + null) {
                    ThemeCard(theme, selected = theme == appearance.theme) { onPick(theme) }
                }
            }
        },
        confirmButton = {
            AppButton(ButtonKind.Text, onClick = onDismiss) { Text(stringResource(R.string.settings_cancel)) }
        },
    )
}

@Composable
private fun ThemeCard(
    theme: Theme?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val shape = MaterialTheme.shapes.medium
    Row(
        Modifier
            .fillMaxWidth()
            .focusRing(shape)
            .clip(shape)
            .selectable(selected, role = Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = previewAddress(idOf(theme)),
            contentDescription = null,
            modifier = Modifier.weight(1f).aspectRatio(PREVIEW_RATIO).clip(shape),
            contentScale = ContentScale.Crop,
        )
        RadioButton(selected, onClick = null, Modifier.padding(horizontal = 12.dp))
        Text(themeName(theme), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
    }
}

private fun brightnessLabel(brightness: Brightness): Int =
    when (brightness) {
        Brightness.LIGHT -> R.string.settings_theme_light
        Brightness.DARK -> R.string.settings_theme_dark
        Brightness.AUTOMATIC -> R.string.settings_theme_automatic
    }
