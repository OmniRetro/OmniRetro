package dev.neolao.omniretro.companion

import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.webkit.WebView
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import dev.neolao.omniretro.R
import dev.neolao.omniretro.touch.Rect

private val BAR_HEIGHT = 36.dp

/** Square side, dp. */
const val UNFOLD_BUTTON_SIZE = 48f
private const val UNFOLD_ALPHA = 0.6f

/** Without the focus, which would give the presses of the gamepad to this element instead of the game. The pause menu does the same. */
private fun Modifier.outOfGamepadReach(): Modifier = focusProperties { canFocus = false }

/** The companion at [place], the page [web], under a bar with its [name] that folds it; no bar without [onFold]. */
@Composable
fun CompanionArea(
    name: String,
    web: WebView,
    place: Rect,
    onFold: (() -> Unit)?,
) {
    Column(Modifier.offset(place.left.dp, place.top.dp).size(place.width.dp, place.height.dp)) {
        if (onFold != null) {
            FoldBar(name, onFold)
        }
        AndroidView(
            // Alone, a web view draws its background over the whole window.
            factory = { context ->
                FrameLayout(context).apply {
                    // The page may still be in the place it leaves.
                    (web.parent as? FrameLayout)?.removeView(web)
                    addView(web, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
                }
            },
            modifier = Modifier.fillMaxSize().clipToBounds(),
            onRelease = { it.removeAllViews() },
        )
    }
}

@Composable
private fun FoldBar(
    name: String,
    onFold: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(BAR_HEIGHT)
            .background(MaterialTheme.colorScheme.surface)
            .outOfGamepadReach()
            .clickable(
                onClickLabel = stringResource(R.string.pause_companion_hide),
                role = Role.Button,
                onClick = onFold,
            ).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            name,
            Modifier.weight(1f),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelLarge,
        )
        Icon(
            Icons.Rounded.KeyboardArrowUp,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
fun UnfoldButton(
    place: Rect,
    onUnfold: () -> Unit,
) {
    Box(
        Modifier
            .offset(place.left.dp, place.top.dp)
            .size(place.width.dp, place.height.dp)
            .outOfGamepadReach()
            .clickable(role = Role.Button, onClick = onUnfold)
            .padding(8.dp)
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = UNFOLD_ALPHA), MaterialTheme.shapes.small),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Rounded.KeyboardArrowDown,
            contentDescription = stringResource(R.string.pause_companion_show),
            tint = MaterialTheme.colorScheme.onSurface,
        )
    }
}
