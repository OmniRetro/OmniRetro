package dev.neolao.omniretro.options

import dev.neolao.omniretro.display.AspectRatio
import dev.neolao.omniretro.display.ConsoleHeld
import dev.neolao.omniretro.display.DsGap
import dev.neolao.omniretro.display.DsHybridRatio
import dev.neolao.omniretro.display.DsLayout
import dev.neolao.omniretro.display.Filter
import dev.neolao.omniretro.display.HdQuality
import dev.neolao.omniretro.display.PicturePosition
import org.junit.Assert.assertEquals
import org.junit.Test
import java.lang.reflect.Modifier

class GameOverridesTest {
    private val ds = DsOverrides.NONE.copy(landscape = DsOrientationOverride(DsLayout.HYBRID, swap = true))
    private val own =
        DisplayOverrides.NONE.copy(
            filter = Filter.entries.first(),
            hdMode = false,
            ds = ds,
            consoleHeld = ConsoleHeld.VERTICALLY,
        )

    @Test
    fun `a game that sets nothing counts no field`() {
        assertEquals(0, DisplayOverrides.NONE.ownCount())
    }

    @Test
    fun `the way the console is held is no field that follows it`() {
        assertEquals(0, DisplayOverrides.NONE.copy(consoleHeld = ConsoleHeld.VERTICALLY).ownCount())
    }

    @Test
    fun `counts the fields set, the ones of the two screens and a switch turned off included`() {
        assertEquals(4, own.ownCount())
    }

    @Test
    fun `following the console again keeps the way it is held`() {
        assertEquals(DisplayOverrides.NONE.copy(consoleHeld = ConsoleHeld.VERTICALLY), own.followingConsole())
    }

    @Test
    fun `counts every field a game can set, one added later included`() {
        val half = DsOrientationOverride(DsLayout.HYBRID, swap = true)
        val full =
            DisplayOverrides(
                filter = Filter.entries.first(),
                hdMode = true,
                hdQuality = HdQuality.entries.first(),
                aspect = AspectRatio.entries.first(),
                integerScaling = true,
                ds = DsOverrides(half, half, DsHybridRatio.entries.first(), DsGap.entries.first()),
                sideBands = true,
                sideBandWidth = 10,
                picturePosition = PicturePosition.entries.first(),
                consoleHeld = ConsoleHeld.HORIZONTALLY,
            )
        val ownDisplayFields = fieldCount<DisplayOverrides>() - 2
        val ownScreenFields = fieldCount<DsOverrides>() - 2 + 2 * fieldCount<DsOrientationOverride>()
        assertEquals(ownDisplayFields + ownScreenFields, full.ownCount())
    }

    private inline fun <reified T> fieldCount(): Int =
        T::class.java.declaredFields.count {
            !Modifier.isStatic(it.modifiers)
        }
}
