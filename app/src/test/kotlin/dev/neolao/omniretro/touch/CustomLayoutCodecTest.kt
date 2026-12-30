package dev.neolao.omniretro.touch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private fun uniform(spot: ControlSpot): CustomLayout = CustomLayout(GBA_PAD.associateWith { spot })

private const val VALID =
    "v1;Dpad:0.5:0.25:1.5;A:0.5:0.25:1.5;B:0.5:0.25:1.5;L:0.5:0.25:1.5;" +
        "R:0.5:0.25:1.5;Start:0.5:0.25:1.5;Select:0.5:0.25:1.5"

class CustomLayoutCodecTest {
    @Test
    fun `a layout is written with its version and one entry per control`() {
        assertEquals(VALID.replaceFirst("v1", "v2"), uniform(ControlSpot(0.5f, 0.25f, 1.5f)).encode())
    }

    @Test
    fun `a layout stored before L2 existed is still read`() {
        assertEquals(uniform(ControlSpot(0.5f, 0.25f, 1.5f)), decodeCustomLayout(VALID, GBA_PAD))
    }

    @Test
    fun `a combination with an unknown button name is refused`() {
        val v2 = VALID.replaceFirst("v1", "v2")
        assertNotNull(decodeCustomLayout("$v2;combo:1:A,L:0.5:0.25:1", GBA_PAD))
        assertNull(decodeCustomLayout("$v2;combo:1:A,L3:0.5:0.25:1", GBA_PAD))
    }

    @Test
    fun `a written layout is read back unchanged`() {
        val layout = uniform(ControlSpot(0.1234567f, 0.9f, 0.5f))
        val varied = CustomLayout(layout.spots + (TouchControl.B to ControlSpot(1f, 0f, 2f)))

        assertEquals(varied, decodeCustomLayout(varied.encode(), GBA_PAD))
    }

    @Test
    fun `no text decodes to no layout`() {
        assertNull(decodeCustomLayout(null, GBA_PAD))
        assertNull(decodeCustomLayout("", GBA_PAD))
    }

    @Test
    fun `garbage decodes to no layout`() {
        assertNull(decodeCustomLayout("garbage", GBA_PAD))
        assertNull(decodeCustomLayout("v1;nonsense", GBA_PAD))
        assertNull(decodeCustomLayout("v1;Dpad:a:b:c;A:0.5:0.5:1", GBA_PAD))
    }

    @Test
    fun `an unknown version decodes to no layout`() {
        assertNull(decodeCustomLayout(VALID.replaceFirst("v1", "v3"), GBA_PAD))
    }

    @Test
    fun `a missing control decodes to no layout`() {
        assertNull(decodeCustomLayout(VALID.substringBeforeLast(";Select"), GBA_PAD))
        assertNull(decodeCustomLayout(VALID.replace("Select:", "Start:"), GBA_PAD))
    }

    @Test
    fun `a repeated control decodes to no layout`() {
        assertNull(decodeCustomLayout("$VALID;A:0.5:0.25:1.5", GBA_PAD))
    }

    @Test
    fun `an unknown control decodes to no layout`() {
        assertNull(decodeCustomLayout(VALID.replace("Select:", "Turbo:"), GBA_PAD))
    }

    @Test
    fun `a size factor out of range decodes to no layout`() {
        assertNull(decodeCustomLayout(VALID.replaceFirst("1.5", "2.7"), GBA_PAD))
        assertNull(decodeCustomLayout(VALID.replaceFirst("1.5", "0.09"), GBA_PAD))
    }

    @Test
    fun `the smallest default size, halved, is a size factor the layouts accept`() {
        // The Nintendo 3DS C-stick is 56 dp wide in a 144 dp control, at 0.5 of its size in a very low window, halved by the slider.
        val smallest = 56f / 144f * 0.5f * 0.5f
        val text = VALID.replaceFirst("1.5", smallest.toString())
        assertNotNull(decodeCustomLayout(text, GBA_PAD))
    }

    @Test
    fun `a position out of the area decodes to no layout`() {
        assertNull(decodeCustomLayout(VALID.replaceFirst("0.5", "1.5"), GBA_PAD))
        assertNull(decodeCustomLayout(VALID.replaceFirst("0.25", "-0.1"), GBA_PAD))
    }

    @Test
    fun `a value that is not a number decodes to no layout`() {
        assertNull(decodeCustomLayout(VALID.replaceFirst("0.5", "NaN"), GBA_PAD))
    }

    @Test
    fun `a nintendo 64 layout stored before the sticks decodes to no layout while a GBA one still decodes`() {
        val old =
            "v2;Dpad:0.2:0.8:1;Cpad:0.8:0.3:1;Y:0.9:0.7:1;B:0.8:0.8:1;L2:0.1:0.1:1;L:0.1:0.2:1;R:0.9:0.2:1;Start:0.5:0.9:1"
        val n64 = padOf("n64")!!

        assertNull(decodeCustomLayout(old, n64))
        assertNotNull(decodeCustomLayout(old.replace("Dpad:0.2:0.8:1;", "Dpad:0.2:0.8:1;LeftStick:0.1:0.9:1;"), n64))
        assertNotNull(decodeCustomLayout(VALID, GBA_PAD))
    }

    @Test
    fun `a Mega Drive layout saved with three buttons is read with X, Y and Z hidden and everything else kept`() {
        val saved = "v2;Dpad:0.2:0.8:1.0;Y:0.6:0.7:1.0;B:0.7:0.7:1.2;A:0.8:0.7:1.0;Start:0.5:0.95:0.9"
        for (padId in listOf("md", "segacd")) {
            val layout = decodeCustomLayout(saved, padOf(padId)!!)!!
            assertEquals(setOf(TouchControl.X, TouchControl.RoundL, TouchControl.RoundR), layout.hidden)
            assertEquals(ControlSpot(0.7f, 0.7f, 1.2f), layout.spots[TouchControl.B])
            assertEquals(
                setOf(TouchControl.Dpad, TouchControl.Y, TouchControl.B, TouchControl.A, TouchControl.Start),
                layout.spots.keys,
            )
        }
    }

    @Test
    fun `a Mega Drive layout saved before the menu button is played as saved, and X can be shown`() {
        val content = ContentSize(360f, 800f)
        val area = Rect(0f, 0f, 360f, 800f)
        val saved = "v2;Dpad:0.25:0.8:1.0;Y:0.6:0.7:1.0;B:0.7:0.6:1.2;A:0.8:0.7:1.0;Start:0.5:0.95:0.9"
        val layout = decodeCustomLayout(saved, padOf("md")!!)!!
        val default = splitScreen(content, Insets(0f, 0f, 0f, 0f), TouchLayout(4f / 3f), "md")

        val played = playedPlacement(default, layout, area)

        assertEquals(
            setOf(TouchControl.Dpad, TouchControl.Y, TouchControl.B, TouchControl.A, TouchControl.Start),
            played.controls.keys,
        )
        val b = played.controls.getValue(TouchControl.B)
        assertEquals(252f, b.center.x, 0.01f)
        assertEquals(480f, b.center.y, 0.01f)
        val shown = layout.showing(TouchControl.X, ControlSpot(0.5f, 0.5f, 1f))
        assertTrue(TouchControl.X in shown.applyTo(default, area).controls)
    }

    @Test
    fun `the default layout of every pad is read back whatever the height of the window`() {
        for (padId in ALL_PAD_IDS) {
            for (height in listOf(60f, 120f, 190f, 272f, 320f)) {
                val content = ContentSize(568f, height)
                val area = Rect(0f, 0f, content.width, content.height)
                val placement = splitScreen(content, Insets(0f, 0f, 0f, 0f), TouchLayout(4f / 3f), padId)
                val text = customLayoutOf(placement, area).encode()
                assertNotNull("$padId $height", decodeCustomLayout(text, padOf(padId)!!))
            }
        }
    }

    @Test
    fun `a Mega Drive layout with its buttons and a player added combination keeps the combination`() {
        val saved =
            "v2;Dpad:0.2:0.8:1.0;Y:0.6:0.7:1.0;B:0.7:0.7:1.2;A:0.8:0.7:1.0;Start:0.5:0.95:0.9;combo:1:Y,B:0.5:0.5:1"
        val layout = decodeCustomLayout(saved, padOf("md")!!)!!
        assertEquals(listOf<TouchControl>(TouchControl.Combo(1, setOf(PadButton.Y, PadButton.B))), layout.added)
    }

    @Test
    fun `a Mega Drive layout missing anything but exactly the three new buttons is still refused`() {
        val md = padOf("md")!!
        val saved = "v2;Dpad:0.2:0.8:1.0;Y:0.6:0.7:1.0;B:0.7:0.7:1.2;A:0.8:0.7:1.0;Start:0.5:0.95:0.9"
        assertNull(decodeCustomLayout(saved.replace(";Start:0.5:0.95:0.9", ""), md))
        assertNull(decodeCustomLayout(saved.replace("Dpad:0.2:0.8:1.0;", ""), md))
        assertNull(decodeCustomLayout("$saved;X:0.4:0.4:1.0", md))
        assertNull(decodeCustomLayout("$saved;X:0.4:0.4:1.0;RoundL:0.4:0.4:1.0", md))
        assertNull(decodeCustomLayout("$saved;RoundL:0.4:0.4:1.0;RoundR:0.4:0.4:1.0", md))
    }

    @Test
    fun `a layout missing the three Mega Drive buttons is refused for another pad`() {
        val saved = "v2;Dpad:0.2:0.8:1.0;Y:0.6:0.7:1.0;B:0.7:0.7:1.2;A:0.8:0.7:1.0;Start:0.5:0.95:0.9"
        assertNull(decodeCustomLayout(saved, padOf("arcade")!!))
        assertNull(decodeCustomLayout(saved, padOf("snes")!!))
    }

    @Test
    fun `an arcade layout saved with L and R is read with them as the round buttons 5 and 6`() {
        val saved =
            "v2;Dpad:0.2:0.8:1.0;B:0.5:0.9:1.0;A:0.6:0.9:1.0;Y:0.5:0.8:1.0;X:0.6:0.8:1.0;" +
                "L:0.3:0.1:0.7;R:0.9:0.2:1.5;Start:0.8:0.95:1.0;Select:0.7:0.95:1.0"
        for (padId in listOf("arcade", "arcade_vertical")) {
            val layout = decodeCustomLayout(saved, padOf(padId)!!)!!
            assertEquals(ControlSpot(0.3f, 0.1f, 0.7f), layout.spots[TouchControl.RoundL])
            assertEquals(ControlSpot(0.9f, 0.2f, 1.5f), layout.spots[TouchControl.RoundR])
            assertEquals(emptySet<TouchControl.Default>(), layout.hidden)
            assertEquals(padOf(padId)!!.toSet(), layout.spots.keys)
        }
    }

    @Test
    fun `an arcade layout saved with L and R hidden is read with the round buttons hidden`() {
        val saved =
            "v2;Dpad:0.2:0.8:1.0;B:0.5:0.9:1.0;A:0.6:0.9:1.0;Y:0.5:0.8:1.0;X:0.6:0.8:1.0;" +
                "Start:0.8:0.95:1.0;Select:0.7:0.95:1.0;hide:L;hide:R"
        val layout = decodeCustomLayout(saved, padOf("arcade")!!)!!
        assertEquals(setOf(TouchControl.RoundL, TouchControl.RoundR), layout.hidden)
        assertEquals(ControlSpot(0.5f, 0.9f, 1.0f), layout.spots[TouchControl.B])
    }

    @Test
    fun `an arcade layout missing a control or naming L twice is still refused`() {
        val pad = padOf("arcade")!!
        val saved =
            "v2;Dpad:0.2:0.8:1.0;B:0.5:0.9:1.0;A:0.6:0.9:1.0;Y:0.5:0.8:1.0;X:0.6:0.8:1.0;" +
                "L:0.3:0.1:0.7;R:0.9:0.2:1.5;Start:0.8:0.95:1.0;Select:0.7:0.95:1.0"
        assertNull(decodeCustomLayout(saved.replace(";Select:0.7:0.95:1.0", ""), pad))
        assertNull(decodeCustomLayout("$saved;RoundL:0.1:0.1:1.0", pad))
        assertNull(decodeCustomLayout(saved.replace(";R:0.9:0.2:1.5", ""), pad))
    }

    @Test
    fun `a layout with L and R is still refused for a pad that never had the round buttons`() {
        val saved =
            "v2;Dpad:0.2:0.8:1.0;A:0.9:0.7:1.0;B:0.8:0.8:1.0;Start:0.6:0.9:1.0;Select:0.4:0.9:1.0;L:0.1:0.1:1;R:0.9:0.1:1"
        assertNull(decodeCustomLayout(saved, padOf("nes")!!))
    }
}

private const val OLD_GAMECUBE =
    "v2;Dpad:0.2:0.9:1.0;LeftStick:0.2:0.7:1.0;RightStick:0.6:0.9:1.0;A:0.8:0.8:1.0;B:0.9:0.7:1.0;" +
        "X:0.7:0.5:0.75;L2:0.1:0.1:1.0;R2:0.9:0.1:1.0;R:0.9:0.2:1.0;Start:0.5:0.9:1.0;hide:Y"

class GameCubeLayoutCodecTest {
    @Test
    fun `a GameCube layout stored with a round X reads the same spots and the hidden Y`() {
        val layout = decodeCustomLayout(OLD_GAMECUBE, padOf("gamecube")!!)!!

        assertEquals(ControlSpot(0.7f, 0.5f, 0.75f), layout.spots.getValue(TouchControl.KidneyX))
        assertEquals(setOf<TouchControl.Default>(TouchControl.KidneyY), layout.hidden)
        assertEquals(OLD_GAMECUBE, layout.encode())
    }

    @Test
    fun `a GameCube layout with X and Y both shown is read`() {
        val text = OLD_GAMECUBE.replace(";hide:Y", ";Y:0.4:0.3:0.75")
        val layout = decodeCustomLayout(text, padOf("gamecube")!!)!!

        assertEquals(ControlSpot(0.4f, 0.3f, 0.75f), layout.spots.getValue(TouchControl.KidneyY))
        assertTrue(layout.hidden.isEmpty())
    }
}
