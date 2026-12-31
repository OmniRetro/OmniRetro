package dev.neolao.omniretro.home.bedroom

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.TextUnit
import dev.neolao.omniretro.home.GameUi
import dev.neolao.omniretro.home.SettingsAccess
import dev.neolao.omniretro.library.Game
import dev.neolao.omniretro.library.GameGroup
import dev.neolao.omniretro.library.GameRecords
import dev.neolao.omniretro.library.LibraryState
import dev.neolao.omniretro.library.gamesOf
import dev.neolao.omniretro.library.groupCounts
import dev.neolao.omniretro.theme.Theme
import dev.neolao.omniretro.theme.ThemeText
import dev.neolao.omniretro.theme.shown
import dev.neolao.omniretro.theme.themeFont

/** What the theme gives the bedroom: its materials, its fonts and its words. */
class BedroomStyle(
    val dressing: BedroomDressing,
    val titleFont: FontFamily,
    val labelFont: FontFamily,
    val screenFont: FontFamily,
    private val texts: Map<String, ThemeText>,
) {
    @Composable
    fun text(name: String): String = texts.getValue(name).shown()

    fun title(size: TextUnit): TextStyle =
        TextStyle(
            Color.White,
            size,
            fontFamily = titleFont,
            lineHeight =
                size * TITLE_LINE,
        )

    fun label(
        size: TextUnit,
        color: Color,
    ): TextStyle = TextStyle(color, size, fontFamily = labelFont, lineHeight = size * LABEL_LINE)
}

// The key of the choice of a console, beside those of the groups.
private const val CONSOLES = "consoles"

private const val TITLE_LINE = 1.25f
private const val LABEL_LINE = 1.2f

/** The style [theme] gives, with the options of the player in [dressing]. */
@Composable
fun rememberBedroomStyle(
    theme: Theme,
    dressing: Map<String, String>,
): BedroomStyle {
    val assets = LocalContext.current.assets
    return remember(theme, dressing) {
        val materials = bedroomDressingOf(dressing)
        BedroomStyle(
            materials,
            themeFont(theme.id, theme.titleFont, assets),
            themeFont(theme.id, materials.labelFont, assets),
            themeFont(theme.id, materials.screenFont, assets),
            theme.texts,
        )
    }
}

/** The consoles on their shelf, then the games of the chosen [group] on shelves beside the device they were played on. */
@Composable
fun BedroomGroups(
    state: LibraryState,
    records: GameRecords,
    group: GameGroup?,
    ui: GameUi,
    style: BedroomStyle,
    settings: SettingsAccess,
    /** Keeps the choice made on each shelf, also while another screen takes the place of the bedroom. */
    shelves: SaveableStateHolder,
    countStates: suspend (Game) -> Int,
    onGroupChange: (GameGroup?) -> Unit,
) {
    if (group != null) {
        val games = remember(state.games, records, group) { gamesOf(group, state.games, records) }
        shelves.SaveableStateProvider(group.id) {
            GameShelf(group, games, records, ui, style, settings, countStates, onBack = { onGroupChange(null) })
        }
        return
    }
    val counts = remember(state.games, records) { groupCounts(state.games, records) }
    shelves.SaveableStateProvider(CONSOLES) {
        ConsoleShelf(state, counts, style, settings, onOpen = onGroupChange)
    }
}
