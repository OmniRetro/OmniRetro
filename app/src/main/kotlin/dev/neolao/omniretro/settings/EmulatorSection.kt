package dev.neolao.omniretro.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import dev.neolao.omniretro.R
import dev.neolao.omniretro.external.ExternalChoice
import dev.neolao.omniretro.external.externalChoiceOf
import dev.neolao.omniretro.external.installedEmulatorPackages
import dev.neolao.omniretro.external.offeredEmulators
import dev.neolao.omniretro.game.supportsVulkan
import dev.neolao.omniretro.rom.Core
import dev.neolao.omniretro.rom.coreNameOf
import dev.neolao.omniretro.rom.graphicsApiUsed
import dev.neolao.omniretro.rom.graphicsApisOf
import dev.neolao.omniretro.rom.offersGraphicsApiChoice
import dev.neolao.omniretro.save.MEMORY_CARD_SYSTEMS
import dev.neolao.omniretro.ui.ListRow
import dev.neolao.omniretro.ui.SettingsGroup

/**
 * Where the games of [system] open: one of its built-in cores or an installed emulator app, chosen in a dialog.
 * [core] is the core chosen for the console; [onCorePick] tells the screen which one a pick stored.
 */
@Composable
fun EmulatorSection(
    system: String,
    core: Core?,
    onCorePick: (Core) -> Unit,
) {
    val context = LocalContext.current
    val settings = Settings(context)
    var installed by remember { mutableStateOf(installedEmulatorPackages(context)) }
    RefreshOnResume(rememberCoroutineScope()) { installed = installedEmulatorPackages(context) }
    var storedId by remember { mutableStateOf(settings.externalEmulator(system)) }
    var open by remember { mutableStateOf(false) }
    val choice = externalChoiceOf(system, storedId, installed)
    val offered = offeredEmulators(system, installed)
    val choices = emulatorChoicesOf(settings.offeredCores(system), core, choice, offered)
    val labels = choices.entries.map { entryLabel(it) }
    val current =
        if (choice is ExternalChoice.Missing) {
            stringResource(R.string.settings_emulator_missing, choice.emulator.label)
        } else {
            labels.getOrNull(choices.selected).orEmpty()
        }
    val pickCore = { picked: Core ->
        storedId = null
        settings.setExternalEmulator(system, null)
        settings.setCore(system, picked)
        onCorePick(picked)
    }
    SettingsGroup(stringResource(R.string.settings_emulator)) {
        ListRow(label = current, showChevron = true, onClick = { open = true })
        if (choice == ExternalChoice.BuiltIn && core != null) {
            GraphicsApiRow(core)
            if (system in MEMORY_CARD_SYSTEMS) {
                MemoryCardRow(system)
            }
        }
    }
    if (open) {
        ChoiceDialog(
            title = stringResource(R.string.settings_emulator),
            labels = labels,
            selected = choices.selected,
            onPick = { index ->
                when (val entry = choices.entries[index]) {
                    is EmulatorEntry.OnlyCore -> pickCore(entry.core)
                    is EmulatorEntry.BuiltIn -> pickCore(entry.core)
                    is EmulatorEntry.App -> {
                        storedId = entry.emulator.id
                        settings.setExternalEmulator(system, entry.emulator.id)
                    }
                }
                open = false
            },
            onDismiss = { open = false },
        )
    }
}

@Composable
private fun GraphicsApiRow(core: Core) {
    if (!offersGraphicsApiChoice(core)) {
        return
    }
    val settings = Settings(LocalContext.current)
    val vulkanSupported = supportsVulkan(LocalContext.current)
    var api by remember(core) { mutableStateOf(settings.graphicsApi(core)) }
    ChoiceRow(
        title = stringResource(R.string.settings_graphics_api),
        values = graphicsApisOf(core),
        current = graphicsApiUsed(core, api, vulkanSupported),
        labelOf = { it.label },
        onPick = {
            api = it
            settings.setGraphicsApi(core, it)
        },
    )
}

@Composable
private fun entryLabel(entry: EmulatorEntry): String =
    when (entry) {
        is EmulatorEntry.OnlyCore -> stringResource(R.string.settings_emulator_built_in)
        is EmulatorEntry.BuiltIn -> coreEntryLabel(entry)
        is EmulatorEntry.App -> entry.emulator.label
    }

@Composable
private fun coreEntryLabel(entry: EmulatorEntry.BuiltIn): String {
    val name = coreNameOf(entry.core) ?: entry.core.id
    if (entry.isDefault) {
        return stringResource(R.string.settings_emulator_core_default, name)
    }
    return stringResource(R.string.settings_emulator_core, name)
}
