package dev.neolao.omniretro.home.magazine

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.toUpperCase
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.neolao.omniretro.R
import dev.neolao.omniretro.home.ScanProgress
import dev.neolao.omniretro.home.SettingsAccess
import dev.neolao.omniretro.home.SettingsButton
import dev.neolao.omniretro.home.groupName
import dev.neolao.omniretro.home.moveOf
import dev.neolao.omniretro.home.playedDay
import dev.neolao.omniretro.home.staging.Edges
import dev.neolao.omniretro.home.staging.EmptyStage
import dev.neolao.omniretro.home.staging.LargestText
import dev.neolao.omniretro.home.staging.StageScale
import dev.neolao.omniretro.home.staging.groupPicture
import dev.neolao.omniretro.home.staging.isWide
import dev.neolao.omniretro.home.staging.plainTitle
import dev.neolao.omniretro.home.staging.safeEdges
import dev.neolao.omniretro.home.staging.stageScaleOf
import dev.neolao.omniretro.library.Game
import dev.neolao.omniretro.library.GameGroup
import dev.neolao.omniretro.library.GameRecords
import dev.neolao.omniretro.library.LibraryState
import dev.neolao.omniretro.library.gamesOf
import dev.neolao.omniretro.library.groupCounts
import dev.neolao.omniretro.library.key
import dev.neolao.omniretro.ui.BarsOver
import dev.neolao.omniretro.ui.FitText
import dev.neolao.omniretro.ui.FocusForKeys
import dev.neolao.omniretro.ui.MIN_TOUCH_TARGET
import dev.neolao.omniretro.ui.focusRing
import dev.neolao.omniretro.ui.rememberAnimationsOn
import kotlinx.coroutines.launch

private const val WIDE_TITLE = 248
private const val TALL_TITLE = 236
private val HEADLINE_SIZES = listOf(44, 36, 28)
private const val PICTURE_TILT = -7f
private const val CORNER_TILT = -9f
private const val STICKER_TILT = 12f

/**
 * A cover per group: the games played last, the favorites, then each console. A gesture sideways or the directions turn the
 * page, a press opens the games of the one shown.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ConsoleCovers(
    state: LibraryState,
    records: GameRecords,
    style: MagazineStyle,
    settings: SettingsAccess,
    onOpen: (GameGroup) -> Unit,
) {
    val groups = remember(state.games, records) { groupCounts(state.games, records).keys.toList() }
    if (groups.isEmpty()) {
        EmptyStage(state, settings)
        return
    }
    var wanted by rememberSaveable { mutableStateOf<String?>(null) }
    val pageCount by rememberUpdatedState(groups.size)
    val pager = remember { PagerState(groups.indexOfFirst { it.id == wanted }.coerceAtLeast(0)) { pageCount } }
    // A console found by the scan or a first favorite moves the others: the page stays the one of its console.
    LaunchedEffect(groups) {
        pager.scrollToPage(groups.indexOfFirst { it.id == wanted }.coerceAtLeast(0))
        snapshotFlow { pager.targetPage }.collect { wanted = groups.getOrNull(it)?.id }
    }
    val animationsOn = rememberAnimationsOn()
    val scope = rememberCoroutineScope()
    // The page asked for by the keys until it is there: the pager knows it only once it starts to turn, after a second key.
    var aimed by remember { mutableStateOf<Int?>(null) }

    fun aimedPage(): Int = aimed ?: pager.targetPage

    fun turnTo(page: Int) {
        if (page !in groups.indices) {
            return
        }
        aimed = page
        scope.launch {
            try {
                if (animationsOn) {
                    pager.animateScrollToPage(page)
                } else {
                    pager.scrollToPage(page)
                }
            } finally {
                // A later key aims further, and a finger takes the page over.
                if (aimed == page) {
                    aimed = null
                }
            }
        }
    }
    val shown = groups[pager.currentPage.coerceIn(groups.indices)]
    val openFocus = remember { FocusRequester() }
    FocusForKeys { openFocus }
    BarsOver(darkPage = isDark(style.dressing.coverOf(shown).ground), isDark = style.dark)
    BoxWithConstraints(
        Modifier.fillMaxSize().onPreviewKeyEvent { event ->
            val turn = moveOf(event.key.nativeKeyCode, vertical = false)
            if (turn != 0 && event.type == KeyEventType.KeyDown) {
                turnTo(aimedPage() + turn)
            }
            turn != 0
        },
    ) {
        val edges = safeEdges()
        val width = maxWidth
        val height = maxHeight
        val stage = remember(width, height) { stageScaleOf(width.value, height.value) }
        val page = PageSize(width, height, edges, isWide(width.value, height.value))
        HorizontalPager(pager, Modifier.fillMaxSize(), key = { groups[it].id }) { index ->
            val group = groups[index]
            Box(
                Modifier.fillMaxSize().clickable(
                    interactionSource = null,
                    indication = null,
                    onClickLabel = style.text(OPEN_TEXT),
                ) { onOpen(group) },
            ) {
                val games = remember(state.games, records, group) { gamesOf(group, state.games, records) }
                val facts = coverFactsOf(games, records)
                ConsoleCover(group, facts, index + 1, groups.size, style, stage, page)
            }
        }
        CoverButtons(style, settings, stage, page, openFocus) {
            // The page being turned to, when pressed before it is there.
            onOpen(groups[aimedPage().coerceIn(groups.indices)])
        }
        Box(Modifier.align(Alignment.BottomStart).padding(start = edges.start, bottom = edges.bottom)) {
            CompositionLocalProvider(LocalContentColor provides Color(style.dressing.coverOf(shown).ink)) {
                ScanProgress(state)
            }
        }
    }
}

/** How big a page is, and what the system bars take of it. */
internal class PageSize(
    val width: Dp,
    val height: Dp,
    val edges: Edges,
    val wide: Boolean,
)

/** What a cover announces of the games of its console. */
private class CoverFacts(
    val gameCount: Int,
    val favoriteCount: Int,
    val lastPlayed: Long?,
    val lastTitle: String?,
)

@Composable
private fun coverFactsOf(
    games: List<Game>,
    records: GameRecords,
): CoverFacts =
    remember(games, records) {
        val last = games.filter { it.key in records.launchedAt }.maxByOrNull { records.launchedAt.getValue(it.key) }
        CoverFacts(
            games.size,
            games.count { it.key in records.favorites },
            last?.let { records.launchedAt[it.key] },
            last?.title?.let(::plainTitle),
        )
    }

@Composable
private fun ConsoleCover(
    group: GameGroup,
    facts: CoverFacts,
    number: Int,
    count: Int,
    style: MagazineStyle,
    stage: StageScale,
    page: PageSize,
) {
    val colors = style.dressing.coverOf(group)
    val name = groupName(group)
    Box(Modifier.fillMaxSize().clipToBounds().printed(colors, style.dressing.halftone, stage)) {
        var largest = stage.dp(TALL_TITLE)
        var maxLines = 2
        if (page.wide) {
            largest = stage.dp(WIDE_TITLE)
            maxLines = 1
        }
        Box(
            Modifier.padding(top = page.edges.top).semantics {
                heading()
                contentDescription = name
            },
        ) {
            GiantTitle(name.toUpperCase(Locale.current), page.width, largest, maxLines, Color(colors.title), style)
        }
        BlackCorner(style, stage, page.wide)
        if (page.wide) {
            WideCover(group, facts, number, count, style, stage, page)
        } else {
            TallCover(group, facts, number, count, style, stage, page)
        }
    }
}

@Composable
private fun BoxScope.BlackCorner(
    style: MagazineStyle,
    stage: StageScale,
    wide: Boolean,
) {
    var width = 520
    if (wide) {
        width = 560
    }
    Box(
        Modifier
            .align(Alignment.BottomEnd)
            .offset(stage.dp(60), stage.dp(120))
            .size(stage.dp(width), stage.dp(330))
            .rotate(CORNER_TILT)
            .background(Color(style.dressing.corner)),
    )
}

@Composable
private fun BoxScope.WideCover(
    group: GameGroup,
    facts: CoverFacts,
    number: Int,
    count: Int,
    style: MagazineStyle,
    stage: StageScale,
    page: PageSize,
) {
    // Narrower on a squarer screen, where it would reach the buttons.
    val pictureWidth = minOf(stage.dp(590), page.width * 0.58f)
    CutOut(
        groupPicture(group),
        stage,
        PICTURE_TILT,
        Modifier
            .offset(page.width * 0.62f - pictureWidth / 2, page.height * 0.62f - stage.dp(170))
            .size(pictureWidth, stage.dp(340)),
    )
    Column(
        Modifier
            .align(Alignment.BottomStart)
            .padding(start = page.edges.start + stage.dp(36), bottom = page.edges.bottom + stage.dp(36))
            .width(stage.dp(290)),
        Arrangement.spacedBy(stage.dp(12)),
    ) { CoverLines(group, facts, style, stage) }
    Sticker(
        number,
        count,
        group,
        style,
        stage,
        Modifier
            .align(Alignment.BottomEnd)
            .padding(end = page.edges.end + stage.dp(34), bottom = page.edges.bottom + stage.dp(152)),
    )
}

@Composable
private fun BoxScope.TallCover(
    group: GameGroup,
    facts: CoverFacts,
    number: Int,
    count: Int,
    style: MagazineStyle,
    stage: StageScale,
    page: PageSize,
) {
    CutOut(
        groupPicture(group),
        stage,
        PICTURE_TILT,
        Modifier
            .offset((page.width - stage.dp(450)) / 2, page.height * 0.46f - stage.dp(180))
            .size(stage.dp(450), stage.dp(360)),
    )
    Column(
        Modifier
            .align(Alignment.BottomStart)
            .padding(start = page.edges.start + stage.dp(26), bottom = page.edges.bottom + stage.dp(212))
            .width(stage.dp(290)),
        Arrangement.spacedBy(stage.dp(12)),
    ) { CoverLines(group, facts, style, stage) }
    Sticker(
        number,
        count,
        group,
        style,
        stage,
        Modifier
            .align(Alignment.BottomEnd)
            .padding(end = page.edges.end + stage.dp(24), bottom = page.edges.bottom + stage.dp(216)),
    )
}

/** The headlines of a cover: how many games, then the favorites and the last game played. */
@Composable
private fun CoverLines(
    group: GameGroup,
    facts: CoverFacts,
    style: MagazineStyle,
    stage: StageScale,
) {
    val ink = Color(style.dressing.coverOf(group).ink)
    val games = pluralStringResource(R.plurals.library_game_count, facts.gameCount, facts.gameCount)
    val headline = "$games\n${style.text(TAGLINE_TEXT)}"
    LargestText(headline, HEADLINE_SIZES, 2, { style.title(stage.sp(it), ink) }, Modifier)
    Column {
        val line = style.label(stage.sp(25), ink)
        val favorites = facts.favoriteCount
        if (favorites > 0) {
            CoverLine(pluralStringResource(R.plurals.library_favorite_count, favorites, favorites), line)
        }
        if (facts.lastPlayed != null && facts.lastTitle != null) {
            CoverLine(stringResource(R.string.library_last_played, playedDay(facts.lastPlayed)), line)
            CoverLine(facts.lastTitle, line)
        }
    }
}

@Composable
private fun CoverLine(
    text: String,
    style: TextStyle,
) {
    Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis, style = style)
}

/** The round sticker with the place of the cover among the others. */
@Composable
private fun Sticker(
    number: Int,
    count: Int,
    group: GameGroup,
    style: MagazineStyle,
    stage: StageScale,
    modifier: Modifier,
) {
    val ground = style.dressing.coverOf(group).sticker
    Box(
        modifier
            .size(stage.dp(128))
            .rotate(STICKER_TILT)
            .background(Color(ground), CircleShape)
            .padding(stage.dp(14)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            stringResource(R.string.library_page_number, number, count),
            textAlign = TextAlign.Center,
            maxLines = 2,
            style = style.title(stage.sp(25), Color(inkOn(ground))),
        )
    }
}

/** The settings and the way to the games, on the black corner. */
@Composable
private fun BoxScope.CoverButtons(
    style: MagazineStyle,
    settings: SettingsAccess,
    stage: StageScale,
    page: PageSize,
    openFocus: FocusRequester,
    onOpen: () -> Unit,
) {
    val ink = Color(inkOn(style.dressing.corner))
    // The picture of the console may come under them.
    val corner = Color(style.dressing.corner)
    Column(
        Modifier
            .align(Alignment.BottomEnd)
            .padding(end = page.edges.end + stage.dp(18), bottom = page.edges.bottom + stage.dp(12)),
        horizontalAlignment = Alignment.End,
    ) {
        CompositionLocalProvider(LocalContentColor provides ink) {
            Box(Modifier.background(corner, CircleShape)) { SettingsButton(settings) }
        }
        Box(
            Modifier
                .focusRequester(openFocus)
                .focusRing(RectangleShape)
                .background(corner)
                .clickable(role = Role.Button, onClick = onOpen)
                .heightIn(min = MIN_TOUCH_TARGET)
                .padding(horizontal = stage.dp(18)),
            contentAlignment = Alignment.Center,
        ) {
            FitText(style.text(OPEN_TEXT), style = style.title(stage.sp(30), ink))
        }
    }
}
