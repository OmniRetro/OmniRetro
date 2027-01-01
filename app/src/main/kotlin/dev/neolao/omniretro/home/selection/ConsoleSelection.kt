package dev.neolao.omniretro.home.selection

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import coil.compose.AsyncImage
import dev.neolao.omniretro.R
import dev.neolao.omniretro.home.ScanProgress
import dev.neolao.omniretro.home.SettingsAccess
import dev.neolao.omniretro.home.SettingsButton
import dev.neolao.omniretro.home.groupName
import dev.neolao.omniretro.home.isOkKey
import dev.neolao.omniretro.home.moveOf
import dev.neolao.omniretro.home.staging.EmptyStage
import dev.neolao.omniretro.home.staging.LargestText
import dev.neolao.omniretro.home.staging.StageScale
import dev.neolao.omniretro.home.staging.groupPicture
import dev.neolao.omniretro.home.staging.isWide
import dev.neolao.omniretro.home.staging.motion
import dev.neolao.omniretro.home.staging.safeEdges
import dev.neolao.omniretro.home.staging.stageScaleOf
import dev.neolao.omniretro.library.GameGroup
import dev.neolao.omniretro.library.GameRecords
import dev.neolao.omniretro.library.LibraryState
import dev.neolao.omniretro.library.gamesOf
import dev.neolao.omniretro.library.groupCounts
import dev.neolao.omniretro.library.key
import dev.neolao.omniretro.ui.FocusForKeys
import dev.neolao.omniretro.ui.rememberAnimationsOn
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private const val WIDE_CHOSEN = 486
private const val TALL_CHOSEN = 470
private const val WIDE_OTHER = 118
private const val TALL_OTHER = 96
private const val GAP = 2.5f

// The foot of the name of a standing band: above the bottom of the screen, then under its middle.
private const val NAME_FOOT = 140
private const val NAME_FROM_MIDDLE = 130
private const val EDGE_SHARE = 0.15f
private const val DIM_PICTURE = 0.35f
private const val SHADOW_SHARE = 0.62f
private val CHOSEN_NAMES = listOf(112, 96, 80, 66, 54)
private val GREY = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

/**
 * The games played last, the favorites and the consoles in slanted bands, the chosen one wide and lit. A gesture along the
 * bands, a press on one or the directions choose it; a press on the chosen one opens its games.
 */
@Composable
fun ConsoleSelection(
    state: LibraryState,
    records: GameRecords,
    style: SelectionStyle,
    settings: SettingsAccess,
    onOpen: (GameGroup) -> Unit,
) {
    val counts = remember(state.games, records) { groupCounts(state.games, records) }
    val groups = remember(counts) { counts.keys.toList() }
    if (groups.isEmpty()) {
        EmptyStage(state, settings)
        return
    }
    var wanted by rememberSaveable { mutableStateOf<String?>(null) }

    // Read at each key: two of them can come before the bands are drawn again.
    fun chosenIndex(): Int = groups.indexOfFirst { it.id == wanted }.coerceAtLeast(0)
    val chosen = chosenIndex()
    val focus = remember { Animatable(chosen.toFloat()) }
    // A console found or lost by the scan moves the others.
    LaunchedEffect(groups) { focus.snapTo(chosen.toFloat()) }
    val animationsOn = rememberAnimationsOn()
    val scope = rememberCoroutineScope()
    val choose: (Int) -> Unit = { place ->
        val held = place.coerceIn(groups.indices)
        wanted = groups[held].id
        scope.launch { focus.animateTo(held.toFloat(), motion(animationsOn)) }
    }
    val stageFocus = remember { FocusRequester() }
    val settingsFocus = remember { FocusRequester() }
    FocusForKeys { stageFocus }
    BoxWithConstraints(Modifier.fillMaxSize().background(NIGHT)) {
        val edges = safeEdges()
        val wide = isWide(maxWidth.value, maxHeight.value)
        val stage = remember(maxWidth, maxHeight) { stageScaleOf(maxWidth.value, maxHeight.value) }
        val room = bandRoomOf(wide, maxWidth, maxHeight, stage)
        val bands by remember(groups, room) {
            derivedStateOf { bandsOf(groups.size, focus.value, room.sizes) }
        }
        val dragged =
            rememberDraggableState { distance ->
                val moved = (focus.value - distance / room.sizes.other).coerceIn(0f, groups.lastIndex.toFloat())
                scope.launch { focus.snapTo(moved) }
            }
        Box(
            Modifier
                .fillMaxSize()
                .draggable(dragged, room.orientation, onDragStopped = { choose(focus.value.roundToInt()) })
                .focusRequester(stageFocus)
                .onKeyEvent(
                    rememberStageKeys(
                        wide,
                        onMove = { choose(chosenIndex() + it) },
                        onSettings = { settingsFocus.requestFocus() },
                        onOpen = { onOpen(groups[chosenIndex()]) },
                    ),
                ).focusable()
                .screenLines(style.dressing.lines, stage),
        ) {
            groups.forEachIndexed { index, group ->
                val onScreen by remember(bands.size, room, index) {
                    derivedStateOf {
                        val band = bands[index]
                        val overhang = room.sizes.overhang
                        band.start < room.sizes.length + overhang && band.start + band.size > -overhang
                    }
                }
                if (onScreen) {
                    val press = {
                        if (index == chosen) {
                            onOpen(group)
                        } else {
                            choose(index)
                        }
                    }
                    ConsoleBand(group, index == chosen, { bands[index] }, room, style, stage, press)
                }
            }
            val nearest by remember { derivedStateOf { focus.value.roundToInt() } }
            val group = groups[nearest.coerceIn(groups.indices)]
            val favorites =
                remember(state.games, records, group) {
                    gamesOf(group, state.games, records).count { it.key in records.favorites }
                }
            ChosenConsole(
                group,
                counts.getValue(group),
                favorites,
                wide,
                edges.top,
                style,
                stage,
                Modifier.chosenPlace({ bands[nearest.coerceIn(bands.indices)] }, room) {
                    1 - 2 * abs(focus.value - nearest)
                },
            )
        }
        // The names of the bands pass under the clock of the phone.
        Box(
            Modifier
                .fillMaxWidth()
                .height(edges.top * 1.5f)
                .background(Brush.verticalGradient(listOf(NIGHT.copy(alpha = 0.85f), Color.Transparent))),
        )
        CompositionLocalProvider(LocalContentColor provides Color.White) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = edges.top + stage.dp(8), end = edges.end + stage.dp(12))
                    .focusRequester(settingsFocus)
                    .onPreviewKeyEvent { event ->
                        val leaves = leavesSettings(event.key.nativeKeyCode, wide)
                        if (leaves && event.type == KeyEventType.KeyDown) {
                            stageFocus.requestFocus()
                        }
                        leaves
                    }.background(NIGHT.copy(alpha = 0.55f), CircleShape),
            ) { SettingsButton(settings) }
            Box(Modifier.align(Alignment.BottomStart).padding(start = edges.start, bottom = edges.bottom)) {
                ScanProgress(state)
            }
        }
    }
}

/** The settings are in the top right corner: above the standing bands, on the right of the lying ones. */
private fun reachesSettings(
    keyCode: Int,
    wide: Boolean,
): Boolean {
    if (wide) {
        return moveOf(keyCode, vertical = true) < 0
    }
    return moveOf(keyCode, vertical = false) > 0
}

private fun leavesSettings(
    keyCode: Int,
    wide: Boolean,
): Boolean {
    if (wide) {
        return moveOf(keyCode, vertical = true) > 0
    }
    return moveOf(keyCode, vertical = false) < 0
}

/** The bands stand side by side in landscape and lie on each other in portrait. */
private class BandRoom(
    val wide: Boolean,
    val sizes: BandSizes,
    /** How far a band leans, or rises when it lies, in pixels. */
    val slant: Float,
    /** The side of the screen the bands go across, in pixels. */
    val across: Int,
) {
    val orientation: Orientation
        get() {
            if (wide) {
                return Orientation.Horizontal
            }
            return Orientation.Vertical
        }
}

@Composable
private fun bandRoomOf(
    wide: Boolean,
    width: Dp,
    height: Dp,
    stage: StageScale,
): BandRoom {
    val density = LocalDensity.current
    return remember(wide, width, height, stage, density) {
        with(density) {
            if (wide) {
                val slant = height.toPx() * LEAN
                val sizes =
                    BandSizes(width.toPx(), slant / 2, stage.dp(WIDE_CHOSEN).toPx(), stage.dp(WIDE_OTHER).toPx())
                BandRoom(true, sizes, slant, height.roundToPx())
            } else {
                val slant = width.toPx() * RISE
                val sizes =
                    BandSizes(height.toPx(), slant / 2, stage.dp(TALL_CHOSEN).toPx(), stage.dp(TALL_OTHER).toPx())
                BandRoom(false, sizes, slant, width.roundToPx())
            }
        }
    }
}

/** The keys of the stage: along the bands to choose, away from them for the settings, OK to open. */
@Composable
private fun rememberStageKeys(
    wide: Boolean,
    onMove: (Int) -> Unit,
    onSettings: () -> Unit,
    onOpen: () -> Unit,
): (KeyEvent) -> Boolean {
    // The release of a press begun on another screen opens nothing.
    var pressed by remember { mutableStateOf(false) }
    return keys@{ event ->
        val code = event.key.nativeKeyCode
        val down = event.type == KeyEventType.KeyDown
        val move = moveOf(code, vertical = !wide)
        if (move != 0) {
            if (down) {
                onMove(move)
            }
            return@keys true
        }
        if (reachesSettings(code, wide)) {
            if (down) {
                onSettings()
            }
            return@keys true
        }
        if (!isOkKey(code)) {
            return@keys false
        }
        if (!down && pressed) {
            onOpen()
        }
        pressed = down
        true
    }
}

/** Puts the element where [band] is, the slanted ends included. */
private fun Modifier.bandPlace(
    band: () -> Band,
    room: BandRoom,
): Modifier =
    layout { measurable, constraints ->
        val place = band()
        val along = (place.size + room.slant).roundToInt()
        val start = (place.start - room.slant / 2).roundToInt()
        var size = Constraints.fixed(along, room.across)
        if (!room.wide) {
            size = Constraints.fixed(room.across, along)
        }
        val placeable = measurable.measure(size)
        layout(constraints.maxWidth, constraints.maxHeight) {
            if (room.wide) {
                placeable.place(start, 0)
            } else {
                placeable.place(0, start)
            }
        }
    }

/** Puts the element, as large as the screen, so that its middle is the one of [band], seen by [strength]. */
private fun Modifier.chosenPlace(
    band: () -> Band,
    room: BandRoom,
    strength: () -> Float,
): Modifier =
    graphicsLayer {
        val shift = band().centre - room.sizes.length / 2
        if (room.wide) {
            // The first and the last bands go past the screen, what is written on them does not.
            val farthest = maxOf((room.sizes.length - room.sizes.chosen) / 2 - room.slant * EDGE_SHARE, 0f)
            translationX = shift.coerceIn(-farthest, farthest)
        } else {
            translationY = shift
        }
        alpha = strength().coerceIn(0f, 1f)
    }

@Composable
private fun ConsoleBand(
    group: GameGroup,
    chosen: Boolean,
    band: () -> Band,
    room: BandRoom,
    style: SelectionStyle,
    stage: StageScale,
    onPress: () -> Unit,
) {
    val color = Color(style.dressing.bandOf(group))
    val name = groupName(group)
    val density = LocalDensity.current
    val shape =
        remember(room, stage, density) {
            val gap = with(density) { stage.dp(GAP).toPx() }
            if (room.wide) {
                standingBand(room.slant, gap)
            } else {
                lyingBand(room.slant, gap)
            }
        }
    Box(
        Modifier
            .bandPlace(band, room)
            .clip(shape)
            .drawBehind {
                val light = band().light
                drawRect(UNLIT)
                val top = color.copy(alpha = 0.47f + 0.53f * light)
                val foot = color.copy(alpha = 0.13f + 0.87f * light)
                drawRect(Brush.verticalGradient(listOf(top, foot)))
                if (light > 0f) {
                    val glow = Color.White.copy(alpha = 0.42f * light)
                    val middle = Offset(size.width * 0.52f, size.height * 0.36f)
                    val reach = minOf(size.width, size.height) * 0.62f
                    drawRect(Brush.radialGradient(listOf(glow, Color.Transparent), middle, reach))
                }
            }.focusProperties { canFocus = false }
            .clickable(interactionSource = null, indication = null, onClick = onPress)
            .semantics {
                contentDescription = name
                selected = chosen
            },
    ) {
        val dim = Modifier.graphicsLayer { alpha = 1 - band().light }
        if (room.wide) {
            DimPicture(group, stage, dim.align(Alignment.Center))
            Text(
                name,
                dim
                    .align(Alignment.BottomCenter)
                    .offset(stage.dp(NAME_FROM_MIDDLE * -LEAN))
                    .padding(bottom = stage.dp(NAME_FOOT))
                    .graphicsLayer {
                        // Along the middle of the band, from the foot of the name.
                        rotationZ = tiltOf(LEAN)
                        transformOrigin = TransformOrigin(0.5f, 1f)
                    }.upwards(),
                maxLines = 1,
                softWrap = false,
                style = style.title(stage.sp(33), Color.White),
            )
        } else {
            DimPicture(group, stage, dim.align(Alignment.CenterEnd))
            Text(
                name,
                dim
                    .align(
                        Alignment.CenterStart,
                    ).padding(start = stage.dp(28))
                    .graphicsLayer { rotationZ = -tiltOf(RISE) },
                maxLines = 1,
                softWrap = false,
                style = style.title(stage.sp(40), Color.White),
            )
        }
    }
}

@Composable
private fun DimPicture(
    group: GameGroup,
    stage: StageScale,
    modifier: Modifier,
) {
    AsyncImage(
        groupPicture(group),
        contentDescription = null,
        modifier.requiredSize(stage.dp(300), stage.dp(190)),
        alpha = DIM_PICTURE,
        colorFilter = GREY,
        contentScale = ContentScale.Fit,
    )
}

/** The chosen console in front of its band: its picture, its giant name and how many games it has. */
@Composable
private fun ChosenConsole(
    group: GameGroup,
    gameCount: Int,
    favoriteCount: Int,
    wide: Boolean,
    top: Dp,
    style: SelectionStyle,
    stage: StageScale,
    modifier: Modifier,
) {
    Box(modifier.fillMaxSize().clearAndSetSemantics {}) {
        val color = Color(style.dressing.bandOf(group))
        val density = LocalDensity.current
        val shadow = hardShadow(lerp(color, Color.Black, SHADOW_SHARE), with(density) { stage.dp(6).toPx() })
        var facts = pluralStringResource(R.plurals.library_game_count, gameCount, gameCount)
        if (favoriteCount > 0 && group != GameGroup.Favorites) {
            facts += ", " + pluralStringResource(R.plurals.library_favorite_count, favoriteCount, favoriteCount)
        }
        val lines = @Composable {
            LargestText(
                groupName(group),
                CHOSEN_NAMES,
                1,
                { style.title(stage.sp(it), Color.White, shadow) },
                Modifier,
            )
            Text(facts, Modifier.offset(stage.dp(-14)), maxLines = 1, style = style.label(stage.sp(27), Color.White))
        }
        if (wide) {
            ChosenPicture(group, stage, Modifier.offset(y = stage.dp(12)).size(stage.dp(470), stage.dp(290)))
            Column(
                Modifier.align(Alignment.BottomCenter).padding(bottom = stage.dp(20)).width(stage.dp(450)),
                Arrangement.spacedBy(stage.dp(10)),
            ) { lines() }
            SlantedTag(
                style.text(CHOOSE_TEXT),
                25,
                stage.dp(9),
                style,
                stage,
                Modifier.align(Alignment.TopCenter).offset(stage.dp(16), maxOf(top, stage.dp(24))),
            )
        } else {
            ChosenPicture(group, stage, Modifier.offset(y = stage.dp(-62)).size(stage.dp(430), stage.dp(270)))
            Column(
                Modifier.align(Alignment.Center).offset(y = stage.dp(128)).width(stage.dp(420)),
                Arrangement.spacedBy(stage.dp(8)),
            ) { lines() }
        }
    }
}

@Composable
private fun BoxScope.ChosenPicture(
    group: GameGroup,
    stage: StageScale,
    modifier: Modifier,
) {
    val picture = groupPicture(group)
    val place = Modifier.align(Alignment.Center).then(modifier)
    AsyncImage(
        picture,
        contentDescription = null,
        Modifier.offset(stage.dp(8), stage.dp(14)).then(place),
        alpha = 0.3f,
        colorFilter = ColorFilter.tint(Color.Black),
    )
    AsyncImage(picture, contentDescription = null, place)
}
