package dev.neolao.omniretro.home.bedroom

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import dev.neolao.omniretro.home.staging.StageScale
import dev.neolao.omniretro.ui.FitText

private const val WIDTH = 300
private const val PANEL_HEIGHT = 54
private val SIDE = Color(0xFF3A1F86)
private val SIDE_LIGHT = Color(0xFF5A35C4)
private val FRONT = Color(0xFF17121F)
private val SIGN = listOf(Color(0xFFFFF2B0), Color(0xFFFFC53D))
private val SIGN_TEXT = Color(0xFF5B1A8C)
private val PANEL = listOf(Color(0xFF2B2438), Color(0xFF120E1A))
private val STICK = Color(0xFFCCCCCC)
private val BALL = listOf(Color(0xFFFF8D7D), Color(0xFFC41F14))
private val BUTTONS = listOf(Color(0xFFFFC53D), Color(0xFF3FA9F5), Color(0xFF4FD06A))

/** The top of an arcade cabinet with the [title] of its game on the lit sign, around its [screen]. */
@Composable
fun ArcadeCabinet(
    title: String,
    room: StageScale,
    style: BedroomStyle,
    modifier: Modifier,
    screen: @Composable () -> Unit,
) {
    val body = RoundedCornerShape(topStart = room.dp(12), topEnd = room.dp(12))
    Box(modifier, contentAlignment = Alignment.BottomCenter) {
        Box(
            Modifier.width(room.dp(WIDTH)).fillMaxSize().shadow(room.dp(24), body).background(
                Brush.horizontalGradient(
                    0f to SIDE,
                    0.08f to SIDE_LIGHT,
                    0.09f to FRONT,
                    0.91f to FRONT,
                    0.92f to SIDE_LIGHT,
                    1f to SIDE,
                ),
                body,
            ),
        ) {
            Box(
                Modifier
                    .padding(start = room.dp(30), top = room.dp(8), end = room.dp(30))
                    .fillMaxWidth()
                    .height(room.dp(44))
                    .background(Brush.verticalGradient(SIGN), RoundedCornerShape(room.dp(6)))
                    .padding(horizontal = room.dp(10)),
                contentAlignment = Alignment.Center,
            ) { FitText(title, style = style.title(room.sp(26)).copy(color = SIGN_TEXT)) }
            Box(
                Modifier
                    .padding(
                        start = room.dp(38),
                        top = room.dp(62),
                        end = room.dp(38),
                        bottom = room.dp(PANEL_HEIGHT + 8),
                    ).fillMaxSize()
                    .clip(RoundedCornerShape(room.dp(12)))
                    .background(Color.Black),
            ) {
                screen()
                if (style.dressing.scanlines) {
                    Box(Modifier.fillMaxSize().drawnOnce().cathodeRay(room))
                }
            }
        }
        ControlPanel(room)
    }
}

@Composable
private fun BoxScope.ControlPanel(room: StageScale) {
    Box(
        Modifier
            .align(Alignment.BottomCenter)
            .width(room.dp(WIDTH + 16))
            .height(room.dp(PANEL_HEIGHT))
            .background(
                Brush.verticalGradient(PANEL),
                RoundedCornerShape(topStart = room.dp(8), topEnd = room.dp(8)),
            ),
    )
    Box(Modifier.align(Alignment.BottomCenter).width(room.dp(WIDTH)).height(room.dp(82))) {
        Box(
            Modifier
                .padding(start = room.dp(72), top = room.dp(16))
                .size(room.dp(6), room.dp(34))
                .background(STICK),
        )
        Box(
            Modifier
                .padding(start = room.dp(62))
                .size(room.dp(26))
                .background(Brush.radialGradient(BALL), CircleShape),
        )
        Row(
            Modifier.padding(start = room.dp(150), top = room.dp(44)),
            Arrangement.spacedBy(room.dp(12)),
        ) {
            for (color in BUTTONS) {
                Box(Modifier.size(room.dp(26), room.dp(18)).background(color, CircleShape))
            }
        }
    }
}
