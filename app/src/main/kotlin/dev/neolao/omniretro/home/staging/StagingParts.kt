package dev.neolao.omniretro.home.staging

import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import dev.neolao.omniretro.library.GameGroup
import dev.neolao.omniretro.theme.assetAddress
import dev.neolao.omniretro.ui.FocusForKeys
import dev.neolao.omniretro.ui.focusEntersAt

/** The address the image loader reads the picture of [group] at, that of the console for a system. */
fun groupPicture(group: GameGroup): String = assetAddress("consoles/${group.id}.webp")

internal fun <T> motion(animationsOn: Boolean) = if (animationsOn) spring<T>() else snap<T>()

/** What the system bars and the cutout take on each side. */
class Edges(
    val start: Dp,
    val top: Dp,
    val end: Dp,
    val bottom: Dp,
)

@Composable
fun safeEdges(): Edges {
    val bars = WindowInsets.safeDrawing.asPaddingValues()
    val direction = LocalLayoutDirection.current
    return Edges(
        bars.calculateStartPadding(direction),
        bars.calculateTopPadding(),
        bars.calculateEndPadding(direction),
        bars.calculateBottomPadding(),
    )
}

/** The focus of a list of which one item is [chosen]; [entry] goes on the list. */
class ChosenFocus(
    val chosen: FocusRequester,
    val entry: Modifier,
)

/** Leads the focus to the chosen item, when the screen appears, after a touch and from outside the list, while [isOnScreen]: it may have been scrolled off by touch. */
@Composable
fun rememberChosenFocus(isOnScreen: () -> Boolean): ChosenFocus {
    val chosen = remember { FocusRequester() }
    val target = {
        if (isOnScreen()) {
            chosen
        } else {
            FocusRequester.Default
        }
    }
    FocusForKeys(target)
    return ChosenFocus(chosen, Modifier.focusEntersAt(target))
}

/** Scrolls just enough to show the whole item at [index]. */
internal suspend fun LazyListState.uncover(
    index: Int,
    animated: Boolean,
) {
    val item = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
    if (item == null) {
        scrollToItem(index)
        return
    }
    val end = layoutInfo.viewportEndOffset - layoutInfo.afterContentPadding
    scroll(hiddenPart(item.offset, item.size, end), animated)
}

/** Scrolls just enough to show the whole item at [place]. */
internal suspend fun LazyGridState.uncover(
    place: Int,
    animated: Boolean,
) {
    val item = layoutInfo.visibleItemsInfo.firstOrNull { it.index == place }
    if (item == null) {
        scrollToItem(place)
        return
    }
    val end = layoutInfo.viewportEndOffset - layoutInfo.afterContentPadding
    scroll(hiddenPart(item.offset.y, item.size.height, end), animated)
}
