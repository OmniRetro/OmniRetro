package dev.neolao.omniretro.display

import dev.neolao.omniretro.rom.GameSize

private const val TOP_WIDTH = 400
private const val BOTTOM_WIDTH = 320
private const val SCREEN_HEIGHT = 240

/** The Nintendo 3DS core: no gap, and a big and small picture always in the canvas made for a proportion of 4, whatever the ratio. */
object AzaharScreens : TwoScreenCore {
    override val hasGap = false

    override fun coreOptions(view: DsView): Map<String, String> =
        mapOf(
            THREE_DS_LAYOUT_OPTION to layoutValue(view),
            THREE_DS_SWAP_OPTION to swapValue(view),
            THREE_DS_PROPORTION_OPTION to "${ratioOf(view).factor}.00",
        )

    override fun gameSize(view: DsView): GameSize =
        when (view) {
            is DsView.Stacked -> GameSize(TOP_WIDTH, 2 * SCREEN_HEIGHT)
            is DsView.SideBySide -> GameSize(TOP_WIDTH + BOTTOM_WIDTH, SCREEN_HEIGHT)
            is DsView.Hybrid -> GameSize(hybridCanvasWidth(view), SCREEN_HEIGHT)
            is DsView.OneScreen -> GameSize(oneScreenWidth(view), SCREEN_HEIGHT)
        }

    override fun touchArea(view: DsView): PictureArea? =
        when (view) {
            is DsView.Stacked -> stackedTouchArea(view)
            is DsView.SideBySide -> sideBySideTouchArea(view)
            is DsView.Hybrid -> hybridTouchArea(view)
            is DsView.OneScreen -> oneScreenTouchArea(view)
        }
}

internal const val THREE_DS_LAYOUT_OPTION = "citra_layout_option"
internal const val THREE_DS_SWAP_OPTION = "citra_swap_screen"
internal const val THREE_DS_PROPORTION_OPTION = "citra_large_screen_proportion"

private fun layoutValue(view: DsView): String =
    when (view) {
        is DsView.Stacked -> "default"
        is DsView.SideBySide -> "side_by_side"
        is DsView.Hybrid -> "large_screen"
        is DsView.OneScreen -> "single_screen"
    }

private fun swapValue(view: DsView): String {
    if (isBottomFirst(view)) {
        return "Bottom"
    }
    return "Top"
}

/** Whether the bottom screen takes the place of the top one: on top, left, big or shown. */
private fun isBottomFirst(view: DsView): Boolean =
    when (view) {
        is DsView.Stacked -> view.swap
        is DsView.SideBySide -> view.swap
        is DsView.Hybrid -> view.big == DsScreen.BOTTOM
        is DsView.OneScreen -> view.shown == DsScreen.BOTTOM
    }

private fun ratioOf(view: DsView): DsHybridRatio {
    if (view is DsView.Hybrid) {
        return view.ratio
    }
    return DsScreensSetting.DEFAULT.hybridRatio
}

private fun oneScreenWidth(view: DsView.OneScreen): Int {
    if (view.shown == DsScreen.BOTTOM) {
        return BOTTOM_WIDTH
    }
    return TOP_WIDTH
}

private fun hybridCanvasWidth(view: DsView.Hybrid): Int {
    if (view.big == DsScreen.TOP) {
        return TOP_WIDTH + BOTTOM_WIDTH / 4
    }
    return BOTTOM_WIDTH + TOP_WIDTH / 4
}

private fun stackedTouchArea(view: DsView.Stacked): PictureArea {
    val margin = (TOP_WIDTH - BOTTOM_WIDTH) / 2f / TOP_WIDTH
    if (view.swap) {
        return PictureArea(margin, 0f, 1f - margin, 0.5f)
    }
    return PictureArea(margin, 0.5f, 1f - margin, 1f)
}

private fun sideBySideTouchArea(view: DsView.SideBySide): PictureArea {
    val bottomShare = BOTTOM_WIDTH.toFloat() / (TOP_WIDTH + BOTTOM_WIDTH)
    if (view.swap) {
        return PictureArea(0f, 0f, bottomShare, 1f)
    }
    return PictureArea(1f - bottomShare, 0f, 1f, 1f)
}

private fun oneScreenTouchArea(view: DsView.OneScreen): PictureArea? {
    if (view.shown == DsScreen.TOP) {
        return null
    }
    return PictureArea(0f, 0f, 1f, 1f)
}

/**
 * The two screens, the small one divided by the ratio, are scaled to fit the canvas and centred in it: black bars
 * above and below. The small screen sits at the lower right of the big one, their bottoms aligned.
 */
private fun hybridTouchArea(view: DsView.Hybrid): PictureArea {
    val ratio = view.ratio.factor.toFloat()
    val canvasWidth = hybridCanvasWidth(view).toFloat()
    if (view.big == DsScreen.TOP) {
        val scale = canvasWidth / (TOP_WIDTH + BOTTOM_WIDTH / ratio)
        val bottom = 1f - (1f - scale) / 2f
        return PictureArea(TOP_WIDTH * scale / canvasWidth, bottom - scale / ratio, 1f, bottom)
    }
    val scale = canvasWidth / (BOTTOM_WIDTH + TOP_WIDTH / ratio)
    val bar = (1f - scale) / 2f
    return PictureArea(0f, bar, BOTTOM_WIDTH * scale / canvasWidth, 1f - bar)
}
