package dev.neolao.omniretro.display

import dev.neolao.omniretro.rom.GameSize

private const val LAYOUT_COUNT_KEY = "melonds_number_of_screen_layouts"
private const val LAYOUT_KEY = "melonds_screen_layout1"
private const val GAP_KEY = "melonds_screen_gap"
private const val HYBRID_RATIO_KEY = "melonds_hybrid_ratio"
private const val HYBRID_SMALL_KEY = "melonds_hybrid_small_screen"

private const val SCREEN_WIDTH = 256
private const val SCREEN_HEIGHT = 192

object MelonDsScreens : TwoScreenCore {
    override val hasGap = true

    override fun coreOptions(view: DsView): Map<String, String> =
        mapOf(
            LAYOUT_COUNT_KEY to "1",
            LAYOUT_KEY to layoutValue(view),
            GAP_KEY to gapOf(view).pixels.toString(),
            HYBRID_RATIO_KEY to ratioOf(view).id,
            HYBRID_SMALL_KEY to "one",
        )

    override fun gameSize(view: DsView): GameSize =
        when (view) {
            is DsView.Stacked -> GameSize(SCREEN_WIDTH, 2 * SCREEN_HEIGHT + view.gap.pixels)
            is DsView.SideBySide -> GameSize(2 * SCREEN_WIDTH, SCREEN_HEIGHT)
            // The big screen is [ratio] times a screen; the small one sits beside it.
            is DsView.Hybrid -> GameSize(SCREEN_WIDTH * (view.ratio.factor + 1), SCREEN_HEIGHT * view.ratio.factor)
            is DsView.OneScreen -> GameSize(SCREEN_WIDTH, SCREEN_HEIGHT)
        }

    override fun touchArea(view: DsView): PictureArea? =
        when (view) {
            is DsView.Stacked -> stackedTouchArea(view)
            is DsView.SideBySide -> if (view.swap) PictureArea(0f, 0f, 0.5f, 1f) else PictureArea(0.5f, 0f, 1f, 1f)
            is DsView.Hybrid -> hybridTouchArea(view)
            is DsView.OneScreen -> if (view.shown == DsScreen.TOP) null else PictureArea(0f, 0f, 1f, 1f)
        }
}

private fun layoutValue(view: DsView): String =
    when (view) {
        is DsView.Stacked -> if (view.swap) "bottom-top" else "top-bottom"
        is DsView.SideBySide -> if (view.swap) "right-left" else "left-right"
        is DsView.Hybrid -> if (view.big == DsScreen.TOP) "hybrid-top" else "hybrid-bottom"
        is DsView.OneScreen -> if (view.shown == DsScreen.TOP) "top" else "bottom"
    }

private fun gapOf(view: DsView): DsGap {
    if (view is DsView.Stacked) {
        return view.gap
    }
    return DsGap.NONE
}

private fun ratioOf(view: DsView): DsHybridRatio {
    if (view is DsView.Hybrid) {
        return view.ratio
    }
    return DsScreensSetting.DEFAULT.hybridRatio
}

private fun stackedTouchArea(view: DsView.Stacked): PictureArea {
    val height = (2 * SCREEN_HEIGHT + view.gap.pixels).toFloat()
    if (view.swap) {
        return PictureArea(0f, 0f, 1f, SCREEN_HEIGHT / height)
    }
    return PictureArea(0f, (SCREEN_HEIGHT + view.gap.pixels) / height, 1f, 1f)
}

/** The lower screen is the small one when the top screen is big (in the lower right slot), else it is the big one. */
private fun hybridTouchArea(view: DsView.Hybrid): PictureArea {
    val ratio = view.ratio.factor.toFloat()
    val bigShare = ratio / (ratio + 1)
    if (view.big == DsScreen.TOP) {
        return PictureArea(bigShare, (ratio - 1) / ratio, 1f, 1f)
    }
    return PictureArea(0f, 0f, bigShare, 1f)
}
