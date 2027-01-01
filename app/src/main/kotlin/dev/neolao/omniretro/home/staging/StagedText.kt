package dev.neolao.omniretro.home.staging

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit

// The first line and the last one are as high as the others, whatever the font asks for.
private val WHOLE_LINES = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

/** A text of a staging, its lines [line] times as high as its [size]. */
internal fun stagedText(
    font: FontFamily,
    size: TextUnit,
    color: Color,
    line: Float,
    shadow: Shadow? = null,
) = TextStyle(
    color,
    size,
    fontFamily = font,
    lineHeight = size * line,
    shadow = shadow,
    lineHeightStyle = WHOLE_LINES,
    platformStyle = PlatformTextStyle(includeFontPadding = false),
)
