package dev.neolao.omniretro.touch

import dev.neolao.omniretro.display.ArcadeView
import dev.neolao.omniretro.display.AspectRatio
import dev.neolao.omniretro.display.ConsoleHeld
import dev.neolao.omniretro.display.DisplaySettings
import dev.neolao.omniretro.display.DsOrientationSetting
import dev.neolao.omniretro.display.DsScreen
import dev.neolao.omniretro.display.DsScreensSetting
import dev.neolao.omniretro.display.TwoScreenView
import dev.neolao.omniretro.display.WonderSwanView
import dev.neolao.omniretro.display.arcadeView
import dev.neolao.omniretro.display.pictureAspect
import dev.neolao.omniretro.display.resolve
import dev.neolao.omniretro.display.twoScreenCoreOf
import dev.neolao.omniretro.display.verticalArcadeView
import dev.neolao.omniretro.display.wonderSwanView
import dev.neolao.omniretro.library.ArcadeGame
import dev.neolao.omniretro.rom.ARCADE_DEFAULT_SIZE
import dev.neolao.omniretro.rom.ARCADE_SYSTEM
import dev.neolao.omniretro.rom.GameSize
import dev.neolao.omniretro.rom.gameSizeOf

/** What places the picture and the touch pad of a game; the touch layouts are stored by [padId], and [keepClear] keeps the pad off the picture in portrait. */
data class GameShape(
    val padId: String,
    val size: GameSize,
    val keepClear: Boolean,
    val twoScreens: TwoScreenView?,
) {
    fun touchLayout(aspect: AspectRatio): TouchLayout = TouchLayout(pictureAspect(aspect, size), keepClear)
}

/** The shape of a [system] game as it is drawn: by the view of its two screens, the way a WonderSwan is held or the arcade game, whichever applies. */
fun gameShapeOf(
    system: String,
    twoScreens: TwoScreenView?,
    held: WonderSwanView?,
    arcade: ArcadeView?,
): GameShape {
    if (twoScreens != null) {
        val size = twoScreens.core.gameSize(twoScreens.view)
        return GameShape(dsPadId(system, twoScreens.view.layout), size, keepClear = true, twoScreens = twoScreens)
    }
    if (held != null) {
        return GameShape(held.padId, held.gameSize, held.keepClear, null)
    }
    if (arcade != null) {
        return GameShape(arcade.padId, arcade.gameSize, arcade.keepClear, null)
    }
    // Unknown system: Game Boy Advance size.
    return GameShape(system, gameSizeOf(system) ?: GameSize(240, 160), keepClear = false, twoScreens = null)
}

/** The shape in portrait or [landscape] of a game that is not running, opened on [screen] when it has two; [arcadeGame] is null for a game the arcade list does not know. */
fun gameShapeAtStart(
    system: String,
    display: DisplaySettings,
    held: ConsoleHeld,
    screen: DsScreen,
    arcadeGame: ArcadeGame?,
    landscape: Boolean,
): GameShape {
    var twoScreens: TwoScreenView? = null
    val core = twoScreenCoreOf(system)
    if (core != null) {
        twoScreens = TwoScreenView(core, resolve(display.dsScreens, landscape, screen))
    }
    var arcade: ArcadeView? = null
    if (system == ARCADE_SYSTEM) {
        arcade = arcadeView(arcadeGame)
    }
    return gameShapeOf(system, twoScreens, wonderSwanView(system, held), arcade)
}

/**
 * The shape of the game that the touch pad [padId] of [system] is for, in portrait or [landscape], with [display]:
 * a two-screen console in the screen layout of the pad id (the swap, gap and ratio of the settings kept, the top
 * screen on one screen), a WonderSwan held vertically exactly for its vertical pad id, an arcade game of the
 * default size, turned for its vertical pad id.
 */
fun gameShapeOfPad(
    system: String,
    padId: String,
    display: DisplaySettings,
    landscape: Boolean,
): GameShape {
    val vertical = padId == verticalPadId(system)
    return gameShapeOf(
        system,
        twoScreensOfPad(system, padId, display.dsScreens, landscape),
        heldOfPad(system, vertical),
        arcadeOfPad(system, vertical),
    )
}

private fun twoScreensOfPad(
    system: String,
    padId: String,
    setting: DsScreensSetting,
    landscape: Boolean,
): TwoScreenView? {
    val core = twoScreenCoreOf(system)
    val layout = dsLayoutOfPadId(system, padId)
    if (core == null || layout == null) {
        return null
    }
    val forced = DsOrientationSetting(layout, setting.half(landscape).swap)
    var inLayout = setting.copy(portrait = forced)
    if (landscape) {
        inLayout = setting.copy(landscape = forced)
    }
    return TwoScreenView(core, resolve(inLayout, landscape, DsScreen.TOP))
}

private fun heldOfPad(
    system: String,
    vertical: Boolean,
): WonderSwanView? {
    var held = ConsoleHeld.HORIZONTALLY
    if (vertical) {
        held = ConsoleHeld.VERTICALLY
    }
    return wonderSwanView(system, held)
}

private fun arcadeOfPad(
    system: String,
    vertical: Boolean,
): ArcadeView? {
    if (system != ARCADE_SYSTEM) {
        return null
    }
    if (vertical) {
        // The default size turned.
        return verticalArcadeView(GameSize(ARCADE_DEFAULT_SIZE.height, ARCADE_DEFAULT_SIZE.width))
    }
    return arcadeView(null)
}
