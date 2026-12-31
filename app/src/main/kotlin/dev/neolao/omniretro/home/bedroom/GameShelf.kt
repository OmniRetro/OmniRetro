package dev.neolao.omniretro.home.bedroom

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import dev.neolao.omniretro.R
import dev.neolao.omniretro.cover.coverUrl
import dev.neolao.omniretro.home.FavoriteStar
import dev.neolao.omniretro.home.GameUi
import dev.neolao.omniretro.home.MenuOpener
import dev.neolao.omniretro.home.SettingsAccess
import dev.neolao.omniretro.home.SettingsButton
import dev.neolao.omniretro.home.gameMenuAction
import dev.neolao.omniretro.home.groupName
import dev.neolao.omniretro.home.listId
import dev.neolao.omniretro.home.playedText
import dev.neolao.omniretro.library.Game
import dev.neolao.omniretro.library.GameGroup
import dev.neolao.omniretro.library.GameRecords
import dev.neolao.omniretro.library.key
import dev.neolao.omniretro.ui.BackButton
import dev.neolao.omniretro.ui.COVER_RATIO
import dev.neolao.omniretro.ui.FitText
import dev.neolao.omniretro.ui.FocusForKeys
import dev.neolao.omniretro.ui.GameCover
import dev.neolao.omniretro.ui.ScreenHeader
import dev.neolao.omniretro.ui.focusEntersAt
import dev.neolao.omniretro.ui.focusLeavesUpOrDown
import dev.neolao.omniretro.ui.rememberAnimationsOn
import dev.neolao.omniretro.ui.startFocus
import dev.neolao.omniretro.ui.systemName
import kotlinx.coroutines.delay

private const val WIDE_TITLE = 50
private const val TALL_TITLE = 52
private const val SMALL_TITLE = 32
private const val WIDE_COVER = 86
private const val TALL_COVER = 102
private const val TALL_STAGE = 290
private const val HEADER_LAYER = 2f
private const val COVER_GAP = 12
private const val BOARD = 12
private const val FEWEST_SHELVES = 3

// Small enough to see several shelves, large enough to read the covers.
private val NARROWEST_COVER = 84.dp
private val PAPER = Color(0xFFE8DCC8)
private val INK = Color(0xFF1A120D)

// The light of the screen in the room, as shares of the wall.
private val WIDE_LIGHT = Offset(0.3f, 0.35f)
private val TALL_LIGHT = Offset(0.5f, 0.22f)

// Changing game quickly does not read the save folder for each one passed.
private const val COUNT_DELAY_MILLIS = 300L

/**
 * The covers of the [games] of [group] on shelves; a device of its days shows the chosen one.
 * The focus of a gamepad or a first press chooses a game, a press on the chosen one starts it.
 */
@Composable
fun GameShelf(
    group: GameGroup,
    games: List<Game>,
    records: GameRecords,
    ui: GameUi,
    style: BedroomStyle,
    settings: SettingsAccess,
    countStates: suspend (Game) -> Int,
    onBack: () -> Unit,
) {
    var wanted by rememberSaveable { mutableStateOf<String?>(null) }
    val place = games.indexOfFirst { it.listId() == wanted }.coerceAtLeast(0)
    val game = games.getOrNull(place)
    if (game == null) {
        ScreenHeader(groupName(group), Modifier.safeDrawingPadding().startFocus(), onBack = onBack) {
            SettingsButton(settings)
        }
        return
    }
    val titles = remember(games) { shownTitles(games) }
    val title = titles[place]
    val animationsOn = rememberAnimationsOn()
    var glow by remember { mutableStateOf(Color.Transparent) }
    val light = animateColorAsState(glow, motion(animationsOn))
    val bars = WindowInsets.safeDrawing.asPaddingValues()
    val direction = LocalLayoutDirection.current
    val facts = factsOf(game, group, records, countStates)
    val device = remember(game.system) { deviceOf(game.system) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val edges =
            Edges(
                bars.calculateStartPadding(direction),
                bars.calculateTopPadding(),
                bars.calculateEndPadding(direction),
                bars.calculateBottomPadding(),
            )
        val width = maxWidth - edges.start - edges.end
        val height = maxHeight - edges.bottom
        val room = remember(width, height) { roomScaleOf(width.value, height.value) }
        val parts =
            ShelfParts(
                style,
                room,
                { light.value },
                stage = { GameStage(device, game, title, ui, room, style, it) { colour -> glow = colour } },
                play = { PlayPill(style, room) { ui.onLaunch(game) } },
                extras = {
                    FavoriteStar(ui.isFavorite(game), { ui.onToggleFavorite(game) })
                    // The games played last are in the order of their dates.
                    if (group != GameGroup.Recent) {
                        LetterButton(games, game, style, room) { wanted = games[it].listId() }
                    }
                },
                covers = { coverUnits, padding, modifier ->
                    Shelves(games, titles, place, ui, style, room, animationsOn, coverUnits, padding, modifier) {
                        wanted = it.listId()
                    }
                },
                back = { BackButton(onBack) },
                settings = { SettingsButton(settings) },
            )
        if (isWide(width.value, height.value)) {
            WideShelf(parts, title, facts, standsBehind(device), width, height, edges)
        } else {
            TallShelf(parts, groupName(group), title, facts, standsBehind(device), edges)
        }
    }
}

/** What the system bars and the cutout take on each side. */
private class Edges(
    val start: Dp,
    val top: Dp,
    val end: Dp,
    val bottom: Dp,
)

/** What both layouts of a shelf place, each its own way. */
private class ShelfParts(
    val style: BedroomStyle,
    val room: RoomScale,
    val light: () -> Color,
    val stage: @Composable (DevicePlace) -> Unit,
    val play: @Composable () -> Unit,
    val extras: @Composable () -> Unit,
    /** The covers, of a width in units of the room. */
    val covers: @Composable (Int, PaddingValues, Modifier) -> Unit,
    val back: @Composable () -> Unit,
    val settings: @Composable () -> Unit,
)

/** The device on its furniture on the left, the shelves on the right, in [width] by [height] inside the [edges]. */
@Composable
private fun WideShelf(
    parts: ShelfParts,
    title: String,
    facts: List<String>,
    standsBehind: Boolean,
    width: Dp,
    height: Dp,
    edges: Edges,
) {
    val style = parts.style
    val room = parts.room
    val spare = maxOf(width - room.dp(960), 0.dp)
    val side = room.dp(532) + spare * 0.3f
    val board = height - room.dp(204)
    val devicePlace = DevicePlace(edges.start + side / 2, board, WIDE_SIZES)
    Box(Modifier.fillMaxSize().drawnOnce().wallpaper(style.dressing, room, WIDE_LIGHT, parts.light))
    if (standsBehind) {
        parts.stage(devicePlace)
    }
    Box(
        Modifier
            .padding(top = board)
            .fillMaxSize()
            .drawnOnce()
            .furniture(style.dressing, room, room.dp(26)),
    )
    if (!standsBehind) {
        parts.stage(devicePlace)
    }
    Box(Modifier.padding(start = edges.start).width(side).height(height)) {
        Row(
            Modifier.fillMaxWidth().padding(start = room.dp(6), top = edges.top, end = room.dp(6)),
            Arrangement.SpaceBetween,
        ) {
            parts.back()
            parts.settings()
        }
        Column(
            Modifier
                .offset(y = board + room.dp(26))
                .height(room.dp(178))
                .fillMaxWidth()
                .padding(horizontal = room.dp(34)),
            Arrangement.Center,
        ) {
            GameTitle(title, WIDE_TITLE, style, room)
            FactLines(listOf(facts.joinToString(", ")), style, room)
            Row(Modifier.padding(top = room.dp(8)), verticalAlignment = Alignment.CenterVertically) {
                parts.play()
                parts.extras()
            }
        }
    }
    Box(
        Modifier
            .padding(start = edges.start + side)
            .fillMaxSize()
            .drawnOnce()
            .wood(style.dressing, room),
    )
    parts.covers(
        WIDE_COVER,
        PaddingValues(top = maxOf(edges.top, room.dp(16)), bottom = edges.bottom + room.dp(16)),
        Modifier.padding(start = edges.start + side + room.dp(14), end = edges.end + room.dp(14)).fillMaxSize(),
    )
}

/** The device at the top on its furniture, whose front holds the shelves. */
@Composable
private fun TallShelf(
    parts: ShelfParts,
    groupName: String,
    title: String,
    facts: List<String>,
    standsBehind: Boolean,
    edges: Edges,
) {
    val style = parts.style
    val room = parts.room
    Box(Modifier.fillMaxSize().drawnOnce().wallpaper(style.dressing, room, TALL_LIGHT, parts.light))
    Column(Modifier.fillMaxSize().padding(top = edges.top)) {
        Row(
            Modifier.fillMaxWidth().zIndex(HEADER_LAYER).padding(horizontal = room.dp(12)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            parts.back()
            FitText(groupName, Modifier.weight(1f).semantics { heading() }, style.title(room.sp(30)))
            parts.settings()
        }
        BoxWithConstraints(Modifier.fillMaxWidth().height(room.dp(TALL_STAGE)).zIndex(stageLayer(standsBehind))) {
            parts.stage(DevicePlace(maxWidth / 2, room.dp(TALL_STAGE), TALL_SIZES))
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Box(Modifier.fillMaxSize().drawnOnce().furniture(style.dressing, room, room.dp(26)))
            Column(Modifier.fillMaxSize().padding(top = room.dp(38))) {
                Column(Modifier.fillMaxWidth().padding(start = room.dp(26), end = room.dp(20))) {
                    GameTitle(title, TALL_TITLE, style, room)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { FactLines(facts, style, room) }
                        parts.extras()
                        Spacer(Modifier.width(room.dp(8)))
                        parts.play()
                    }
                }
                parts.covers(
                    TALL_COVER,
                    PaddingValues(top = room.dp(8), bottom = edges.bottom + room.dp(12)),
                    Modifier.fillMaxSize().focusLeavesUpOrDown(),
                )
            }
        }
    }
}

/** In portrait, over the furniture unless the device stands behind it. */
private fun stageLayer(standsBehind: Boolean): Float {
    if (standsBehind) {
        return 0f
    }
    return 1f
}

/** What is known of the chosen [game]: when it was played last, or its console among games of several, and how many save states it has. */
@Composable
private fun factsOf(
    game: Game,
    group: GameGroup,
    records: GameRecords,
    countStates: suspend (Game) -> Int,
): List<String> {
    val stateCount by produceState(0, game) {
        value = 0
        delay(COUNT_DELAY_MILLIS)
        value = countStates(game)
    }
    var about = lastPlayedText(records.launchedAt[game.key])
    if (group !is GameGroup.OfSystem) {
        about = systemName(game.system)
    }
    if (stateCount == 0) {
        return listOf(about)
    }
    return listOf(about, pluralStringResource(R.plurals.library_state_count, stateCount, stateCount))
}

@Composable
private fun lastPlayedText(time: Long?): String {
    if (time == null) {
        return stringResource(R.string.library_never_played)
    }
    return playedText(time)
}

internal fun <T> motion(animationsOn: Boolean) = if (animationsOn) spring<T>() else snap<T>()

@Composable
private fun PlayPill(
    style: BedroomStyle,
    room: RoomScale,
    onClick: () -> Unit,
) {
    Pill(style.text(PLAY_TEXT), Color.White, style.label(room.sp(21), INK), room, onClick)
}

/** The [title] of the chosen game, smaller and on up to two lines when it is too long for one. */
@Composable
private fun GameTitle(
    title: String,
    size: Int,
    style: BedroomStyle,
    room: RoomScale,
) {
    val measurer = rememberTextMeasurer()
    val full = style.title(room.sp(size))
    val small = style.title(room.sp(SMALL_TITLE))
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val width = constraints.maxWidth
        val oneLine =
            remember(title, full, width) {
                measurer.measure(title, full, maxLines = 1, softWrap = false).size.width <=
                    width
            }
        if (oneLine) {
            Text(title, maxLines = 1, style = full)
        } else {
            Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = small)
        }
    }
}

/** What is known of the chosen game, a line each. */
@Composable
private fun FactLines(
    facts: List<String>,
    style: BedroomStyle,
    room: RoomScale,
) {
    for (fact in facts) {
        Text(fact, maxLines = 1, overflow = TextOverflow.Ellipsis, style = style.label(room.sp(21), PAPER))
    }
}

/** The covers in rows, each row in a hollow above its board; empty shelves follow the last games when they are few. */
@Composable
private fun Shelves(
    games: List<Game>,
    titles: List<String>,
    chosenPlace: Int,
    ui: GameUi,
    style: BedroomStyle,
    room: RoomScale,
    animationsOn: Boolean,
    coverUnits: Int,
    padding: PaddingValues,
    modifier: Modifier,
    onChoose: (Game) -> Unit,
) {
    val chosenFocus = remember { FocusRequester() }
    BoxWithConstraints(modifier) {
        val gap = room.dp(COVER_GAP)
        val columns =
            columnsOf((maxWidth - gap * 2).value, maxOf(room.dp(coverUnits), NARROWEST_COVER).value, gap.value)
        val coverWidth = (maxWidth - gap * (columns + 1)) / columns
        val rows = remember(games, columns) { games.indices.chunked(columns) }
        val list = rememberLazyListState(chosenPlace / columns)
        // The chosen cover may have been scrolled off the screen by touch.
        val chosenOrFirst = {
            if (list.layoutInfo.visibleItemsInfo.any { it.index == chosenPlace / columns }) {
                chosenFocus
            } else {
                FocusRequester.Default
            }
        }
        FocusForKeys(chosenOrFirst)
        LaunchedEffect(chosenPlace, columns) { list.uncover(chosenPlace / columns, animationsOn) }
        LazyColumn(
            Modifier.fillMaxSize().focusEntersAt(chosenOrFirst),
            state = list,
            contentPadding = padding,
            verticalArrangement = Arrangement.spacedBy(room.dp(BOARD)),
        ) {
            items(maxOf(rows.size, FEWEST_SHELVES)) { index ->
                Shelf(style, room, coverWidth) {
                    for (place in rows.getOrElse(index) { emptyList() }) {
                        val game = games[place]
                        var focusTarget: Modifier = Modifier
                        if (place == chosenPlace) {
                            focusTarget = Modifier.focusRequester(chosenFocus)
                        }
                        ShelfCover(
                            game,
                            titles[place],
                            chosen = place == chosenPlace,
                            ui,
                            style,
                            room,
                            onChoose = { onChoose(game) },
                            Modifier.width(coverWidth).then(focusTarget),
                        )
                    }
                }
            }
        }
    }
}

/** Scrolls just enough to show the whole shelf at [index]. */
private suspend fun LazyListState.uncover(
    index: Int,
    animated: Boolean,
) {
    val item = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
    if (item == null) {
        scrollToItem(index)
        return
    }
    val end = layoutInfo.viewportEndOffset - layoutInfo.afterContentPadding
    scroll(hiddenPart(item.offset, item.size, end), animated)
}

/** A hollow [covers] stand in, and the board under it. */
@Composable
private fun Shelf(
    style: BedroomStyle,
    room: RoomScale,
    coverWidth: Dp,
    covers: @Composable () -> Unit,
) {
    val gap = room.dp(COVER_GAP)
    Column {
        // Over the board: the frame of the chosen cover goes past the hollow.
        Box(Modifier.zIndex(1f).fillMaxWidth()) {
            Box(Modifier.matchParentSize().drawnOnce().hollow(room))
            Row(
                Modifier.padding(start = gap, top = gap, end = gap).height(coverWidth / COVER_RATIO),
                Arrangement.spacedBy(gap),
            ) { covers() }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(room.dp(BOARD))
                .drawnOnce()
                .wood(style.dressing, room),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ShelfCover(
    game: Game,
    title: String,
    chosen: Boolean,
    ui: GameUi,
    style: BedroomStyle,
    room: RoomScale,
    onChoose: () -> Unit,
    modifier: Modifier,
) {
    // The boxes of a console are not all of the same shape: each cover is seen whole.
    var shape by remember(game) { mutableFloatStateOf(COVER_RATIO) }
    Box(
        modifier
            // The white frame shows the focus: it follows it.
            .onFocusChanged {
                if (it.isFocused) {
                    onChoose()
                }
            }.gameMenuAction(game, ui)
            .combinedClickable(
                interactionSource = null,
                // The frame says it: a veil would cover the empty place above a low box.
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
            }.fillMaxHeight(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        GameCover(
            game.title,
            game.coverUrl(),
            ui.download,
            ui.missing,
            RoundedCornerShape(2.dp),
            ui.keptCoverOf(game),
            ui.onMissingCoverOf(game),
            Modifier.aspectRatio(shape).chosenFrame(chosen, room),
            onShape = { shape = it },
        ) { WrittenTitle(title, style, room) }
    }
}

/** The title of a game without a cover, written on its box. */
@Composable
internal fun WrittenTitle(
    title: String,
    style: BedroomStyle,
    room: RoomScale,
) {
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f)).padding(room.dp(6)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            title,
            textAlign = TextAlign.Center,
            overflow = TextOverflow.Ellipsis,
            style = style.label(room.sp(21), Color.White),
        )
    }
}

/** A white frame around the [chosen] cover; the others are a little in the dark. */
private fun Modifier.chosenFrame(
    chosen: Boolean,
    room: RoomScale,
): Modifier =
    drawWithContent {
        drawContent()
        if (!chosen) {
            drawRect(Color.Black.copy(alpha = 0.2f))
            return@drawWithContent
        }
        val line = room.dp(4).toPx()
        val out = room.dp(3).toPx() + line / 2
        drawRoundRect(
            Color.White,
            Offset(-out, -out),
            Size(size.width + out * 2, size.height + out * 2),
            CornerRadius(room.dp(5).toPx()),
            Stroke(line),
        )
    }
