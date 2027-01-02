package dev.neolao.omniretro.home.staging

import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import dev.neolao.omniretro.home.GameCover
import dev.neolao.omniretro.home.GameUi
import dev.neolao.omniretro.library.Game
import dev.neolao.omniretro.ui.COVER_RATIO

/** The cover of [game] as large as its place holds it whole: the boxes of the consoles are not all of the same shape. */
@Composable
fun WholeCover(
    game: Game,
    ui: GameUi,
    placeholder: @Composable (coverless: Boolean) -> Unit,
) {
    var shape by remember(game) { mutableFloatStateOf(COVER_RATIO) }
    GameCover(game, ui, RectangleShape, Modifier.aspectRatio(shape), onShape = { shape = it }, placeholder)
}
