package dev.neolao.omniretro.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.neolao.omniretro.R
import dev.neolao.omniretro.library.Game
import dev.neolao.omniretro.ui.ROW_MIN_HEIGHT
import dev.neolao.omniretro.ui.focusRing

private val ROW_COVER = 48.dp

/** What tells [this] from the other games of a list: the same content can be in several files. */
internal fun Game.listId(): String = "$folderId/$path"

/** The favorite toggle of a game: a 48 dp touch target of its own, apart from the row it sits on. */
@Composable
fun FavoriteStar(
    favorite: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    /** The colour of the star of a favorite, to change on a ground the colours of the look are not made for. */
    starColor: Color = MaterialTheme.colorScheme.primary,
) {
    val label = if (favorite) R.string.library_remove_favorite else R.string.library_add_favorite
    val icon = if (favorite) R.drawable.ic_star else R.drawable.ic_star_border
    IconToggleButton(
        checked = favorite,
        onCheckedChange = { onToggle() },
        modifier = modifier.focusRing(CircleShape),
        colors = IconButtonDefaults.iconToggleButtonColors(checkedContentColor = starColor),
    ) {
        Icon(painterResource(icon), contentDescription = stringResource(label))
    }
}

/** Tap launches the game, long press opens its menu. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.gameClick(
    game: Game,
    ui: GameUi,
): Modifier = combinedClickable(onClick = { ui.onLaunch(game) }, onLongClick = { ui.onMenu(game, MenuOpener.Touch) })

/**
 * The game menu as a TalkBack custom action, for users who cannot long press, as the Y or MENU key of a gamepad or
 * remote, and as a hold on OK. It reads keys before [gameClick] does, so that a hold is not also a launch.
 */
@Composable
fun Modifier.gameMenuAction(
    game: Game,
    ui: GameUi,
): Modifier {
    val label = stringResource(R.string.game_menu_action)
    val okHold = remember { OkHold() }
    return onPreviewKeyEvent { event ->
        val keyCode = event.key.nativeKeyCode
        val isDown = event.type == KeyEventType.KeyDown
        val okAction = okHold.onKey(keyCode, isDown, event.nativeKeyEvent.repeatCount)
        val isMenuKey = opensGameMenu(keyCode)
        if (isMenuKey && event.type == KeyEventType.KeyUp) {
            ui.onMenu(game, MenuOpener.Key)
        }
        if (okAction == OkKeyAction.ConsumeAndOpenMenu) {
            ui.onMenu(game, MenuOpener.HoldOk)
        }
        // The press is consumed too: Android replaces a press of Y that nobody takes with Space or Back, depending on the pad.
        isMenuKey || okAction != OkKeyAction.Pass
    }.semantics {
        customActions =
            listOf(
                CustomAccessibilityAction(label) {
                    ui.onMenu(game, MenuOpener.Touch)
                    true
                },
            )
    }
}

/** A game as a row: cover, title, star; tapping the row launches it. */
@Composable
fun GameRow(
    game: Game,
    ui: GameUi,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .focusRing(MaterialTheme.shapes.small)
            .gameMenuAction(game, ui)
            .gameClick(game, ui)
            .heightIn(min = ROW_MIN_HEIGHT)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GameCover(
            game,
            ui,
            MaterialTheme.shapes.small,
            Modifier.size(ROW_COVER),
        )
        Text(
            game.title,
            Modifier.weight(1f).padding(horizontal = 12.dp),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        FavoriteStar(ui.isFavorite(game), { ui.onToggleFavorite(game) })
    }
}
