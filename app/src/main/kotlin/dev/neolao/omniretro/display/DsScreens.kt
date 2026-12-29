package dev.neolao.omniretro.display

/** How the two screens of a Nintendo DS or 3DS are laid out; [id] is what is stored, so it must never change. */
enum class DsLayout(
    val id: String,
) {
    STACKED("stacked"),
    SIDE_BY_SIDE("side-by-side"),
    HYBRID("hybrid"),
    ONE_SCREEN("one-screen"),
    ;

    companion object {
        fun fromId(id: String?): DsLayout? = entries.firstOrNull { it.id == id }
    }
}

/** How many times the small screen of a big + small layout fits in the big one; [id] is what is stored. */
enum class DsHybridRatio(
    val id: String,
    val factor: Int,
) {
    HALF("2", 2),
    THIRD("3", 3),
    ;

    companion object {
        fun fromId(id: String?): DsHybridRatio? = entries.firstOrNull { it.id == id }
    }
}

/** The gap between stacked screens; [id] is what is stored, [pixels] is the native size the core is asked for. */
enum class DsGap(
    val id: String,
    val pixels: Int,
) {
    NONE("0", 0),
    SMALL("16", 16),
    MEDIUM("32", 32),
    LARGE("64", 64),
    ;

    companion object {
        fun fromId(id: String?): DsGap? = entries.firstOrNull { it.id == id }
    }
}

/** The screen a one screen layout shows; [id] is what is stored, so it must never change. */
enum class DsScreen(
    val id: String,
) {
    TOP("top"),
    BOTTOM("bottom"),
}

/** The screen shown after a switch. */
fun DsScreen.other(): DsScreen {
    if (this == DsScreen.TOP) {
        return DsScreen.BOTTOM
    }
    return DsScreen.TOP
}

/** The screen stored as [id]; the top one for a missing or unknown id. */
fun dsScreenOf(id: String?): DsScreen = DsScreen.entries.firstOrNull { it.id == id } ?: DsScreen.TOP

/** The layout chosen for one orientation and whether the two screens trade places (it has no effect on one screen). */
data class DsOrientationSetting(
    val layout: DsLayout,
    val swap: Boolean,
)

/** The layout of each orientation, with the size of the small screen and the gap the layouts that need them use. */
data class DsScreensSetting(
    val portrait: DsOrientationSetting,
    val landscape: DsOrientationSetting,
    val hybridRatio: DsHybridRatio,
    val gap: DsGap,
) {
    fun half(landscape: Boolean): DsOrientationSetting {
        if (landscape) {
            return this.landscape
        }
        return portrait
    }

    companion object {
        val DEFAULT =
            DsScreensSetting(
                portrait = DsOrientationSetting(DsLayout.STACKED, false),
                landscape = DsOrientationSetting(DsLayout.SIDE_BY_SIDE, false),
                hybridRatio = DsHybridRatio.HALF,
                gap = DsGap.NONE,
            )
    }
}

/** The stored words of the DS screens of one console, each null when missing; the legacy ones are never written. */
data class DsStoredIds(
    val portraitLayout: String?,
    val landscapeLayout: String?,
    val portraitSwap: String?,
    val landscapeSwap: String?,
    val hybridRatio: String?,
    val gap: String?,
    val legacyLayout: String?,
    val legacySwap: String?,
)

/**
 * The setting of [ids]; an unknown or missing id gives the default of its field. A console stored before the layout
 * had an orientation has one legacy layout: "automatic" (or none) is the default of each orientation, any other
 * layout and the swap are copied to both.
 */
fun dsScreensOf(ids: DsStoredIds): DsScreensSetting {
    val default = DsScreensSetting.DEFAULT
    val legacyLayout = DsLayout.fromId(ids.legacyLayout)
    val legacySwap = ids.legacySwap?.toBooleanStrictOrNull()
    val portraitLayout = DsLayout.fromId(ids.portraitLayout)
    val landscapeLayout = DsLayout.fromId(ids.landscapeLayout)
    val portraitSwap = ids.portraitSwap?.toBooleanStrictOrNull()
    val landscapeSwap = ids.landscapeSwap?.toBooleanStrictOrNull()
    val portrait =
        DsOrientationSetting(
            layout = portraitLayout ?: legacyLayout ?: default.portrait.layout,
            swap = portraitSwap ?: legacySwap ?: default.portrait.swap,
        )
    val landscape =
        DsOrientationSetting(
            layout = landscapeLayout ?: legacyLayout ?: default.landscape.layout,
            swap = landscapeSwap ?: legacySwap ?: default.landscape.swap,
        )
    return DsScreensSetting(
        portrait = portrait,
        landscape = landscape,
        hybridRatio = DsHybridRatio.fromId(ids.hybridRatio) ?: default.hybridRatio,
        gap = DsGap.fromId(ids.gap) ?: default.gap,
    )
}

/** The layout in force: the setting resolved with the orientation and, on one screen, the screen shown. */
sealed class DsView {
    abstract val layout: DsLayout

    data class Stacked(
        val swap: Boolean,
        val gap: DsGap,
    ) : DsView() {
        override val layout get() = DsLayout.STACKED
    }

    data class SideBySide(
        val swap: Boolean,
    ) : DsView() {
        override val layout get() = DsLayout.SIDE_BY_SIDE
    }

    /** [big] is the screen drawn large, the other one is drawn small beside it. */
    data class Hybrid(
        val big: DsScreen,
        val ratio: DsHybridRatio,
    ) : DsView() {
        override val layout get() = DsLayout.HYBRID
    }

    data class OneScreen(
        val shown: DsScreen,
    ) : DsView() {
        override val layout get() = DsLayout.ONE_SCREEN
    }
}

/** A part of the picture as fractions of its width and height. */
data class PictureArea(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

/** The layout [setting] gives in portrait or [landscape]; [shown] is the screen of a one screen layout. */
fun resolve(
    setting: DsScreensSetting,
    landscape: Boolean,
    shown: DsScreen,
): DsView {
    val half = setting.half(landscape)
    return when (half.layout) {
        DsLayout.STACKED -> DsView.Stacked(half.swap, setting.gap)
        DsLayout.SIDE_BY_SIDE -> DsView.SideBySide(half.swap)
        DsLayout.HYBRID -> DsView.Hybrid(bigScreen(half.swap), setting.hybridRatio)
        DsLayout.ONE_SCREEN -> DsView.OneScreen(shown)
    }
}

private fun bigScreen(swap: Boolean): DsScreen {
    if (swap) {
        return DsScreen.BOTTOM
    }
    return DsScreen.TOP
}
