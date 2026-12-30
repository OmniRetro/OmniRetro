package dev.neolao.omniretro.touch

/** What Done does to the stored layout of the edited system and orientation. */
sealed interface LayoutChange {
    /** The player changed no control: what is stored stays as it is. */
    data object Keep : LayoutChange

    /** The layout is the default one: the stored layout is removed. */
    data object Clear : LayoutChange

    /** The stored layout becomes [layout]. */
    data class Store(
        val layout: CustomLayout,
    ) : LayoutChange
}
