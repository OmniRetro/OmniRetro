package dev.neolao.omniretro.touch

import dev.neolao.omniretro.ui.contrastRatio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private fun paintOf(
    padId: String,
    control: TouchControl,
): ButtonPaint = controlLook(padId, control).paint

private fun assertFill(
    expected: Long,
    padId: String,
    control: TouchControl,
) = assertEquals("$padId $control", expected, paintOf(padId, control).fill)

class ButtonLookTest {
    @Test
    fun `every pad has a look`() {
        for (padId in ALL_PAD_IDS) {
            assertNotNull(padId, padLookOf(padId))
        }
    }

    @Test
    fun `an id with no pad has no look`() {
        assertNull(padLookOf("nothing"))
        assertEquals(ControlLook(ButtonPaint.Accent), controlLook("nothing", TouchControl.A))
    }

    @Test
    fun `the DS and 3DS screen layouts look as their console`() {
        for ((layout, console) in listOf("nds_stacked" to "nds", "nds_one" to "nds", "3ds_side" to "3ds")) {
            for (control in padOf(layout)!!) {
                assertEquals(layout, controlLook(console, control), controlLook(layout, control))
            }
        }
    }

    @Test
    fun `every ink reads on its fill, pressed or not, and a pressed fill differs from the fill`() {
        for (paint in ButtonPaint.entries) {
            assertTrue("$paint", contrastRatio(paint.ink, paint.fill) >= 4.5)
            assertTrue("$paint pressed", contrastRatio(paint.ink, paint.pressedFill) >= 4.5)
            assertTrue("$paint differs", contrastRatio(paint.fill, paint.pressedFill) >= 1.4)
        }
    }

    @Test
    fun `the Nintendo 3DS has black face buttons with a colored letter each`() {
        assertEquals(0xFFFF6B6BL, paintOf("3ds", TouchControl.A).ink)
        assertEquals(0xFFFFD23FL, paintOf("3ds", TouchControl.B).ink)
        assertEquals(0xFF7FB2FFL, paintOf("3ds", TouchControl.X).ink)
        assertEquals(0xFF5FD48AL, paintOf("3ds", TouchControl.Y).ink)
        for (control in listOf(TouchControl.A, TouchControl.B, TouchControl.X, TouchControl.Y)) {
            assertFill(0xFF26282EL, "3ds_stacked", control)
        }
        assertFill(0xFF4A4D55L, "3ds", TouchControl.RightStick)
    }

    @Test
    fun `the Super Nintendo has its red, yellow, blue and green buttons`() {
        assertFill(0xFFD62F2FL, "snes", TouchControl.A)
        assertFill(0xFFF2C21AL, "snes", TouchControl.B)
        assertFill(0xFF2F62C9L, "snes", TouchControl.X)
        assertFill(0xFF1A8245L, "snes", TouchControl.Y)
        assertFill(0xFF4A4D55L, "snes", TouchControl.Dpad)
        assertFill(0xFF9A9DA6L, "snes", TouchControl.L)
    }

    @Test
    fun `the Mega Drive has black A B C and slate X Y Z and Start`() {
        for (control in listOf(TouchControl.Y, TouchControl.B, TouchControl.A)) {
            assertFill(0xFF26282EL, "md", control)
        }
        for (control in listOf(TouchControl.RoundL, TouchControl.X, TouchControl.RoundR, TouchControl.Start)) {
            assertFill(0xFF5A5D66L, "segacd", control)
        }
    }

    @Test
    fun `the arcade buttons 1 to 6 are red, yellow, green, blue, light and light`() {
        for (padId in listOf("arcade", "arcade_vertical")) {
            assertFill(0xFFD62F2FL, padId, TouchControl.B)
            assertFill(0xFFF2C21AL, padId, TouchControl.A)
            assertFill(0xFF1A8245L, padId, TouchControl.Y)
            assertFill(0xFF2F62C9L, padId, TouchControl.X)
            assertFill(0xFFD3D4DAL, padId, TouchControl.RoundL)
            assertFill(0xFFD3D4DAL, padId, TouchControl.RoundR)
            assertFill(0xFF26282EL, padId, TouchControl.Select)
        }
    }

    @Test
    fun `the Nintendo 64 has a blue A, a green B, gold C buttons and a red Start`() {
        assertFill(0xFF2F62C9L, "n64", TouchControl.B)
        assertFill(0xFF1A8245L, "n64", TouchControl.Y)
        assertFill(0xFFF7B500L, "n64", TouchControl.Cpad)
        assertFill(0xFFD62F2FL, "n64", TouchControl.Start)
        assertFill(0xFFD3D4DAL, "n64", TouchControl.LeftStick)
        assertFill(0xFF4A4D55L, "n64", TouchControl.Dpad)
        assertFill(0xFF9A9DA6L, "n64", TouchControl.L)
    }

    @Test
    fun `the GameCube has a teal A, a red B, light X and Y, a gold C stick and an indigo Z`() {
        assertFill(0xFF3FBFAEL, "gamecube", TouchControl.A)
        assertFill(0xFFD62F2FL, "gamecube", TouchControl.B)
        assertFill(0xFFD3D4DAL, "gamecube", TouchControl.KidneyX)
        assertFill(0xFFD3D4DAL, "gamecube", TouchControl.KidneyY)
        assertFill(0xFFD3D4DAL, "gamecube", TouchControl.LeftStick)
        assertFill(0xFFF7B500L, "gamecube", TouchControl.RightStick)
        assertFill(0xFF5A48B8L, "gamecube", TouchControl.R)
        assertFill(0xFFD3D4DAL, "gamecube", TouchControl.L2)
    }

    @Test
    fun `the Dreamcast has a red A, a blue B, a yellow X and a green Y`() {
        assertFill(0xFFD62F2FL, "dreamcast", TouchControl.B)
        assertFill(0xFF2F62C9L, "dreamcast", TouchControl.A)
        assertFill(0xFFF2C21AL, "dreamcast", TouchControl.Y)
        assertFill(0xFF1A8245L, "dreamcast", TouchControl.X)
    }

    @Test
    fun `the PlayStation and PSP face buttons keep the dark fill of their symbols`() {
        for (padId in listOf("psx", "ps2", "psp")) {
            for (control in listOf(TouchControl.A, TouchControl.B, TouchControl.X, TouchControl.Y)) {
                assertEquals(padId, ButtonPaint.Symbol, paintOf(padId, control))
            }
        }
    }

    @Test
    fun `one color per console for the others`() {
        assertFill(0xFFD62F2FL, "nes", TouchControl.A)
        assertFill(0xFFA3265FL, "gb", TouchControl.B)
        assertFill(0xFF9A9DA6L, "gb", TouchControl.Start)
        assertFill(0xFFD3D4DAL, "gba", TouchControl.R)
        assertFill(0xFFD3D4DAL, "ws_vertical", TouchControl.Xpad)
        assertFill(0xFFF04A24L, "atari7800", TouchControl.B)
        assertFill(0xFF2F62C9L, "gg", TouchControl.Start)
        assertFill(0xFF26282EL, "gg", TouchControl.B)
        assertFill(0xFF4A4D55L, "sms", TouchControl.A)
        assertFill(0xFF9A9DA6L, "pce", TouchControl.B)
        assertFill(0xFF9A9DA6L, "atari2600", TouchControl.L2)
        assertFill(0xFFF04A24L, "atari2600", TouchControl.B)
    }

    @Test
    fun `the menu button, the actions and the combinations keep the violet`() {
        val combo = TouchControl.Combo(1, setOf(PadButton.A, PadButton.B))
        val action = TouchControl.Action(2, TouchAction.QuickSave)
        for (padId in ALL_PAD_IDS) {
            for (control in listOf(MENU_BUTTON, combo, action)) {
                assertEquals(padId, ButtonPaint.Accent, paintOf(padId, control))
            }
        }
        assertEquals(0xFF6A3DE8L, ButtonPaint.Accent.fill)
    }

    @Test
    fun `the cross is a plus, a split cross or the four round C buttons`() {
        assertEquals(CrossForm.Plus, controlLook("nes", TouchControl.Dpad).cross)
        assertEquals(CrossForm.Split, controlLook("psx", TouchControl.Dpad).cross)
        assertEquals(CrossForm.Split, controlLook("psp", TouchControl.Dpad).cross)
        assertEquals(CrossForm.Split, controlLook("ws", TouchControl.Ypad).cross)
        assertEquals(CrossForm.Split, controlLook("wsc_vertical", TouchControl.Xpad).cross)
        assertEquals(CrossForm.Round, controlLook("n64", TouchControl.Cpad).cross)
    }

    @Test
    fun `some crosses sit on a disc of their own color`() {
        assertEquals(ButtonPaint.Charcoal, controlLook("pce", TouchControl.Dpad).disc)
        assertEquals(ButtonPaint.Charcoal, controlLook("md", TouchControl.Dpad).disc)
        assertEquals(ButtonPaint.Black, controlLook("sms", TouchControl.Dpad).disc)
        assertNull(controlLook("nes", TouchControl.Dpad).disc)
        assertNull(controlLook("psx", TouchControl.Dpad).disc)
    }

    @Test
    fun `only the Lynx has square buttons and only the Dreamcast a triangle Start`() {
        for (padId in ALL_PAD_IDS) {
            assertEquals(padId, padId == "lynx", controlLook(padId, TouchControl.A).isSquare)
            assertEquals(padId, padId == "dreamcast", controlLook(padId, TouchControl.Start).isTriangle)
            assertEquals(padId, false, controlLook(padId, TouchControl.Select).isTriangle)
        }
    }

    @Test
    fun `the C stick of the GameCube and the 3DS is labelled`() {
        assertEquals("C", controlLook("gamecube", TouchControl.RightStick).label)
        assertEquals("C", controlLook("3ds_hybrid", TouchControl.RightStick).label)
        assertNull(controlLook("psx", TouchControl.RightStick).label)
        assertNull(controlLook("gamecube", TouchControl.LeftStick).label)
    }

    @Test
    fun `a triangle is taller than its pill, up to 1_3 times, but never over 48 dp`() {
        assertEquals(41.6f, triangleHeight(32f), 0.001f)
        assertEquals(48f, triangleHeight(40f), 0.001f)
        assertEquals(48f, triangleHeight(48f), 0.001f)
        assertEquals(60f, triangleHeight(60f), 0.001f)
        assertEquals(13f, triangleHeight(10f), 0.001f)
    }
}
