package dev.neolao.omniretro.home.selection

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import dev.neolao.omniretro.R
import dev.neolao.omniretro.home.FavoriteStar
import dev.neolao.omniretro.home.GameCover
import dev.neolao.omniretro.home.GameUi
import dev.neolao.omniretro.home.MenuOpener
import dev.neolao.omniretro.home.SettingsAccess
import dev.neolao.omniretro.home.SettingsButton
import dev.neolao.omniretro.home.gameMenuAction
import dev.neolao.omniretro.home.groupName
import dev.neolao.omniretro.home.listId
import dev.neolao.omniretro.home.staging.Edges
import dev.neolao.omniretro.home.staging.EmptyGroup
import dev.neolao.omniretro.home.staging.GamePicture
import dev.neolao.omniretro.home.staging.LargestText
import dev.neolao.omniretro.home.staging.LetterButton
import dev.neolao.omniretro.home.staging.StageScale
import dev.neolao.omniretro.home.staging.WholeCover
import dev.neolao.omniretro.home.staging.factsOf
import dev.neolao.omniretro.home.staging.groupPicture
import dev.neolao.omniretro.home.staging.isWide
import dev.neolao.omniretro.home.staging.rememberChosenFocus
import dev.neolao.omniretro.home.staging.safeEdges
import dev.neolao.omniretro.home.staging.shownTitles
import dev.neolao.omniretro.home.staging.stageScaleOf
import dev.neolao.omniretro.home.staging.uncover
import dev.neolao.omniretro.library.Game
import dev.neolao.omniretro.library.GameGroup
import dev.neolao.omniretro.library.GameRecords
import dev.neolao.omniretro.ui.BackButton
import dev.neolao.omniretro.ui.COVER_RATIO
import dev.neolao.omniretro.ui.FitText
import dev.neolao.omniretro.ui.MIN_TOUCH_TARGET
import dev.neolao.omniretro.ui.focusRing
import dev.neolao.omniretro.ui.rememberAnimationsOn

private const val WIDE_HERO = 520
private const val WIDE_BAR = 64

// How far the bar that starts the game rises in portrait, as a share of its width.
private const val START_RISE = 0.054f
private const val TALL_BAR = 96
private const val BAR_LEAN = 16
private const val CHOSEN_SCALE = 1.13f
private const val WIDE_CELL = 100
private const val TALL_CELL = 106
private val WIDE_TITLES = listOf(92, 74, 58, 46)
private val TALL_TITLES = listOf(104, 84, 64, 50)
private val COVER_TITLES = listOf(26, 21, 17)
private val CELL_EDGE = Color(0xFF2C2C3D)
private val MUTED = Color(0xFFB9B9CC)
private val HERO_SHADE =
    Brush.verticalGradient(
        0f to NIGHT.copy(alpha = 0.85f),
        0.16f to NIGHT.copy(alpha = 0.6f),
        0.3f to Color.Transparent,
        0.45f to Color.Transparent,
        1f to NIGHT.copy(alpha = 0.88f),
    )
private val TITLE_SHADOW = Color(0xFF1B0D33)

/**
 * The [games] of [group] as the characters of a fighting game, the chosen one large beside them.
 * The focus of a gamepad or a first press chooses a game, a press on the chosen one starts it.
 */
@Composable
fun GameSelection(
    group: GameGroup,
    games: List<Game>,
    records: GameRecords,
    ui: GameUi,
    style: SelectionStyle,
    settings: SettingsAccess,
    countStates: suspend (Game) -> Int,
    onBack: () -> Unit,
) {
    var wanted by rememberSaveable { mutableStateOf<String?>(null) }
    val place = games.indexOfFirst { it.listId() == wanted }.coerceAtLeast(0)
    val game = games.getOrNull(place)
    if (game == null) {
        EmptyGroup(group, settings, onBack)
        return
    }
    val titles = remember(games) { shownTitles(games) }
    val facts = factsOf(game, group, records, countStates).joinToString(", ")
    BoxWithConstraints(Modifier.fillMaxSize().background(NIGHT)) {
        val edges = safeEdges()
        val width = maxWidth
        val height = maxHeight
        val stage = remember(width, height) { stageScaleOf(width.value, height.value) }
        val parts =
            SelectionParts(
                group,
                games.size,
                game,
                titles[place],
                facts,
                ui,
                style,
                stage,
                edges,
                extras = {
                    LetterButton(
                        group,
                        games,
                        game,
                        onJump = { wanted = games[it].listId() },
                    ) { letter, onOpen, modifier ->
                        LetterTag(letter, style, stage, onOpen, modifier)
                    }
                    FavoriteStar(ui.isFavorite(game), { ui.onToggleFavorite(game) })
                },
                back = { BackButton(onBack) },
                settings = { SettingsButton(settings) },
                grid = { cell, padding, modifier ->
                    GameGrid(games, titles, place, ui, style, stage, cell, padding, modifier) { wanted = it.listId() }
                },
            )
        CompositionLocalProvider(LocalContentColor provides Color.White) {
            if (isWide(width.value, height.value)) {
                WideSelection(parts, width, height)
            } else {
                TallSelection(parts, width, height)
            }
        }
    }
}

/** What both layouts place, each its own way. */
private class SelectionParts(
    val group: GameGroup,
    val gameCount: Int,
    val game: Game,
    val title: String,
    val facts: String,
    val ui: GameUi,
    val style: SelectionStyle,
    val stage: StageScale,
    val edges: Edges,
    val extras: @Composable () -> Unit,
    val back: @Composable () -> Unit,
    val settings: @Composable () -> Unit,
    /** The covers, in cells of a width in units of the stage. */
    val grid: @Composable (Int, PaddingValues, Modifier) -> Unit,
)

/** The chosen game on the left behind a slanted edge, the covers on the right over the bar that starts it. */
@Composable
private fun BoxScope.WideSelection(
    parts: SelectionParts,
    width: Dp,
    height: Dp,
) {
    val stage = parts.stage
    val style = parts.style
    val edges = parts.edges
    val spare = stage.spareOf(width - edges.start - edges.end)
    val hero = edges.start + stage.dp(WIDE_HERO) + spare * 0.4f
    val lean = height * LEAN
    val density = LocalDensity.current
    val shape = remember(lean, density) { standingBand(with(density) { lean.toPx() }, leftLeans = false) }
    Hero(parts, hero, height, shape, Modifier)
    val shadowDistance = with(density) { stage.dp(6).toPx() }
    Column(
        Modifier
            .align(Alignment.BottomStart)
            .padding(start = edges.start + stage.dp(26), bottom = edges.bottom + stage.dp(20))
            .width(hero - edges.start - lean - stage.dp(6)),
        Arrangement.spacedBy(stage.dp(10)),
    ) {
        val written = { size: Int ->
            style.title(stage.sp(size), Color.White, hardShadow(TITLE_SHADOW, shadowDistance))
        }
        LargestText(parts.title, WIDE_TITLES, 3, written, Modifier)
        FitText(parts.facts, style = style.label(stage.sp(27), Color.White))
    }
    Row(Modifier.padding(start = edges.start + stage.dp(4), top = edges.top)) { parts.back() }
    val bar = edges.bottom + stage.dp(WIDE_BAR)
    Column(
        Modifier
            .align(Alignment.TopEnd)
            .padding(top = maxOf(edges.top, stage.dp(12)), end = edges.end + stage.dp(14))
            .width(width - hero - edges.end - stage.dp(14) + stage.dp(18))
            .height(height - bar - maxOf(edges.top, stage.dp(12))),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(start = stage.dp(10))) { GroupTitle(parts, 42) }
            parts.extras()
            parts.settings()
        }
        parts.grid(WIDE_CELL, PaddingValues(stage.dp(12), stage.dp(18)), Modifier.weight(1f).fillMaxWidth())
    }
    val foot =
        remember(density, stage) { standingBand(with(density) { stage.dp(BAR_LEAN).toPx() }, rightLeans = false) }
    StartBar(
        parts,
        foot,
        38,
        tilt = 0f,
        Modifier.align(Alignment.BottomEnd).width(width - hero + lean * 0.35f).height(bar),
    )
}

/** The chosen game at the top behind a slanted edge, the covers under it, then the bar that starts it. */
@Composable
private fun BoxScope.TallSelection(
    parts: SelectionParts,
    width: Dp,
    height: Dp,
) {
    val stage = parts.stage
    val style = parts.style
    val edges = parts.edges
    val hero = height * 0.52f
    val rise = width * RISE
    val density = LocalDensity.current
    val shape = remember(rise, density) { lyingBand(with(density) { rise.toPx() }, topRises = false) }
    // The bright line along the slanted edge.
    Box(Modifier.size(width, hero + stage.dp(8)).clip(shape).background(Color(style.dressing.accent)))
    Hero(parts, width, hero, shape, Modifier)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = edges.start + stage.dp(4), top = edges.top, end = edges.end + stage.dp(6)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        parts.back()
        Column(Modifier.weight(1f)) { GroupTitle(parts, 36) }
        parts.extras()
        parts.settings()
    }
    val shadowDistance = with(density) { stage.dp(6).toPx() }
    val bar = edges.bottom + stage.dp(TALL_BAR)
    Column(Modifier.fillMaxSize().padding(bottom = bar)) {
        Box(Modifier.height(hero + stage.dp(6)).fillMaxWidth(), contentAlignment = Alignment.BottomStart) {
            val written = { size: Int ->
                style.title(stage.sp(size), Color.White, hardShadow(TITLE_SHADOW, shadowDistance))
            }
            LargestText(
                parts.title,
                TALL_TITLES,
                3,
                written,
                Modifier.padding(start = edges.start + stage.dp(22), end = edges.end + stage.dp(40)),
            )
        }
        FitText(
            parts.facts,
            Modifier.padding(start = edges.start + stage.dp(26), top = stage.dp(12), end = edges.end + stage.dp(20)),
            style.label(stage.sp(26), MUTED),
        )
        parts.grid(
            TALL_CELL,
            PaddingValues(edges.start + stage.dp(24), stage.dp(22), edges.end + stage.dp(24), stage.dp(34)),
            Modifier.weight(1f).fillMaxWidth(),
        )
    }
    val foot = remember(density, width) { lyingBand(with(density) { (width * START_RISE).toPx() }, footRises = false) }
    StartBar(
        parts,
        foot,
        48,
        tilt = -tiltOf(START_RISE),
        Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(bar + stage.dp(12)),
    )
}

@Composable
private fun GroupTitle(
    parts: SelectionParts,
    size: Int,
) {
    val style = parts.style
    val stage = parts.stage
    FitText(groupName(parts.group), Modifier.semantics { heading() }, style.title(stage.sp(size), Color.White))
    val count = pluralStringResource(R.plurals.library_game_count, parts.gameCount, parts.gameCount)
    FitText(count, style = style.label(stage.sp(22), MUTED))
}

/** The chosen game filling [shape]: its cover, then the game being played once there is a picture or a video of it. */
@Composable
private fun Hero(
    parts: SelectionParts,
    width: Dp,
    height: Dp,
    shape: Shape,
    modifier: Modifier,
) {
    val game = parts.game
    val ui = parts.ui
    Box(
        modifier
            .size(width, height)
            .clip(shape)
            .background(Color(parts.style.dressing.bandOf(GameGroup.OfSystem(game.system))))
            .drawWithContent {
                drawContent()
                // Dark where the texts and the buttons are, whatever the picture.
                drawRect(HERO_SHADE)
            }.screenLines(parts.style.dressing.lines, parts.stage)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        var coverShape by remember(game) { mutableFloatStateOf(COVER_RATIO) }
        GameCover(
            game,
            ui,
            RectangleShape,
            Modifier.filling(width, height, coverShape),
            onShape = { coverShape = it },
            placeholder = {
                AsyncImage(
                    groupPicture(GameGroup.OfSystem(game.system)),
                    contentDescription = null,
                    Modifier.requiredSize(width * 0.72f, height * 0.6f),
                )
            },
        )
        var playedShape by remember(game) { mutableFloatStateOf(0f) }
        var shown = 0f
        var played = 1f
        if (playedShape > 0f) {
            shown = 1f
            played = playedShape
        }
        Box(Modifier.filling(width, height, played).alpha(shown)) {
            GamePicture(game, ui, parts.style.dressing.videoSound, onRatio = { playedShape = it })
        }
    }
}

/** As small as fills [width] by [height] with the proportions of [shape], its width over its height. */
private fun Modifier.filling(
    width: Dp,
    height: Dp,
    shape: Float,
): Modifier {
    val filled = maxOf(width, height * shape)
    return requiredSize(filled, filled / shape)
}

@Composable
private fun StartBar(
    parts: SelectionParts,
    shape: Shape,
    size: Int,
    tilt: Float,
    modifier: Modifier,
) {
    val stage = parts.stage
    val edges = parts.edges
    Box(
        modifier
            .focusRing(RectangleShape)
            .clip(shape)
            .background(Color(parts.style.dressing.accent))
            .clickable(role = Role.Button) { parts.ui.onLaunch(parts.game) }
            .padding(start = stage.dp(60), end = edges.end + stage.dp(38), bottom = edges.bottom),
        contentAlignment = Alignment.CenterEnd,
    ) { FitText(parts.style.text(START_TEXT), Modifier.rotate(tilt), parts.style.title(stage.sp(size), TAG_INK)) }
}

@Composable
private fun LetterTag(
    letter: String,
    style: SelectionStyle,
    stage: StageScale,
    onOpen: () -> Unit,
    modifier: Modifier,
) {
    Box(
        modifier.focusRing(RectangleShape).clickable(role = Role.Button, onClick = onOpen).size(MIN_TOUCH_TARGET),
        contentAlignment = Alignment.Center,
    ) { SlantedTag(letter, 28, stage.dp(6), style, stage) }
}

@Composable
private fun GameGrid(
    games: List<Game>,
    titles: List<String>,
    chosenPlace: Int,
    ui: GameUi,
    style: SelectionStyle,
    stage: StageScale,
    cellUnits: Int,
    padding: PaddingValues,
    modifier: Modifier,
    onChoose: (Game) -> Unit,
) {
    val grid = rememberLazyGridState(chosenPlace)
    val animationsOn = rememberAnimationsOn()
    val focus = rememberChosenFocus { grid.layoutInfo.visibleItemsInfo.any { it.index == chosenPlace } }
    LaunchedEffect(chosenPlace) { grid.uncover(chosenPlace, animationsOn) }
    val gap = stage.dp(12)
    LazyVerticalGrid(
        GridCells.Adaptive(stage.dp(cellUnits - 12)),
        modifier.then(focus.entry),
        grid,
        padding,
        verticalArrangement = Arrangement.spacedBy(gap),
        horizontalArrangement = Arrangement.spacedBy(gap),
    ) {
        itemsIndexed(games, key = { _, game -> game.listId() }) { place, game ->
            var target: Modifier = Modifier
            if (place == chosenPlace) {
                target = Modifier.focusRequester(focus.chosen)
            }
            GameCell(
                game,
                titles[place],
                chosen = place == chosenPlace,
                ui,
                style,
                stage,
                onChoose = { onChoose(game) },
                target,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GameCell(
    game: Game,
    title: String,
    chosen: Boolean,
    ui: GameUi,
    style: SelectionStyle,
    stage: StageScale,
    onChoose: () -> Unit,
    modifier: Modifier,
) {
    val accent = Color(style.dressing.accent)
    var layer = 0f
    var size = 1f
    var edge = CELL_EDGE
    var line = 3
    if (chosen) {
        layer = 1f
        size = CHOSEN_SCALE
        edge = accent
        line = 5
    }
    Box(
        modifier
            .zIndex(layer)
            // The bright frame shows the focus: it follows it.
            .onFocusChanged {
                if (it.isFocused) {
                    onChoose()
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
            }.aspectRatio(COVER_RATIO)
            .scale(size),
    ) {
        if (chosen) {
            Box(
                Modifier
                    .fillMaxSize()
                    .shadow(stage.dp(18), RectangleShape, ambientColor = accent, spotColor = accent),
            )
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(UNLIT)
                .border(stage.dp(line), edge)
                .padding(stage.dp(line))
                .dimmed(!chosen),
            contentAlignment = Alignment.Center,
        ) {
            WholeCover(game, ui) {
                Box(Modifier.fillMaxSize().padding(stage.dp(5)), contentAlignment = Alignment.CenterStart) {
                    LargestText(title, COVER_TITLES, 4, { style.title(stage.sp(it), Color.White) }, Modifier)
                }
            }
        }
        if (chosen) {
            SlantedTag(
                style.text(PLAYER_TEXT),
                21,
                stage.dp(5),
                style,
                stage,
                Modifier.offset(stage.dp(-2), stage.dp(-6)),
            )
        }
    }
}

private fun Modifier.dimmed(dimmed: Boolean): Modifier {
    if (!dimmed) {
        return this
    }
    return drawWithContent {
        drawContent()
        drawRect(Color.Black.copy(alpha = 0.38f))
    }
}
