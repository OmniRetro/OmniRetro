package dev.neolao.omniretro.home.magazine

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
import dev.neolao.omniretro.home.staging.stagedText
import dev.neolao.omniretro.library.GameGroup
import dev.neolao.omniretro.library.GameRecords
import dev.neolao.omniretro.library.LibraryState
import dev.neolao.omniretro.library.gamesOf
import dev.neolao.omniretro.theme.Theme
import dev.neolao.omniretro.theme.ThemeText
import dev.neolao.omniretro.theme.shown
import dev.neolao.omniretro.theme.themeFont

/** What the theme gives the magazine: its paper and inks, its fonts and its words. */
class MagazineStyle(
    val dressing: MagazineDressing,
    /** Whether the icons of the system bars are light outside the pages. */
    val dark: Boolean,
    private val titleFont: FontFamily,
    private val labelFont: FontFamily,
    private val texts: Map<String, ThemeText>,
) {
    @Composable
    fun text(name: String): String = texts.getValue(name).shown()

    fun title(
        size: TextUnit,
        color: Color,
    ): TextStyle = stagedText(titleFont, size, color, TITLE_LINE)

    fun label(
        size: TextUnit,
        color: Color,
    ): TextStyle = stagedText(labelFont, size, color, LABEL_LINE)
}

// The key of the choice of a console, beside those of the groups.
private const val COVERS = "covers"

private const val TITLE_LINE = 1.1f
private const val LABEL_LINE = 1.16f

/** The style [theme] gives, with the options of the player in [dressing]. */
@Composable
fun rememberMagazineStyle(
    theme: Theme,
    dressing: Map<String, String>,
): MagazineStyle {
    val assets = LocalContext.current.assets
    return remember(theme, dressing) {
        val printed = magazineDressingOf(dressing)
        MagazineStyle(
            printed,
            theme.dark,
            themeFont(theme.id, theme.titleFont, assets),
            themeFont(theme.id, printed.labelFont, assets),
            theme.texts,
        )
    }
}

/** The consoles, each on the cover of an issue, then the games of the chosen [group] on its contents page. */
@Composable
fun MagazineGroups(
    state: LibraryState,
    records: GameRecords,
    group: GameGroup?,
    ui: GameUi,
    style: MagazineStyle,
    settings: SettingsAccess,
    /** Keeps the choice made in each group, also while another screen takes the place of the magazine. */
    choices: SaveableStateHolder,
    onGroupChange: (GameGroup?) -> Unit,
) {
    if (group != null) {
        val games = remember(state.games, records, group) { gamesOf(group, state.games, records) }
        choices.SaveableStateProvider(group.id) {
            ContentsPage(group, games, records, ui, style, settings, onBack = { onGroupChange(null) })
        }
        return
    }
    choices.SaveableStateProvider(COVERS) {
        ConsoleCovers(state, records, style, settings, onOpen = onGroupChange)
    }
}
