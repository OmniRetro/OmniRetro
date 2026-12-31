package dev.neolao.omniretro.home.bedroom

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.neolao.omniretro.ui.rememberAnimationsOn

private const val SWITCH_ON_MILLIS = 220
private const val CLOSED = 0.03f
private const val SCANLINE_STEP = 4f
private const val ANTENNA_ROOM = 46
private const val DIALS = 2
private const val GRILLE_STEP = 10f
private val FRAME_TOP = Color(0xFF4A474D)
private val FRAME_MIDDLE = Color(0xFF242227)
private val FRAME_BOTTOM = Color(0xFF161518)
private val SCREEN_EDGE = Color(0xFF0B0B0D)
private val SCREEN_TEXT = Color(0xFF7DFF8A)
private val SCREEN_TEXT_LIGHT = Color(0xFF2BFF48)
private val POWER_LIGHT = Color(0xFFFF4A3A)
private val BUTTON = Color(0xFF0C0C0E)
private val CASE_WOOD = listOf(Color(0xFFA9602F), Color(0xFF7C4320), Color(0xFF9A5529), Color(0xFF6E3A1B))
private val TRIM = Color(0xFFA9A294)
private val PANEL = listOf(Color(0xFFCFC7B4), Color(0xFFA59C88))
private val DIAL = listOf(Color(0xFF5A5650), Color(0xFF17140F))
private val DIAL_EDGE = Color(0xFFE6DFCF)
private val GRILLE = Color(0xFF3A352C)
private val ANTENNA = Color(0xFFB9BCC2)
private val SILVER = listOf(Color(0xFFE4E7EC), Color(0xFFB3B8C1), Color(0xFF8D929C))
private val SPEAKER = Color(0xFFA4A9B3)
private val SPEAKER_HOLE = Color(0xFF5B606B)
private val SILVER_BUTTON = Color(0xFF7D828D)
private val GREEN_LIGHT = Color(0xFF56E07A)

/** A television of the days of the console, drawn 430 units wide and 322 high, around its [screen], which gets the radius of its corners. */
@Composable
fun Television(
    model: TelevisionModel,
    room: RoomScale,
    modifier: Modifier,
    screen: @Composable (Dp) -> Unit,
) {
    when (model) {
        TelevisionModel.Wooden -> WoodenTelevision(room, modifier) { screen(room.dp(46)) }
        TelevisionModel.Dark -> DarkTelevision(room, modifier) { screen(room.dp(26)) }
        TelevisionModel.Silver -> SilverTelevision(room, modifier) { screen(room.dp(6)) }
    }
}

@Composable
private fun WoodenTelevision(
    room: RoomScale,
    modifier: Modifier,
    screen: @Composable () -> Unit,
) {
    val body = RoundedCornerShape(room.dp(14))
    Box(modifier.antenna(room).padding(top = room.dp(ANTENNA_ROOM))) {
        Row(
            Modifier
                .fillMaxSize()
                .shadow(room.dp(24), body)
                .clip(body)
                .background(
                    Brush.verticalGradient(
                        CASE_WOOD,
                        endY = with(LocalDensity.current) { room.dp(34).toPx() },
                        tileMode = TileMode.Mirror,
                    ),
                ).border(1.dp, Color.White.copy(alpha = 0.2f), body)
                .padding(room.dp(16)),
            Arrangement.spacedBy(room.dp(14)),
        ) {
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(TRIM, RoundedCornerShape(room.dp(36)))
                    .padding(room.dp(3))
                    .background(SCREEN_EDGE, RoundedCornerShape(room.dp(34)))
                    .padding(room.dp(13)),
            ) { screen() }
            Column(
                Modifier
                    .width(room.dp(76))
                    .fillMaxHeight()
                    .background(Brush.verticalGradient(PANEL), RoundedCornerShape(room.dp(8)))
                    .padding(room.dp(12)),
                Arrangement.spacedBy(room.dp(16)),
                Alignment.CenterHorizontally,
            ) {
                repeat(DIALS) { Dial(room) }
                Box(Modifier.fillMaxSize().grille(room))
            }
        }
    }
}

@Composable
private fun Dial(room: RoomScale) {
    Box(
        Modifier
            .size(room.dp(48))
            .background(Brush.radialGradient(DIAL), CircleShape)
            .border(room.dp(3), DIAL_EDGE, CircleShape),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(Modifier.padding(top = room.dp(6)).size(room.dp(4), room.dp(18)).background(DIAL_EDGE))
    }
}

/** Two rods in a V above the television. */
private fun Modifier.antenna(room: RoomScale): Modifier =
    drawBehind {
        val foot = room.dp(ANTENNA_ROOM).toPx()
        val apart = room.dp(18).toPx()
        val spread = room.dp(52).toPx()
        val width = room.dp(4).toPx()
        drawLine(ANTENNA, Offset(center.x - apart, foot), Offset(center.x - spread, 0f), width, StrokeCap.Round)
        drawLine(ANTENNA, Offset(center.x + apart, foot), Offset(center.x + spread, 0f), width, StrokeCap.Round)
    }

private fun Modifier.grille(room: RoomScale): Modifier =
    drawBehind {
        val step = room.dp(GRILLE_STEP).toPx()
        var y = 0f
        while (y < size.height) {
            drawRect(GRILLE, Offset(0f, y), Size(size.width, room.dp(4).toPx()))
            y += step
        }
    }

@Composable
private fun DarkTelevision(
    room: RoomScale,
    modifier: Modifier,
    screen: @Composable () -> Unit,
) {
    val body = RoundedCornerShape(room.dp(26), room.dp(26), room.dp(20), room.dp(20))
    Box(
        modifier
            .shadow(room.dp(24), body)
            .background(
                Brush.linearGradient(0f to FRAME_TOP, 0.6f to FRAME_MIDDLE, 1f to FRAME_BOTTOM),
                body,
            ).border(
                1.dp,
                Brush.verticalGradient(0f to Color.White.copy(alpha = 0.25f), 0.1f to Color.Transparent),
                body,
            ),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(start = room.dp(17), top = room.dp(15), end = room.dp(17), bottom = room.dp(31))
                .background(SCREEN_EDGE, RoundedCornerShape(room.dp(32)))
                .padding(room.dp(7)),
        ) { screen() }
        Row(
            Modifier.align(Alignment.BottomEnd).padding(end = room.dp(34), bottom = room.dp(9)),
            Arrangement.spacedBy(room.dp(13)),
        ) {
            for (light in listOf(BUTTON, BUTTON, POWER_LIGHT)) {
                Box(Modifier.size(room.dp(12)).background(light, CircleShape))
            }
        }
    }
}

@Composable
private fun SilverTelevision(
    room: RoomScale,
    modifier: Modifier,
    screen: @Composable () -> Unit,
) {
    val body = RoundedCornerShape(room.dp(16), room.dp(16), room.dp(24), room.dp(24))
    Box(
        modifier
            .shadow(room.dp(24), body)
            .background(Brush.verticalGradient(SILVER), body)
            .border(1.dp, Color.White.copy(alpha = 0.6f), body),
    ) {
        Row(
            Modifier
                .fillMaxSize()
                .padding(start = room.dp(11), top = room.dp(18), end = room.dp(11), bottom = room.dp(48)),
            Arrangement.spacedBy(room.dp(11)),
        ) {
            Box(
                Modifier
                    .padding(vertical = room.dp(16))
                    .width(room.dp(22))
                    .fillMaxHeight()
                    .speaker(room),
            )
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(SCREEN_EDGE, RoundedCornerShape(room.dp(10)))
                    .padding(room.dp(11)),
            ) { screen() }
            Box(
                Modifier
                    .padding(vertical = room.dp(16))
                    .width(room.dp(22))
                    .fillMaxHeight()
                    .speaker(room),
            )
        }
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = room.dp(18))
                .size(room.dp(68), room.dp(14))
                .background(SILVER_BUTTON, CircleShape),
        )
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .padding(start = room.dp(52), bottom = room.dp(19))
                .size(room.dp(12))
                .background(GREEN_LIGHT, CircleShape),
        )
    }
}

private fun Modifier.speaker(room: RoomScale): Modifier =
    background(SPEAKER, RoundedCornerShape(room.dp(8))).drawBehind {
        val step = room.dp(6).toPx()
        val columns = (size.width / step).toInt()
        val rows = (size.height / step).toInt()
        val start = Offset((size.width - (columns - 1) * step) / 2, (size.height - (rows - 1) * step) / 2)
        for (row in 0 until rows) {
            for (column in 0 until columns) {
                drawCircle(SPEAKER_HOLE, room.dp(1.3f).toPx(), start + Offset(column * step, row * step))
            }
        }
    }

/**
 * The glass of a television, with the [title] of the game written on its [picture]. The picture opens from a line each
 * time [openingKey] changes, unless the animations of the phone are off.
 */
@Composable
fun TelevisionScreen(
    title: String,
    openingKey: Any,
    corner: Dp,
    room: RoomScale,
    style: BedroomStyle,
    picture: @Composable () -> Unit,
) {
    val animationsOn = rememberAnimationsOn()
    val opening = remember { Animatable(1f) }
    LaunchedEffect(openingKey) {
        if (animationsOn) {
            opening.snapTo(CLOSED)
            opening.animateTo(1f, tween(SWITCH_ON_MILLIS))
        }
    }
    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(corner)).background(Color.Black)) {
        Box(Modifier.fillMaxSize().graphicsLayer { scaleY = opening.value }) { picture() }
        if (style.dressing.scanlines) {
            Box(Modifier.fillMaxSize().drawnOnce().cathodeRay(room))
        }
        Text(
            "▶ ${title.uppercase()}",
            Modifier
                .padding(start = room.dp(18), top = room.dp(14), end = room.dp(18))
                .background(Color.Black.copy(alpha = 0.67f))
                .padding(horizontal = room.dp(10), vertical = room.dp(2)),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            style =
                TextStyle(
                    color = SCREEN_TEXT,
                    fontFamily = style.screenFont,
                    fontSize = room.sp(30),
                    lineHeight = room.sp(28),
                    shadow =
                        Shadow(
                            SCREEN_TEXT_LIGHT,
                            blurRadius = with(LocalDensity.current) { room.dp(9).toPx() },
                        ),
                ),
        )
    }
}

/** The lines of a cathode ray tube, the light of the room on its glass and the shade of its curved edges. */
internal fun Modifier.cathodeRay(room: RoomScale): Modifier =
    drawBehind {
        val step = room.dp(SCANLINE_STEP).toPx()
        var y = 0f
        while (y < size.height) {
            drawRect(Color.Black.copy(alpha = 0.2f), Offset(0f, y), Size(size.width, step / 2))
            y += step
        }
        ellipse(
            Offset(size.width * 0.3f, size.height * 0.16f),
            Size(size.width, size.height * 1.2f),
            0f to Color.White.copy(alpha = 0.26f),
            0.36f to Color.Transparent,
        )
        ellipse(
            Offset(size.width / 2, size.height / 2),
            Size(size.width * 0.71f, size.height * 0.71f),
            0.58f to Color.Transparent,
            1f to Color.Black.copy(alpha = 0.6f),
        )
    }
