package dev.neolao.omniretro.home.grid

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import dev.neolao.omniretro.R
import dev.neolao.omniretro.home.SettingsAccess
import dev.neolao.omniretro.home.SettingsButton
import dev.neolao.omniretro.home.groupName
import dev.neolao.omniretro.home.staging.Edges
import dev.neolao.omniretro.home.staging.groupPicture
import dev.neolao.omniretro.home.staging.uncover
import dev.neolao.omniretro.library.GameGroup
import dev.neolao.omniretro.ui.focusEntersAt

internal val GRID_MARGIN = 16.dp
private val TILE_WIDTH = 68.dp
private val TILE_HEIGHT = 56.dp
private val CHOSEN_TILE = Color.White.copy(alpha = 0.28f)
private const val UNCHOSEN_ALPHA = 0.75f

/** The [groups] as pictures on the colour of the [chosen] one, its name and its number of games under them. */
@Composable
internal fun ConsoleRow(
    groups: List<GameGroup>,
    chosen: GameGroup,
    gameCount: Int,
    ground: Color,
    edges: Edges,
    settings: SettingsAccess,
    focus: FocusRequester,
    /** Tells when a direction held goes through the consoles, and when it stops. */
    onPassing: (Boolean) -> Unit,
    onFocus: (GameGroup) -> Unit,
    onPress: (GameGroup) -> Unit,
) {
    val list = rememberLazyListState(groups.indexOf(chosen))
    val chosenFocus = remember { FocusRequester() }
    LaunchedEffect(chosen, groups) { list.uncover(groups.indexOf(chosen), animated = false) }
    CompositionLocalProvider(LocalContentColor provides Color.White) {
        Column(Modifier.fillMaxWidth().background(ground).padding(top = edges.top)) {
            Row(Modifier.padding(end = edges.end + 8.dp), verticalAlignment = Alignment.CenterVertically) {
                LazyRow(
                    Modifier
                        .weight(1f)
                        .onPreviewKeyEvent {
                            onPassing(it.type == KeyEventType.KeyDown && it.nativeKeyEvent.repeatCount > 0)
                            false
                        }
                        // The release of a direction that led out of the row is told to what has the focus then.
                        .onFocusChanged {
                            if (!it.hasFocus) {
                                onPassing(false)
                            }
                        }.focusRequester(focus)
                        .focusEntersAt {
                            if (list.layoutInfo.visibleItemsInfo.any { it.key == chosen.id }) {
                                chosenFocus
                            } else {
                                FocusRequester.Default
                            }
                        },
                    list,
                    PaddingValues(edges.start + GRID_MARGIN, 8.dp, GRID_MARGIN, 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(groups, key = { it.id }) { group ->
                        var target: Modifier = Modifier
                        if (group == chosen) {
                            target = Modifier.focusRequester(chosenFocus)
                        }
                        ConsoleTile(group, group == chosen, { onFocus(group) }, { onPress(group) }, target)
                    }
                }
                SettingsButton(settings)
            }
            Row(
                Modifier.padding(start = edges.start + GRID_MARGIN, end = edges.end + GRID_MARGIN, bottom = 8.dp),
                Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    groupName(chosen),
                    Modifier.weight(1f, fill = false).alignByBaseline().semantics { heading() },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    pluralStringResource(R.plurals.library_game_count, gameCount, gameCount),
                    Modifier.alignByBaseline(),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun ConsoleTile(
    group: GameGroup,
    chosen: Boolean,
    onFocus: () -> Unit,
    onPress: () -> Unit,
    modifier: Modifier,
) {
    val shape = MaterialTheme.shapes.small
    val name = groupName(group)
    var focused by remember { mutableStateOf(false) }
    var tile = Color.Transparent
    var opacity = UNCHOSEN_ALPHA
    if (chosen) {
        tile = CHOSEN_TILE
        opacity = 1f
    }
    Box(
        modifier
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) {
                    onFocus()
                }
            }.clickable(interactionSource = null, indication = null, role = Role.Tab, onClick = onPress)
            .background(tile, shape)
            .focusFrame(focused, shape)
            .size(TILE_WIDTH, TILE_HEIGHT)
            .padding(6.dp)
            .semantics {
                contentDescription = name
                selected = chosen
            },
        contentAlignment = Alignment.Center,
    ) { AsyncImage(groupPicture(group), contentDescription = null, Modifier.matchParentSize(), alpha = opacity) }
}
