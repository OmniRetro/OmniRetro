package dev.neolao.omniretro.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** The window width in dp from which the game page puts its cover beside its settings in landscape. */
const val WIDE_WINDOW_DP = 600

private val READING_WIDTH = 600.dp

/** Takes the full width up to 600 dp, centred on wide windows. */
fun Modifier.readingWidth(): Modifier =
    fillMaxWidth().wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = READING_WIDTH).fillMaxWidth()
