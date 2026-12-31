package dev.neolao.omniretro.touch

import dev.neolao.omniretro.display.ArcadeView
import dev.neolao.omniretro.display.AspectRatio
import dev.neolao.omniretro.display.AzaharScreens
import dev.neolao.omniretro.display.ConsoleHeld
import dev.neolao.omniretro.display.DisplaySettings
import dev.neolao.omniretro.display.DsGap
import dev.neolao.omniretro.display.DsHybridRatio
import dev.neolao.omniretro.display.DsLayout
import dev.neolao.omniretro.display.DsOrientationSetting
import dev.neolao.omniretro.display.DsScreen
import dev.neolao.omniretro.display.DsScreensSetting
import dev.neolao.omniretro.display.DsView
import dev.neolao.omniretro.display.MelonDsScreens
import dev.neolao.omniretro.display.TwoScreenView
import dev.neolao.omniretro.display.arcadeView
import dev.neolao.omniretro.display.resolve
import dev.neolao.omniretro.display.twoScreenCoreOf
import dev.neolao.omniretro.display.wonderSwanView
import dev.neolao.omniretro.library.ArcadeGame
import dev.neolao.omniretro.rom.GameSize
import dev.neolao.omniretro.rom.KNOWN_SYSTEMS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private val TALL_GAME = ArcadeGame("Tall", "tall", "", "", 224, 320, true)

private fun settingWith(
    layout: DsLayout,
    swap: Boolean = false,
    gap: DsGap = DsGap.NONE,
    ratio: DsHybridRatio = DsHybridRatio.HALF,
): DisplaySettings {
    val half = DsOrientationSetting(layout, swap)
    return DisplaySettings.DEFAULT.copy(dsScreens = DsScreensSetting(half, half, ratio, gap))
}

class GameShapeTest {
    @Test
    fun `a handheld game has its system pad and size`() {
        val shape = gameShapeOf("gba", null, null, null)
        assertEquals(GameShape("gba", GameSize(240, 160), keepClear = false, twoScreens = null), shape)
    }

    @Test
    fun `an unknown system has the Game Boy Advance size`() {
        val shape = gameShapeOf("unknown", null, null, null)
        assertEquals(GameShape("unknown", GameSize(240, 160), keepClear = false, twoScreens = null), shape)
    }

    @Test
    fun `a Nintendo DS game takes the pad and size of its screen layout and keeps clear`() {
        val ds = TwoScreenView(MelonDsScreens, DsView.Stacked(swap = false, gap = DsGap.SMALL))
        val shape = gameShapeOf("nds", ds, null, null)
        assertEquals(GameShape("nds_stacked", GameSize(256, 400), keepClear = true, twoScreens = ds), shape)
    }

    @Test
    fun `a WonderSwan held vertically has its vertical pad, turned size and keeps clear`() {
        val held = wonderSwanView("ws", ConsoleHeld.VERTICALLY)
        val shape = gameShapeOf("ws", null, held, null)
        assertEquals(GameShape("ws_vertical", GameSize(144, 224), keepClear = true, twoScreens = null), shape)
    }

    @Test
    fun `a vertical arcade game has the vertical pad and keeps clear`() {
        val shape = gameShapeOf("arcade", null, null, arcadeView(TALL_GAME))
        assertEquals(GameShape("arcade_vertical", GameSize(224, 320), keepClear = true, twoScreens = null), shape)
    }

    @Test
    fun `the touch layout takes the picture aspect of the shape`() {
        val shape = gameShapeOf("gba", null, null, null)
        assertEquals(TouchLayout(pictureAspect = 1.5f, keepClear = false), shape.touchLayout(AspectRatio.Original))
        assertEquals(
            TouchLayout(pictureAspect = 16f / 9f, keepClear = false),
            shape.touchLayout(AspectRatio.SixteenNine),
        )
        assertEquals(TouchLayout(pictureAspect = null, keepClear = false), shape.touchLayout(AspectRatio.Stretch))
    }

    @Test
    fun `the settings place the pad and the picture of every console as the game does`() {
        val insets = Insets(24f, 0f, 24f, 16f)
        for (system in KNOWN_SYSTEMS - setOf("nds", "3ds")) {
            var arcade: ArcadeView? = null
            if (system == "arcade") {
                arcade = arcadeView(null)
            }
            val game = gameShapeOf(system, null, wonderSwanView(system, ConsoleHeld.HORIZONTALLY), arcade)
            for (content in listOf(ContentSize(800f, 360f), ContentSize(360f, 800f))) {
                val landscape = content.width > content.height
                val shape = gameShapeOfPad(system, system, DisplaySettings.DEFAULT, landscape)
                assertEquals("$system $landscape", game, shape)
                assertEquals(
                    "$system $landscape",
                    splitScreen(content, insets, game.touchLayout(AspectRatio.Original), game.padId),
                    splitScreen(content, insets, shape.touchLayout(AspectRatio.Original), system),
                )
            }
        }
    }

    @Test
    fun `a screen layout is forced into the orientation whatever the display settings choose`() {
        val shape = gameShapeOfPad("nds", "nds_side", DisplaySettings.DEFAULT, landscape = false)
        assertEquals(
            GameShape("nds_side", GameSize(512, 192), true, TwoScreenView(MelonDsScreens, DsView.SideBySide(false))),
            shape,
        )
        val landscape = gameShapeOfPad("nds", "nds_stacked", DisplaySettings.DEFAULT, landscape = true)
        assertEquals(GameSize(256, 384), landscape.size)
    }

    @Test
    fun `a forced screen layout keeps the swap, the gap and the ratio of the settings`() {
        val swapped = settingWith(DsLayout.SIDE_BY_SIDE, swap = true, gap = DsGap.MEDIUM, ratio = DsHybridRatio.THIRD)
        val stacked = gameShapeOfPad("nds", "nds_stacked", swapped, landscape = false)
        assertEquals(DsView.Stacked(swap = true, gap = DsGap.MEDIUM), stacked.twoScreens?.view)
        assertEquals(GameSize(256, 416), stacked.size)
        val hybrid = gameShapeOfPad("nds", "nds_hybrid", swapped, landscape = true)
        assertEquals(DsView.Hybrid(DsScreen.BOTTOM, DsHybridRatio.THIRD), hybrid.twoScreens?.view)
        assertEquals(GameSize(1024, 576), hybrid.size)
    }

    @Test
    fun `one screen shows the top screen`() {
        val shape = gameShapeOfPad("nds", "nds_one", DisplaySettings.DEFAULT, landscape = false)
        assertEquals(DsView.OneScreen(DsScreen.TOP), shape.twoScreens?.view)
        assertEquals(GameSize(256, 192), shape.size)
    }

    @Test
    fun `a Nintendo 3DS layout draws with the 3DS core`() {
        val shape = gameShapeOfPad("3ds", "3ds_stacked", DisplaySettings.DEFAULT, landscape = true)
        assertEquals(
            GameShape(
                "3ds_stacked",
                GameSize(400, 480),
                true,
                TwoScreenView(AzaharScreens, DsView.Stacked(false, DsGap.NONE)),
            ),
            shape,
        )
    }

    @Test
    fun `every screen layout of each two-screen console gives the shape the game gives`() {
        for (system in listOf("nds", "3ds")) {
            val core = twoScreenCoreOf(system)!!
            for (layout in DsLayout.entries) {
                for (landscape in listOf(true, false)) {
                    val setting = settingWith(layout).dsScreens
                    val game =
                        gameShapeOf(system, TwoScreenView(core, resolve(setting, landscape, DsScreen.TOP)), null, null)
                    val shape = gameShapeOfPad(system, dsPadId(system, layout), DisplaySettings.DEFAULT, landscape)
                    assertEquals("$system $layout $landscape", game, shape)
                }
            }
        }
    }

    @Test
    fun `a WonderSwan is held vertically exactly for its vertical pad id`() {
        for (system in listOf("ws", "wsc")) {
            val vertical = gameShapeOfPad(system, "${system}_vertical", DisplaySettings.DEFAULT, landscape = false)
            assertEquals(gameShapeOf(system, null, wonderSwanView(system, ConsoleHeld.VERTICALLY), null), vertical)
            val flat = gameShapeOfPad(system, system, DisplaySettings.DEFAULT, landscape = false)
            assertEquals(gameShapeOf(system, null, wonderSwanView(system, ConsoleHeld.HORIZONTALLY), null), flat)
        }
    }

    @Test
    fun `a vertical arcade game is the default size turned and a horizontal one the default size`() {
        val vertical = gameShapeOfPad("arcade", "arcade_vertical", DisplaySettings.DEFAULT, landscape = false)
        assertEquals(GameShape("arcade_vertical", GameSize(224, 320), true, null), vertical)
        val flat = gameShapeOfPad("arcade", "arcade", DisplaySettings.DEFAULT, landscape = false)
        assertEquals(GameShape("arcade", GameSize(320, 224), false, null), flat)
    }

    @Test
    fun `a pad id of a system without two screens never gets a screen view`() {
        for (system in listOf("gba", "psp", "arcade", "ws")) {
            for (padId in padIdsOf(system)) {
                assertNull(gameShapeOfPad(system, padId, DisplaySettings.DEFAULT, true).twoScreens)
            }
        }
    }

    @Test
    fun `a game that is not running has the pad of its screen layout, its orientation and the way it is held`() {
        val hybrid = DsOrientationSetting(DsLayout.HYBRID, swap = false)
        val base = settingWith(DsLayout.STACKED)
        val display = base.copy(dsScreens = base.dsScreens.copy(landscape = hybrid))

        fun padAtStart(
            system: String,
            held: ConsoleHeld,
            game: ArcadeGame?,
            landscape: Boolean,
        ) = gameShapeAtStart(system, display, held, DsScreen.TOP, game, landscape).padId
        val flat = ConsoleHeld.HORIZONTALLY
        assertEquals(dsPadId("nds", DsLayout.STACKED), padAtStart("nds", flat, null, landscape = false))
        assertEquals(dsPadId("nds", DsLayout.HYBRID), padAtStart("nds", flat, null, landscape = true))
        assertEquals("ws", padAtStart("ws", flat, null, landscape = false))
        assertEquals("ws_vertical", padAtStart("ws", ConsoleHeld.VERTICALLY, null, landscape = false))
        assertEquals("arcade", padAtStart("arcade", flat, null, landscape = false))
        assertEquals("arcade_vertical", padAtStart("arcade", flat, TALL_GAME, landscape = false))
        assertEquals("gba", padAtStart("gba", ConsoleHeld.VERTICALLY, TALL_GAME, landscape = true))
    }

    @Test
    fun `a 3DS game that opens on its bottom screen has the size of that screen`() {
        fun sizeOn(screen: DsScreen) =
            gameShapeAtStart(
                "3ds",
                settingWith(DsLayout.ONE_SCREEN),
                ConsoleHeld.HORIZONTALLY,
                screen,
                null,
                landscape = false,
            ).size
        assertEquals(GameSize(400, 240), sizeOn(DsScreen.TOP))
        assertEquals(GameSize(320, 240), sizeOn(DsScreen.BOTTOM))
    }
}
