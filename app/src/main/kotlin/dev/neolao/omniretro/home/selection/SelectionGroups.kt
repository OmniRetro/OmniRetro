package dev.neolao.omniretro.home.selection

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.TextUnit
import dev.neolao.omniretro.home.GameUi
import dev.neolao.omniretro.home.SettingsAccess
import dev.neolao.omniretro.home.staging.stagedText
import dev.neolao.omniretro.library.Game
import dev.neolao.omniretro.library.GameGroup
import dev.neolao.omniretro.library.GameRecords
import dev.neolao.omniretro.library.LibraryState
import dev.neolao.omniretro.library.gamesOf
import dev.neolao.omniretro.theme.Theme
import dev.neolao.omniretro.theme.ThemeText
import dev.neolao.omniretro.theme.shown
import dev.neolao.omniretro.theme.themeFont

// The key of the choice of a console, beside those of the groups.
private const val CONSOLES = "consoles"

private const val TITLE_LINE = 0.86f
private const val LABEL_LINE = 1.16f

/** What the theme gives the selection screen: its colours, its fonts and its words. */
class SelectionStyle(
    val dressing: SelectionDressing,
    private val titleFont: FontFamily,
    private val labelFont: FontFamily,
    private val texts: Map<String, ThemeText>,
) {
    @Composable
    fun text(name: String): String = texts.getValue(name).shown()

    fun title(
        size: TextUnit,
        color: Color,
        shadow: Shadow? = null,
    ): TextStyle = stagedText(titleFont, size, color, TITLE_LINE, shadow)

    fun label(
        size: TextUnit,
        color: Color,
    ): TextStyle = stagedText(labelFont, size, color, LABEL_LINE)
}

/** The hard shadow of a large title, [distance] pixels away. */
internal fun hardShadow(
    color: Color,
    distance: Float,
) = Shadow(color, Offset(distance, distance), 0f)

/** The style [theme] gives, with the options of the player in [dressing]. */
@Composable
fun rememberSelectionStyle(
    theme: Theme,
    dressing: Map<String, String>,
): SelectionStyle {
    val assets = LocalContext.current.assets
    return remember(theme, dressing) {
        val chosen = selectionDressingOf(dressing)
        SelectionStyle(
            chosen,
            themeFont(theme.id, theme.titleFont, assets),
            themeFont(theme.id, chosen.labelFont, assets),
            theme.texts,
        )
    }
}

/** The consoles in slanted bands, then the games of the chosen [group] as the characters of a fighting game. */
@Composable
fun SelectionGroups(
    state: LibraryState,
    records: GameRecords,
    group: GameGroup?,
    ui: GameUi,
    style: SelectionStyle,
    settings: SettingsAccess,
    /** Keeps the choice made in each group, also while another screen takes the place of this one. */
    choices: SaveableStateHolder,
    countStates: suspend (Game) -> Int,
    onGroupChange: (GameGroup?) -> Unit,
) {
    if (group != null) {
        val games = remember(state.games, records, group) { gamesOf(group, state.games, records) }
        choices.SaveableStateProvider(group.id) {
            GameSelection(group, games, records, ui, style, settings, countStates, onBack = { onGroupChange(null) })
        }
        return
    }
    choices.SaveableStateProvider(CONSOLES) {
        ConsoleSelection(state, records, style, settings, onOpen = onGroupChange)
    }
}
