package dev.neolao.omniretro.home.bedroom

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import dev.neolao.omniretro.R
import dev.neolao.omniretro.home.EmptyLibrary
import dev.neolao.omniretro.home.ScanProgress
import dev.neolao.omniretro.home.SettingsAccess
import dev.neolao.omniretro.home.SettingsButton
import dev.neolao.omniretro.home.groupName
import dev.neolao.omniretro.library.GameGroup
import dev.neolao.omniretro.library.LibraryState
import dev.neolao.omniretro.library.key
import dev.neolao.omniretro.theme.shown
import dev.neolao.omniretro.ui.FitText
import dev.neolao.omniretro.ui.ScreenHeader
import dev.neolao.omniretro.ui.focusEntersAt
import dev.neolao.omniretro.ui.focusLeavesUpOrDown
import dev.neolao.omniretro.ui.rememberAnimationsOn
import dev.neolao.omniretro.ui.startFocus
import kotlin.math.roundToInt

private const val COMPARTMENT_WIDTH = 217
private const val COMPARTMENT_HEIGHT = 190
private const val COMPARTMENT_RATIO = COMPARTMENT_WIDTH / COMPARTMENT_HEIGHT.toFloat()
private const val ROWS_IN_LANDSCAPE = 2
private const val COLUMNS_IN_PORTRAIT = 2
private const val SHADE = 0.6f
private const val LIT_SHARE = 0.88f
private const val UNLIT_SHARE = 0.74f
private val FLOOR = Color(0xFF0A0605)
private val COUNT_INK = Color(0xFFF2D8AB)

/** The address the image loader reads the picture of [group] at, that of the console for a system. */
fun groupPicture(group: GameGroup): String = "file:///android_asset/consoles/${group.id}.webp"

/**
 * The games played last, the favorites and the consoles, each in a compartment of a shelf; the chosen one stands in the light. The focus of a gamepad or a first
 * press chooses a console, a press on the chosen one opens its games.
 */
@Composable
fun ConsoleShelf(
    state: LibraryState,
    counts: Map<GameGroup, Int>,
    returnTo: GameGroup?,
    style: BedroomStyle,
    settings: SettingsAccess,
    onOpen: (GameGroup) -> Unit,
) {
    val groups = remember(counts) { counts.keys.toList() }
    var wanted by rememberSaveable { mutableStateOf(returnTo?.id) }
    val chosen = groups.firstOrNull { it.id == wanted } ?: groups.firstOrNull()
    val bars = WindowInsets.safeDrawing.asPaddingValues()
    val direction = LocalLayoutDirection.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val start = bars.calculateStartPadding(direction)
        val end = bars.calculateEndPadding(direction)
        val top = bars.calculateTopPadding()
        val bottom = bars.calculateBottomPadding()
        val width = maxWidth - start - end
        val height = maxHeight - bottom
        val wide = isWide(width.value, height.value)
        val room = remember(width, height) { roomScaleOf(width.value, height.value) }
        Box(Modifier.fillMaxSize().drawnOnce().wood(style.dressing, room))
        if (chosen == null) {
            Column(Modifier.safeDrawingPadding()) {
                ScreenHeader(stringResource(R.string.library_tab_systems)) { SettingsButton(settings) }
                ScanProgress(state)
                EmptyLibrary(state, settings)
            }
            return@BoxWithConstraints
        }
        var floor = room.dp(150)
        if (wide) {
            floor = room.dp(106)
        }
        val gap = room.dp(15)
        val edge = room.dp(26)
        val above = maxOf(top + room.dp(8), room.dp(24))
        var columns = COLUMNS_IN_PORTRAIT
        var rowHeight = (width - edge * 2 - gap) / COLUMNS_IN_PORTRAIT / COMPARTMENT_RATIO
        if (wide) {
            rowHeight = (height - above - floor - gap * (ROWS_IN_LANDSCAPE - 1)) / ROWS_IN_LANDSCAPE
            columns = columnsOf((width - edge * 2).value, rowHeight.value * COMPARTMENT_RATIO, gap.value)
        }
        val padding = PaddingValues(start + edge, above, end + edge, floor + bottom)
        Compartments(
            groups,
            chosen,
            columns,
            rowHeight,
            padding,
            gap,
            style,
            room,
            onChoose = { wanted = it.id },
            onOpen,
        )
        ChosenConsole(
            chosen,
            counts.getValue(chosen),
            wide,
            style,
            room,
            settings,
            onOpen = { onOpen(chosen) },
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(0f to Color.Transparent, 0.45f to FLOOR))
                .padding(start = start + room.dp(34), end = end + room.dp(26), bottom = bottom)
                .heightIn(min = floor),
            progress = { ScanProgress(state) },
        )
    }
}

/** How many compartments [wantedWidth] wide, [gap] apart, make a row the nearest to [width]. */
internal fun columnsOf(
    width: Float,
    wantedWidth: Float,
    gap: Float,
): Int = ((width + gap) / (wantedWidth + gap)).roundToInt().coerceAtLeast(1)

@Composable
private fun Compartments(
    groups: List<GameGroup>,
    chosen: GameGroup,
    columns: Int,
    rowHeight: Dp,
    padding: PaddingValues,
    gap: Dp,
    style: BedroomStyle,
    room: RoomScale,
    onChoose: (GameGroup) -> Unit,
    onOpen: (GameGroup) -> Unit,
) {
    val chosenFocus = remember { FocusRequester() }
    val grid = rememberLazyGridState()
    val first = remember { chosen }
    val animationsOn = rememberAnimationsOn()
    // The chosen console may have been scrolled off the screen by touch.
    val chosenOrFirst = {
        if (grid.layoutInfo.visibleItemsInfo.any { it.key == chosen.id }) {
            chosenFocus
        } else {
            FocusRequester.Default
        }
    }
    LaunchedEffect(chosen, columns) { grid.uncover(groups.indexOf(chosen), animationsOn) }
    LazyVerticalGrid(
        GridCells.Fixed(columns),
        Modifier.fillMaxSize().focusLeavesUpOrDown().focusEntersAt(chosenOrFirst),
        state = grid,
        contentPadding = padding,
        horizontalArrangement = Arrangement.spacedBy(gap),
        verticalArrangement = Arrangement.spacedBy(gap),
    ) {
        items(groups, key = { it.id }) { group ->
            var focusTarget: Modifier = Modifier
            if (group == chosen) {
                focusTarget = Modifier.focusRequester(chosenFocus)
            }
            Compartment(
                group,
                lit = group == chosen,
                style.dressing,
                room,
                onChoose = { onChoose(group) },
                onOpen = { onOpen(group) },
                Modifier.height(rowHeight).startFocus(enabled = group == first).then(focusTarget),
            )
        }
    }
}

/** Scrolls just enough for the item at [place] to stand between the paddings of the grid, not under what covers them. */
private suspend fun LazyGridState.uncover(
    place: Int,
    animated: Boolean,
) {
    val item = layoutInfo.visibleItemsInfo.firstOrNull { it.index == place }
    if (item == null) {
        scrollToItem(place)
        return
    }
    val end = layoutInfo.viewportEndOffset - layoutInfo.afterContentPadding
    scroll(hiddenPart(item.offset.y, item.size.height, end), animated)
}

@Composable
private fun Compartment(
    group: GameGroup,
    lit: Boolean,
    dressing: BedroomDressing,
    room: RoomScale,
    onChoose: () -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier,
) {
    val name = groupName(group)
    var target = 0f
    if (lit) {
        target = 1f
    }
    val light by animateFloatAsState(target)
    val shown = SHADE + (1f - SHADE) * light
    Box(
        modifier
            .zIndex(target)
            // The lamp shows the focus: it follows it.
            .onFocusChanged {
                if (it.isFocused) {
                    onChoose()
                }
            }.selectable(selected = lit) {
                if (lit) {
                    onOpen()
                } else {
                    onChoose()
                }
            }.semantics { contentDescription = name },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(Modifier.fillMaxSize().drawnOnce().compartment(dressing, room))
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = light }.lamp(dressing, room))
        AsyncImage(
            model = groupPicture(group),
            contentDescription = null,
            modifier =
                Modifier
                    .padding(bottom = room.dp(9))
                    .fillMaxWidth(UNLIT_SHARE + (LIT_SHARE - UNLIT_SHARE) * light)
                    .fillMaxHeight(LIT_SHARE * 0.8f),
            alignment = Alignment.BottomCenter,
            colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToScale(shown, shown, shown, 1f) }),
        )
    }
}

@Composable
private fun ChosenConsole(
    group: GameGroup,
    gameCount: Int,
    wide: Boolean,
    style: BedroomStyle,
    room: RoomScale,
    settings: SettingsAccess,
    onOpen: () -> Unit,
    modifier: Modifier,
    progress: @Composable () -> Unit,
) {
    val name = @Composable { FitText(groupName(group), style = style.title(room.sp(54))) }
    val count = @Composable {
        Text(
            pluralStringResource(R.plurals.library_games_on_shelf, gameCount, gameCount),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = style.label(room.sp(24), COUNT_INK),
        )
    }
    Column(modifier, Arrangement.Bottom) {
        progress()
        Row(Modifier.padding(bottom = room.dp(14)), verticalAlignment = Alignment.CenterVertically) {
            if (wide) {
                Row(Modifier.weight(1f), Arrangement.spacedBy(room.dp(26)), Alignment.CenterVertically) {
                    name()
                    Box(Modifier.padding(top = room.dp(16))) { count() }
                }
            } else {
                Column(Modifier.weight(1f)) {
                    name()
                    count()
                }
            }
            SettingsButton(settings)
            DarkPill(style.text("open"), style, room, onOpen, Modifier.padding(start = room.dp(8)))
        }
    }
}
