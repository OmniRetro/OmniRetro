package dev.neolao.omniretro.display

import dev.neolao.omniretro.rom.GameSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

private fun options(
    layout: String,
    swap: String = "Top",
    proportion: String = "2.00",
) = mapOf(
    "citra_layout_option" to layout,
    "citra_swap_screen" to swap,
    "citra_large_screen_proportion" to proportion,
)

// The black bars of the big and small canvas make the areas approximate to the pixel the core rounds to.
private const val DELTA = 0.003f

private fun assertArea(
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    actual: PictureArea?,
) {
    assertNotNull(actual)
    assertEquals(left, actual!!.left, DELTA)
    assertEquals(top, actual.top, DELTA)
    assertEquals(right, actual.right, DELTA)
    assertEquals(bottom, actual.bottom, DELTA)
}

class AzaharScreensTest {
    @Test
    fun `each view tells the core every option it owns`() {
        assertEquals(options("default"), AzaharScreens.coreOptions(DsView.Stacked(false, DsGap.NONE)))
        assertEquals(options("default", swap = "Bottom"), AzaharScreens.coreOptions(DsView.Stacked(true, DsGap.NONE)))
        assertEquals(options("side_by_side"), AzaharScreens.coreOptions(DsView.SideBySide(false)))
        assertEquals(options("side_by_side", swap = "Bottom"), AzaharScreens.coreOptions(DsView.SideBySide(true)))
        assertEquals(options("single_screen"), AzaharScreens.coreOptions(DsView.OneScreen(DsScreen.TOP)))
        assertEquals(
            options("single_screen", swap = "Bottom"),
            AzaharScreens.coreOptions(DsView.OneScreen(DsScreen.BOTTOM)),
        )
        assertEquals(
            options("large_screen"),
            AzaharScreens.coreOptions(DsView.Hybrid(DsScreen.TOP, DsHybridRatio.HALF)),
        )
        assertEquals(
            options("large_screen", swap = "Bottom", proportion = "3.00"),
            AzaharScreens.coreOptions(DsView.Hybrid(DsScreen.BOTTOM, DsHybridRatio.THIRD)),
        )
    }

    @Test
    fun `a stored gap changes nothing`() {
        assertEquals(
            AzaharScreens.coreOptions(DsView.Stacked(false, DsGap.NONE)),
            AzaharScreens.coreOptions(DsView.Stacked(false, DsGap.LARGE)),
        )
        assertEquals(
            AzaharScreens.gameSize(DsView.Stacked(false, DsGap.NONE)),
            AzaharScreens.gameSize(DsView.Stacked(false, DsGap.LARGE)),
        )
        assertEquals(
            AzaharScreens.touchArea(DsView.Stacked(true, DsGap.NONE)),
            AzaharScreens.touchArea(DsView.Stacked(true, DsGap.LARGE)),
        )
    }

    @Test
    fun `each view has the native size of its picture`() {
        assertEquals(GameSize(400, 480), AzaharScreens.gameSize(DsView.Stacked(true, DsGap.NONE)))
        assertEquals(GameSize(720, 240), AzaharScreens.gameSize(DsView.SideBySide(false)))
        assertEquals(GameSize(400, 240), AzaharScreens.gameSize(DsView.OneScreen(DsScreen.TOP)))
        assertEquals(GameSize(320, 240), AzaharScreens.gameSize(DsView.OneScreen(DsScreen.BOTTOM)))
        assertEquals(GameSize(480, 240), AzaharScreens.gameSize(DsView.Hybrid(DsScreen.TOP, DsHybridRatio.THIRD)))
        assertEquals(GameSize(420, 240), AzaharScreens.gameSize(DsView.Hybrid(DsScreen.BOTTOM, DsHybridRatio.HALF)))
    }

    @Test
    fun `the touch area is the lower screen of a stacked or side by side picture and swap moves it`() {
        // Stacked 400x480: the lower screen is 320 wide, centred (x 40..360), in the lower half.
        assertArea(0.1f, 0.5f, 0.9f, 1f, AzaharScreens.touchArea(DsView.Stacked(false, DsGap.NONE)))
        assertArea(0.1f, 0f, 0.9f, 0.5f, AzaharScreens.touchArea(DsView.Stacked(true, DsGap.NONE)))
        // Side by side 720x240: the lower screen is x 400..720, or 0..320 when swapped.
        assertArea(5f / 9f, 0f, 1f, 1f, AzaharScreens.touchArea(DsView.SideBySide(false)))
        assertArea(0f, 0f, 4f / 9f, 1f, AzaharScreens.touchArea(DsView.SideBySide(true)))
    }

    @Test
    fun `one screen has a touch area only when the bottom screen is shown`() {
        assertArea(0f, 0f, 1f, 1f, AzaharScreens.touchArea(DsView.OneScreen(DsScreen.BOTTOM)))
        assertNull(AzaharScreens.touchArea(DsView.OneScreen(DsScreen.TOP)))
    }

    @Test
    fun `big top screen with a half size small one touches the small slot at the lower right`() {
        // 400 + 160 = 560 wide scaled by 6/7 into the 480 canvas: x 5/7..1, rows 1/2..13/14 (bars of 1/14 above and below).
        assertArea(
            5f / 7f,
            0.5f,
            1f,
            13f / 14f,
            AzaharScreens.touchArea(DsView.Hybrid(DsScreen.TOP, DsHybridRatio.HALF)),
        )
    }

    @Test
    fun `big top screen with a third size small one touches the small slot at the lower right`() {
        // 400 + 106.7 = 506.7 wide scaled by 0.947: x 15/19..1, rows 25/38..37/38.
        assertArea(
            15f / 19f,
            25f / 38f,
            1f,
            37f / 38f,
            AzaharScreens.touchArea(DsView.Hybrid(DsScreen.TOP, DsHybridRatio.THIRD)),
        )
    }

    @Test
    fun `big bottom screen with a half size small one touches the big slot of the 420 by 240 canvas`() {
        // 320 + 200 = 520 wide scaled by 21/26 into 420: x 0..8/13, black bars of 5/52 above and below.
        assertArea(
            0f,
            5f / 52f,
            8f / 13f,
            47f / 52f,
            AzaharScreens.touchArea(DsView.Hybrid(DsScreen.BOTTOM, DsHybridRatio.HALF)),
        )
    }

    @Test
    fun `big bottom screen with a third size small one touches the big slot`() {
        // 320 + 133.3 = 453.3 wide scaled by 63/68: x 0..12/17, black bars of 5/136.
        assertArea(
            0f,
            5f / 136f,
            12f / 17f,
            131f / 136f,
            AzaharScreens.touchArea(DsView.Hybrid(DsScreen.BOTTOM, DsHybridRatio.THIRD)),
        )
    }

    @Test
    fun `leaving a layout resets the proportion and the swap so no value stays stale`() {
        val third = DsView.Hybrid(DsScreen.BOTTOM, DsHybridRatio.THIRD)
        assertEquals(
            mapOf(
                "citra_layout_option" to "default",
                "citra_swap_screen" to "Top",
                "citra_large_screen_proportion" to "2.00",
            ),
            AzaharScreens.optionChanges(third, DsView.Stacked(false, DsGap.NONE)),
        )
    }

    @Test
    fun `the same view changes nothing and a first view changes every option`() {
        val side = DsView.SideBySide(false)
        assertEquals(emptyMap<String, String>(), AzaharScreens.optionChanges(side, side))
        assertEquals(options("side_by_side"), AzaharScreens.optionChanges(null, side))
    }
}

class TwoScreenCoreOfTest {
    @Test
    fun `the Nintendo DS and the Nintendo 3DS have two screens, each with its own core`() {
        assertSame(MelonDsScreens, twoScreenCoreOf("nds"))
        assertSame(AzaharScreens, twoScreenCoreOf("3ds"))
    }

    @Test
    fun `any other system, unknown or empty has no two screens`() {
        for (system in listOf("gba", "psp", "unknown", "")) {
            assertNull(twoScreenCoreOf(system))
        }
    }

    @Test
    fun `only the Nintendo DS has a gap`() {
        assertTrue(MelonDsScreens.hasGap)
        assertFalse(AzaharScreens.hasGap)
    }
}
