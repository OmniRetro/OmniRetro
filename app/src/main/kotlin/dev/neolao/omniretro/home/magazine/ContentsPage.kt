package dev.neolao.omniretro.home.magazine

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.toUpperCase
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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
import dev.neolao.omniretro.home.playedDay
import dev.neolao.omniretro.home.staging.Edges
import dev.neolao.omniretro.home.staging.EmptyGroup
import dev.neolao.omniretro.home.staging.GamePicture
import dev.neolao.omniretro.home.staging.LargestText
import dev.neolao.omniretro.home.staging.LetterButton
import dev.neolao.omniretro.home.staging.StageScale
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
import dev.neolao.omniretro.library.key
import dev.neolao.omniretro.ui.BackButton
import dev.neolao.omniretro.ui.BarsOver
import dev.neolao.omniretro.ui.COVER_RATIO
import dev.neolao.omniretro.ui.FitText
import dev.neolao.omniretro.ui.MIN_TOUCH_TARGET
import dev.neolao.omniretro.ui.focusRing
import dev.neolao.omniretro.ui.rememberAnimationsOn
import dev.neolao.omniretro.ui.systemName
import kotlinx.coroutines.delay

private const val COVER_TILT = -5f
private const val PHOTO_TILT = 6f
private const val MARKER_TILT = -1f
private const val CONSOLE_TILT = 0f
private const val PHOTO_WAIT = 400L
private const val PHOTO_FRAME = 14
private const val WIDE_PAGE = 392
private const val TALL_PAGE = 476

/** The height left to the title under the cover. */
private const val UNDER_COVER = 134
private val WIDE_TITLES = listOf(46, 36, 28, 22)
private val COVER_TITLES = listOf(60, 48, 36, 26)
private val ROW_TITLES = listOf(34, 28, 22)

/**
 * The [games] of [group] on the contents page of an issue, beside the cover and a photo of the chosen one.
 * The focus of a gamepad or a first press chooses a game, a press on the chosen one starts it.
 */
@Composable
fun ContentsPage(
    group: GameGroup,
    games: List<Game>,
    records: GameRecords,
    ui: GameUi,
    style: MagazineStyle,
    settings: SettingsAccess,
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
    val paper = style.dressing.paper
    BoxWithConstraints(Modifier.fillMaxSize().background(Color(paper))) {
        val edges = safeEdges()
        val width = maxWidth
        val height = maxHeight
        val stage = remember(width, height) { stageScaleOf(width.value, height.value) }
        val colors = style.dressing.coverOf(GameGroup.OfSystem(game.system))
        val parts =
            ContentsParts(
                group,
                game,
                titles[place],
                colors,
                style,
                stage,
                edges,
                ui,
                header = {
                    LetterButton(
                        group,
                        games,
                        game,
                        onJump = { wanted = games[it].listId() },
                    ) { letter, onOpen, modifier ->
                        LetterMark(letter, style, stage, onOpen, modifier)
                    }
                    FavoriteStar(
                        ui.isFavorite(game),
                        { ui.onToggleFavorite(game) },
                        starColor = Color(style.dressing.number),
                    )
                },
                back = { BackButton(onBack) },
                settings = { SettingsButton(settings) },
                list = { padding, modifier ->
                    GameRows(group, games, titles, place, records, ui, style, stage, padding, modifier) {
                        wanted = it.listId()
                    }
                },
            )
        if (isWide(width.value, height.value)) {
            BarsOver(darkPage = isDark(paper), isDark = style.dark)
            DoublePage(parts, width)
        } else {
            BarsOver(darkPage = isDark(colors.ground), isDark = style.dark)
            SinglePage(parts, width)
        }
    }
}

/** What both layouts of the contents place, each its own way. */
private class ContentsParts(
    val group: GameGroup,
    val game: Game,
    val title: String,
    val colors: CoverColors,
    val style: MagazineStyle,
    val stage: StageScale,
    val edges: Edges,
    val ui: GameUi,
    val header: @Composable () -> Unit,
    val back: @Composable () -> Unit,
    val settings: @Composable () -> Unit,
    val list: @Composable (PaddingValues, Modifier) -> Unit,
)

/** The page in the colours of the console on the left, the contents on the right. */
@Composable
private fun DoublePage(
    parts: ContentsParts,
    width: Dp,
) {
    val stage = parts.stage
    val edges = parts.edges
    val style = parts.style
    val ink = Color(parts.colors.ink)
    val spare = stage.spareOf(width - edges.start - edges.end)
    val side = stage.dp(WIDE_PAGE) + spare * 0.35f
    val page = edges.start + side
    Row(Modifier.fillMaxSize()) {
        Box(
            Modifier.width(page).fillMaxHeight().printed(parts.colors, style.dressing.halftone, stage),
        )
        Column(
            Modifier
                .weight(1f)
                .padding(start = stage.dp(26), top = maxOf(edges.top, stage.dp(12)), end = edges.end + stage.dp(22)),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ContentsHeader(style, stage, 56, Modifier.weight(1f))
                CompositionLocalProvider(LocalContentColor provides Color(style.dressing.paperInk)) { parts.header() }
                CutOut(
                    groupPicture(parts.group),
                    stage,
                    CONSOLE_TILT,
                    Modifier.padding(start = stage.dp(10)).size(stage.dp(120), stage.dp(92)),
                    outline = 3,
                )
            }
            parts.list(PaddingValues(top = stage.dp(4), bottom = edges.bottom + stage.dp(12)), Modifier.weight(1f))
        }
    }
    Box(Modifier.padding(start = edges.start).width(side).fillMaxHeight()) {
        TapedCover(parts, stage.dp(250), stage.dp(333), Modifier.align(Alignment.TopCenter).padding(top = stage.dp(46)))
        val photo = Modifier.align(Alignment.BottomEnd).offset(stage.dp(14)).padding(bottom = stage.dp(74))
        val hasPhoto = TapedPicture(parts, stage.dp(182), stage.dp(150), photo)
        var titleWidth = side - stage.dp(48)
        if (hasPhoto) {
            titleWidth = side - stage.dp(210)
        }
        LargestText(
            parts.title,
            WIDE_TITLES,
            3,
            { style.title(stage.sp(it), ink) },
            Modifier
                .align(Alignment.BottomStart)
                .padding(start = stage.dp(26), bottom = edges.bottom + stage.dp(16))
                .width(titleWidth)
                .heightIn(max = stage.dp(UNDER_COVER)),
        )
        CompositionLocalProvider(LocalContentColor provides ink) {
            Row(
                Modifier.fillMaxWidth().padding(start = stage.dp(4), top = edges.top, end = stage.dp(4)),
                Arrangement.SpaceBetween,
            ) {
                parts.back()
                parts.settings()
            }
        }
    }
}

/** The page in the colours of the console at the top, the contents under it. */
@Composable
private fun SinglePage(
    parts: ContentsParts,
    width: Dp,
) {
    val stage = parts.stage
    val edges = parts.edges
    val style = parts.style
    val ink = Color(parts.colors.ink)
    Column(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(edges.top + stage.dp(TALL_PAGE))
                .clipToBounds()
                .printed(parts.colors, style.dressing.halftone, stage)
                .padding(top = edges.top),
        ) {
            val name = groupName(parts.group)
            Box(
                Modifier.semantics {
                    heading()
                    contentDescription = name
                },
            ) {
                GiantTitle(name.toUpperCase(Locale.current), width, stage.dp(128), 1, Color(parts.colors.title), style)
            }
            TapedCover(
                parts,
                stage.dp(226),
                stage.dp(301),
                Modifier.align(Alignment.TopStart).padding(start = edges.start + stage.dp(36), top = stage.dp(134)),
            )
            val photo = Modifier.align(Alignment.TopEnd).padding(top = stage.dp(196), end = edges.end + stage.dp(20))
            val hasPhoto = TapedPicture(parts, stage.dp(192), stage.dp(150), photo)
            ConsoleInstead(parts, hasPhoto, photo.size(stage.dp(192), stage.dp(150)))
            PlayButton(
                style,
                stage,
                ink,
                Modifier.align(Alignment.BottomEnd).padding(end = edges.end + stage.dp(16), bottom = stage.dp(14)),
            ) { parts.ui.onLaunch(parts.game) }
        }
        CompositionLocalProvider(LocalContentColor provides Color(style.dressing.paperInk)) {
            Row(
                Modifier.padding(start = edges.start + stage.dp(4), top = stage.dp(12), end = edges.end + stage.dp(6)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                parts.back()
                ContentsHeader(style, stage, 50, Modifier.weight(1f))
                parts.header()
                parts.settings()
            }
        }
        parts.list(
            PaddingValues(top = stage.dp(4), bottom = edges.bottom + stage.dp(12)),
            Modifier.weight(1f).padding(start = edges.start + stage.dp(14), end = edges.end + stage.dp(14)),
        )
    }
}

@Composable
private fun ContentsHeader(
    style: MagazineStyle,
    stage: StageScale,
    size: Int,
    modifier: Modifier,
) {
    FitText(
        style.text(CONTENTS_TEXT),
        modifier.semantics { heading() },
        style.title(stage.sp(size), Color(style.dressing.paperInk)),
    )
}

@Composable
private fun PlayButton(
    style: MagazineStyle,
    stage: StageScale,
    ink: Color,
    modifier: Modifier,
    onPlay: () -> Unit,
) {
    Box(
        modifier
            .focusRing(RectangleShape)
            .clickable(role = Role.Button, onClick = onPlay)
            .heightIn(min = MIN_TOUCH_TARGET)
            .widthIn(max = stage.dp(200))
            .padding(horizontal = stage.dp(12)),
        contentAlignment = Alignment.Center,
    ) { FitText(style.text(PLAY_TEXT), style = style.title(stage.sp(44), ink)) }
}

/** The letter the chosen game is filed under, in a red square. */
@Composable
private fun LetterMark(
    letter: String,
    style: MagazineStyle,
    stage: StageScale,
    onOpen: () -> Unit,
    modifier: Modifier,
) {
    Box(
        modifier
            .focusRing(RectangleShape)
            .clickable(role = Role.Button, onClick = onOpen)
            .size(MIN_TOUCH_TARGET)
            .padding(6.dp)
            .background(Color(style.dressing.marker)),
        contentAlignment = Alignment.Center,
    ) { FitText(letter, style = style.title(stage.sp(26), Color(style.dressing.markerInk))) }
}

/** The cover of the chosen game, whole in [width] by [height]. */
@Composable
private fun TapedCover(
    parts: ContentsParts,
    width: Dp,
    height: Dp,
    modifier: Modifier,
) {
    val game = parts.game
    val ui = parts.ui
    var shape by remember(game) { mutableFloatStateOf(COVER_RATIO) }
    val shownWidth = minOf(width, height * shape)
    Box(modifier.size(width, height).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
        TapedPhoto(parts.stage, COVER_TILT) {
            GameCover(
                game,
                ui,
                RectangleShape,
                Modifier.size(
                    shownWidth - parts.stage.dp(PHOTO_FRAME),
                    shownWidth / shape - parts.stage.dp(PHOTO_FRAME),
                ),
                onShape = { shape = it },
                placeholder = { PrintedTitle(parts) },
            )
        }
    }
}

/** The chosen game being played, in a photo that holds in [width] by [height]. Returns whether there is one. */
@Composable
private fun TapedPicture(
    parts: ContentsParts,
    width: Dp,
    height: Dp,
    modifier: Modifier,
): Boolean {
    val game = parts.game
    var ratio by remember(game) { mutableFloatStateOf(0f) }
    var shape = 1f
    var shown = 0f
    if (ratio > 0f) {
        shape = ratio
        shown = 1f
    }
    val shownWidth = minOf(width, height * shape)
    Box(modifier.alpha(shown).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
        TapedPhoto(parts.stage, PHOTO_TILT) {
            Box(Modifier.size(shownWidth, shownWidth / shape)) {
                GamePicture(game, parts.ui, parts.style.dressing.videoSound, onRatio = { ratio = it })
            }
        }
    }
    return ratio > 0f
}

/** The console of the chosen game cut out, where its photo would be when it has none. */
@Composable
private fun ConsoleInstead(
    parts: ContentsParts,
    hasPhoto: Boolean,
    modifier: Modifier,
) {
    // A photo is read in a moment: the console would only flash before it.
    var waited by remember(parts.game) { mutableStateOf(false) }
    LaunchedEffect(parts.game) {
        delay(PHOTO_WAIT)
        waited = true
    }
    if (waited && !hasPhoto) {
        CutOut(groupPicture(GameGroup.OfSystem(parts.game.system)), parts.stage, PHOTO_TILT, modifier, outline = 3)
    }
}

/** The title of a game without a cover, printed on the paper that stands for it. */
@Composable
private fun PrintedTitle(parts: ContentsParts) {
    val dressing = parts.style.dressing
    Box(
        Modifier.fillMaxSize().background(Color(dressing.corner)).padding(parts.stage.dp(14)),
        contentAlignment = Alignment.CenterStart,
    ) {
        val ink = Color(dressing.markerNumber)
        LargestText(parts.title, COVER_TITLES, 4, { parts.style.title(parts.stage.sp(it), ink) }, Modifier)
    }
}

@Composable
private fun GameRows(
    group: GameGroup,
    games: List<Game>,
    titles: List<String>,
    chosenPlace: Int,
    records: GameRecords,
    ui: GameUi,
    style: MagazineStyle,
    stage: StageScale,
    padding: PaddingValues,
    modifier: Modifier,
    onChoose: (Game) -> Unit,
) {
    val list = rememberLazyListState(chosenPlace)
    val animationsOn = rememberAnimationsOn()
    val focus = rememberChosenFocus { list.layoutInfo.visibleItemsInfo.any { it.index == chosenPlace } }
    LaunchedEffect(chosenPlace) { list.uncover(chosenPlace, animationsOn) }
    LazyColumn(modifier.fillMaxSize().then(focus.entry), list, padding) {
        itemsIndexed(games, key = { _, game -> game.listId() }) { place, game ->
            var target: Modifier = Modifier
            if (place == chosenPlace) {
                target = Modifier.focusRequester(focus.chosen)
            }
            GameLine(
                place + 1,
                game,
                titles[place],
                noteOf(game, group, records),
                starred = group != GameGroup.Favorites && ui.isFavorite(game),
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

/** What the contents say of [game]: its console in a group of several, else the day it was played last. */
@Composable
private fun noteOf(
    game: Game,
    group: GameGroup,
    records: GameRecords,
): String {
    if (group !is GameGroup.OfSystem) {
        return systemName(game.system)
    }
    val playedAt = records.launchedAt[game.key] ?: return stringResource(R.string.library_never_played)
    return playedDay(playedAt)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GameLine(
    number: Int,
    game: Game,
    title: String,
    note: String,
    starred: Boolean,
    chosen: Boolean,
    ui: GameUi,
    style: MagazineStyle,
    stage: StageScale,
    onChoose: () -> Unit,
    modifier: Modifier,
) {
    val dressing = style.dressing
    var numberInk = Color(dressing.number)
    var titleInk = Color(dressing.paperInk)
    var noteInk = Color(dressing.paperMuted)
    if (chosen) {
        numberInk = Color(dressing.markerNumber)
        titleInk = Color(dressing.markerInk)
        noteInk = titleInk
    }
    Row(
        modifier
            // The marker shows the focus: it follows it.
            .onFocusChanged {
                if (it.isFocused) {
                    onChoose()
                }
            }.gameMenuAction(game, ui)
            .combinedClickable(
                interactionSource = null,
                indication = null,
                onClickLabel = style.text(PLAY_TEXT),
                onClick = {
                    if (chosen) {
                        ui.onLaunch(game)
                    } else {
                        onChoose()
                    }
                },
                onLongClick = { ui.onMenu(game, MenuOpener.Touch) },
            ).semantics { selected = chosen }
            .fillMaxWidth()
            .padding(vertical = stage.dp(5))
            .lineOrMarker(chosen, dressing, stage)
            .heightIn(min = maxOf(stage.dp(54), MIN_TOUCH_TARGET))
            .padding(horizontal = stage.dp(12)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            number.toString().padStart(2, '0'),
            Modifier.widthIn(min = stage.dp(62)).padding(end = stage.dp(10)),
            maxLines = 1,
            style = style.title(stage.sp(34), numberInk),
        )
        LargestText(title, ROW_TITLES, 2, { style.title(stage.sp(it), titleInk) }, Modifier.weight(1f))
        if (starred) {
            Icon(
                painterResource(R.drawable.ic_star),
                stringResource(R.string.library_favorite),
                Modifier.padding(start = stage.dp(12)).size(stage.dp(24)),
                numberInk,
            )
        }
        Text(
            note,
            Modifier.padding(start = stage.dp(12)),
            maxLines = 1,
            style = style.label(stage.sp(21), noteInk),
        )
    }
}

/** A stroke of marker behind a [chosen] game, else a line under it. */
private fun Modifier.lineOrMarker(
    chosen: Boolean,
    dressing: MagazineDressing,
    stage: StageScale,
): Modifier {
    if (chosen) {
        return rotate(MARKER_TILT).background(Color(dressing.marker))
    }
    return drawBehind {
        val thickness = stage.dp(2).toPx()
        val y = size.height - thickness / 2
        drawLine(Color(dressing.paperInk), Offset(0f, y), Offset(size.width, y), thickness)
    }
}
