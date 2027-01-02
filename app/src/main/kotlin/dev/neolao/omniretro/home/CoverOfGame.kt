package dev.neolao.omniretro.home

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import dev.neolao.omniretro.cover.coverUrl
import dev.neolao.omniretro.library.Game
import dev.neolao.omniretro.ui.CoverInitials
import dev.neolao.omniretro.ui.GameCover

/** The cover of [game], with what [ui] knows of it. */
@Composable
fun GameCover(
    game: Game,
    ui: GameUi,
    shape: Shape,
    modifier: Modifier,
    onShape: (Float) -> Unit = {},
    placeholder: @Composable (coverless: Boolean) -> Unit = { CoverInitials(game.title) },
) {
    GameCover(
        game.title,
        game.coverUrl(),
        ui.download,
        ui.missing,
        shape,
        ui.keptCoverOf(game),
        ui.onMissingCoverOf(game),
        modifier,
        onShape,
        placeholder,
    )
}
