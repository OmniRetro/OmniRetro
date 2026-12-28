package dev.neolao.omniretro.game

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp

// The scrim colour, lighter than the menu's.
private const val CHIP_SCRIM_ALPHA = 0.7f

/** A chip over the picture; it takes no touch, so the controls under it keep working. */
@Composable
fun Chip(
    text: String,
    modifier: Modifier,
    style: TextStyle = LocalTextStyle.current,
) {
    Box(
        modifier
            .padding(8.dp)
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = CHIP_SCRIM_ALPHA), MaterialTheme.shapes.small)
            .padding(horizontal = 8.dp, vertical = 2.dp),
    ) {
        Text(text, color = MaterialTheme.colorScheme.onSurface, style = style)
    }
}
