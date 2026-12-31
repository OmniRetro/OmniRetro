package dev.neolao.omniretro.home.bedroom

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import dev.neolao.omniretro.ui.FitText
import dev.neolao.omniretro.ui.focusRing

/** A round-ended button of the room, in the ink [ink] on [ground]. */
@Composable
fun Pill(
    text: String,
    ground: Color,
    ink: Color,
    textStyle: TextStyle,
    room: RoomScale,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .focusRing(CircleShape)
            .clip(CircleShape)
            .background(ground)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = PILL_HEIGHT)
            .padding(horizontal = room.dp(20)),
        contentAlignment = Alignment.Center,
    ) {
        FitText(text, style = textStyle.copy(color = ink))
    }
}

private val PILL_HEIGHT = 40.dp

/** A button in the shade of the room, for what is not its main action. */
@Composable
fun DarkPill(
    text: String,
    style: BedroomStyle,
    room: RoomScale,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Pill(
        text,
        Color.Black.copy(alpha = 0.55f),
        Color.White,
        style.label(room.sp(22), Color.White),
        room,
        onClick,
        modifier,
    )
}
