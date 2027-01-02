package dev.neolao.omniretro.home.grid

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.neolao.omniretro.home.FavoriteStar
import dev.neolao.omniretro.home.GameUi
import dev.neolao.omniretro.home.MenuOpener
import dev.neolao.omniretro.home.gameMenuAction
import dev.neolao.omniretro.home.listId
import dev.neolao.omniretro.home.staging.Edges
import dev.neolao.omniretro.home.staging.LetterButton
import dev.neolao.omniretro.home.staging.StillPicture
import dev.neolao.omniretro.home.staging.WholeCover
import dev.neolao.omniretro.home.staging.shownTitles
import dev.neolao.omniretro.home.staging.uncover
import dev.neolao.omniretro.library.Game
import dev.neolao.omniretro.library.GameGroup
import dev.neolao.omniretro.ui.AppButton
import dev.neolao.omniretro.ui.ButtonKind
import dev.neolao.omniretro.ui.COVER_RATIO
import dev.neolao.omniretro.ui.focusEntersAt
import dev.neolao.omniretro.ui.systemName

private val CELL_WIDTH = 104.dp
private val CELL_GAP = 10.dp
private val CELL_EDGE = 5.dp
private val BAR_HEIGHT = 56.dp

/**
 * The covers of the [games] of [group], and the title of the chosen one under them. The focus of a gamepad or a first
 * press chooses a game, a press on the chosen one starts it.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun GameGrid(
    group: GameGroup,
    games: List<Game>,
    ui: GameUi,
    /** The colour behind the chosen cover. */
    ground: Color,
    edges: Edges,
    focus: FocusRequester,
    /** What is above the grid. */
    above: FocusRequester,
    onFocus: () -> Unit,
    onChoose: () -> Unit,
    modifier: Modifier,
) {
    var wanted by rememberSaveable { mutableStateOf<String?>(null) }
    val chosenPlace = games.indexOfFirst { it.listId() == wanted }.coerceAtLeast(0)
    val game = games.getOrNull(chosenPlace)
    if (game == null) {
        return
    }
    val titles = remember(games) { shownTitles(games) }
    val grid = rememberLazyGridState(chosenPlace)
    val chosenFocus = remember { FocusRequester() }
    LaunchedEffect(chosenPlace) { grid.uncover(chosenPlace, animated = false) }
    Column(modifier) {
        LazyVerticalGrid(
            GridCells.Adaptive(CELL_WIDTH),
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .focusProperties {
                    exit = { direction ->
                        if (direction == FocusDirection.Up) {
                            above
                        } else {
                            FocusRequester.Default
                        }
                    }
                }.focusRequester(focus)
                .focusEntersAt {
                    if (grid.layoutInfo.visibleItemsInfo.any { it.index == chosenPlace }) {
                        chosenFocus
                    } else {
                        FocusRequester.Default
                    }
                },
            grid,
            PaddingValues(edges.start + GRID_MARGIN, GRID_MARGIN, edges.end + GRID_MARGIN, GRID_MARGIN),
            verticalArrangement = Arrangement.spacedBy(CELL_GAP),
            horizontalArrangement = Arrangement.spacedBy(CELL_GAP),
        ) {
            itemsIndexed(games, key = { _, cell -> cell.listId() }) { place, cell ->
                var target: Modifier = Modifier
                if (place == chosenPlace) {
                    target = Modifier.focusRequester(chosenFocus)
                }
                GameCell(
                    cell,
                    titles[place],
                    chosen = place == chosenPlace,
                    ui,
                    ground,
                    onFocus = {
                        wanted = cell.listId()
                        onFocus()
                    },
                    onChoose = {
                        wanted = cell.listId()
                        onChoose()
                    },
                    target,
                )
            }
        }
        ChosenGame(group, games, game, titles[chosenPlace], ui, edges) { wanted = games[it].listId() }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GameCell(
    game: Game,
    title: String,
    chosen: Boolean,
    ui: GameUi,
    ground: Color,
    onFocus: () -> Unit,
    onChoose: () -> Unit,
    modifier: Modifier,
) {
    val shape = MaterialTheme.shapes.small
    var tile = Color.Transparent
    if (chosen) {
        tile = ground
    }
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) {
                    onFocus()
                }
            }.gameMenuAction(game, ui)
            .combinedClickable(
                interactionSource = null,
                indication = null,
                onClick = {
                    if (chosen) {
                        ui.onLaunch(game)
                    } else {
                        onChoose()
                    }
                },
                onLongClick = { ui.onMenu(game, MenuOpener.Touch) },
            ).semantics {
                contentDescription = game.title
                selected = chosen
            }.background(tile, shape)
            .focusFrame(focused, shape)
            .aspectRatio(COVER_RATIO)
            .padding(CELL_EDGE),
        contentAlignment = Alignment.Center,
    ) {
        // No title behind a cover still to come: written for each game passed, it slows the scroll down.
        WholeCover(game, ui) { coverless ->
            if (coverless) {
                StillPicture(game, ui, scaleOf = { ContentScale.Crop }) { CellTitle(title) }
            }
        }
    }
}

/** The title on a cell without a picture. */
@Composable
private fun CellTitle(title: String) {
    Text(
        title,
        Modifier.padding(6.dp),
        color = Color.White,
        maxLines = 5,
        overflow = TextOverflow.Ellipsis,
        style = MaterialTheme.typography.labelLarge,
    )
}

/** The bar of the chosen [game]: its title, its console among games of several, the letters and its star. */
@Composable
private fun ChosenGame(
    group: GameGroup,
    games: List<Game>,
    game: Game,
    title: String,
    ui: GameUi,
    edges: Edges,
    onJump: (Int) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(start = edges.start + GRID_MARGIN, end = edges.end + 8.dp, bottom = edges.bottom)
            .heightIn(min = BAR_HEIGHT),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleMedium,
            )
            if (group !is GameGroup.OfSystem) {
                Text(
                    systemName(game.system),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        LetterButton(group, games, game, onJump) { letter, onOpen, modifier ->
            AppButton(ButtonKind.Text, onOpen, modifier) { Text(letter) }
        }
        FavoriteStar(ui.isFavorite(game), { ui.onToggleFavorite(game) })
    }
}
