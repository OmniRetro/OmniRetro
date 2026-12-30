package dev.neolao.omniretro.touch

import dev.neolao.omniretro.rom.KNOWN_SYSTEMS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

private const val DELTA = 0.01f
private val NO_INSETS = Insets(0f, 0f, 0f, 0f)
private val MENU = TouchControl.Action(0, TouchAction.Menu)
private val SMALL_SCREENS = listOf(ContentSize(360f, 640f), ContentSize(640f, 360f))
private val ALL_SCREENS =
    SMALL_SCREENS +
        listOf(
            ContentSize(320f, 480f),
            ContentSize(360f, 520f),
            ContentSize(800f, 1280f),
            ContentSize(1280f, 800f),
        )
private const val GBA_SPOTS =
    "Dpad:0.2:0.8:1.0;A:0.9:0.7:1.0;B:0.8:0.8:1.0;L:0.1:0.1:1.0;R:0.9:0.1:1.0;Start:0.6:0.9:1.0;Select:0.4:0.9:1.0"
private const val NES_SPOTS = "Dpad:0.2:0.8:1;A:0.9:0.7:1;B:0.8:0.8:1;Start:0.6:0.9:1;Select:0.4:0.9:1"
private val SYSTEMS = KNOWN_PADS.filter { padOf(it) != null }

private fun pad(system: String): List<TouchControl.Default> = padOf(system)!!

private fun names(pad: List<TouchControl.Default>): List<String> = pad.map { it.name }

private fun assertCircle(
    expected: Triple<Float, Float, Float>,
    actual: Shape?,
) {
    val circle = actual as Circle
    assertEquals(expected.first, circle.center.x, DELTA)
    assertEquals(expected.second, circle.center.y, DELTA)
    assertEquals(expected.third, circle.radius, DELTA)
}

private fun assertRect(
    expected: List<Float>,
    actual: Shape?,
) {
    val rect = actual as Rect
    assertEquals(expected, listOf(rect.left, rect.top, rect.right, rect.bottom))
}

class TouchPadTest {
    @Test
    fun `each console has exactly its gamepad buttons`() {
        assertEquals(listOf("Dpad", "A", "B", "L", "R", "Start", "Select"), names(pad("gba")))
        assertEquals(listOf("Dpad", "A", "B", "Start", "Select"), names(pad("nes")))
        assertEquals(listOf("Dpad", "A", "B", "Start", "Select"), names(pad("gb")))
        assertEquals(listOf("Dpad", "A", "B", "Start", "Select"), names(pad("gbc")))
        assertEquals(listOf("Dpad", "A", "B", "X", "Y", "L", "R", "Start", "Select"), names(pad("snes")))
        assertEquals(listOf("Dpad", "Y", "B", "A", "RoundL", "X", "RoundR", "Start"), names(pad("md")))
        assertEquals(listOf("Dpad", "B", "A", "Start"), names(pad("sms")))
        assertEquals(listOf("Dpad", "B", "A", "Start"), names(pad("gg")))
        assertEquals(listOf("Dpad", "B", "L", "L2", "Start", "Select"), names(pad("atari2600")))
        assertEquals(listOf("Dpad", "B", "A", "Start", "Select"), names(pad("atari7800")))
        assertEquals(listOf("Dpad", "A", "B", "L", "R", "Start"), names(pad("lynx")))
        assertEquals(listOf("Dpad", "A", "B", "Start", "Select"), names(pad("pce")))
        assertEquals(listOf("Dpad", "B", "A", "Start"), names(pad("ngp")))
        assertEquals(listOf("Dpad", "B", "A", "Start"), names(pad("ngc")))
        assertEquals(listOf("Dpad", "Ypad", "A", "B", "Start"), names(pad("ws")))
        assertEquals(listOf("Dpad", "Ypad", "A", "B", "Start"), names(pad("wsc")))
        assertEquals(listOf("Dpad", "Xpad", "RoundL", "RoundR", "Start"), names(pad("ws_vertical")))
        assertEquals(listOf("Dpad", "Xpad", "RoundL", "RoundR", "Start"), names(pad("wsc_vertical")))
    }

    @Test
    fun `only the WonderSwan and arcade consoles have a vertical pad`() {
        for (system in KNOWN_SYSTEMS) {
            assertEquals(system, system in setOf("ws", "wsc", "arcade"), padOf("${system}_vertical") != null)
        }
        assertNull(padOf("ws_vertical_vertical"))
        assertEquals(listOf("ws", "ws_vertical"), padIdsOf("ws"))
        assertEquals(listOf("wsc", "wsc_vertical"), padIdsOf("wsc"))
        assertEquals(listOf("arcade", "arcade_vertical"), padIdsOf("arcade"))
        assertEquals(listOf("gba"), padIdsOf("gba"))
    }

    @Test
    fun `only the wonderswan pads have the Y pad`() {
        for (system in KNOWN_SYSTEMS) {
            assertEquals(system, system == "ws" || system == "wsc", TouchControl.Ypad in pad(system))
        }
    }

    @Test
    fun `the Y pad presses R2 up, R right, L2 down and L left`() {
        assertEquals(setOf(PadButton.R2, PadButton.R, PadButton.L2, PadButton.L), TouchControl.Ypad.buttons)
        val placement = splitScreen(ContentSize(360f, 640f), NO_INSETS, TouchLayout(14f / 9f), "ws")
        val shape = placement.controls.getValue(TouchControl.Ypad)
        val reach = shape.bounds.width / 2 * 0.75f
        val centre = shape.center
        val expected =
            mapOf(
                Point(centre.x, centre.y - reach) to setOf(PadButton.R2),
                Point(centre.x + reach, centre.y) to setOf(PadButton.R),
                Point(centre.x, centre.y + reach) to setOf(PadButton.L2),
                Point(centre.x - reach, centre.y) to setOf(PadButton.L),
            )

        for ((point, buttons) in expected) {
            assertEquals("$point", buttons, pressedButtons(placement, listOf(point)))
        }
    }

    @Test
    fun `a finger between two arms of the Y pad presses both and one at its centre presses none`() {
        val placement = splitScreen(ContentSize(360f, 640f), NO_INSETS, TouchLayout(14f / 9f), "ws")
        val shape = placement.controls.getValue(TouchControl.Ypad)
        val reach = shape.bounds.width / 2 * 0.5f
        val centre = shape.center

        assertEquals(
            setOf(PadButton.R2, PadButton.R),
            pressedButtons(placement, listOf(Point(centre.x + reach, centre.y - reach))),
        )
        assertEquals(emptySet<PadButton>(), pressedButtons(placement, listOf(centre)))
    }

    @Test
    fun `the Y pad is smaller than the D-pad and above it`() {
        for (content in SMALL_SCREENS) {
            val controls = splitScreen(content, NO_INSETS, TouchLayout(14f / 9f), "ws").controls
            val ypad = controls.getValue(TouchControl.Ypad)
            val dpad = controls.getValue(TouchControl.Dpad)

            assertTrue("$content", ypad.bounds.width < dpad.bounds.width)
            assertTrue("$content", ypad.bounds.bottom <= dpad.bounds.top)
        }
    }

    @Test
    fun `the wonderswan pad keeps A and B adjacent so one finger can press both`() {
        val placement = splitScreen(ContentSize(360f, 640f), NO_INSETS, TouchLayout(14f / 9f), "ws")

        assertEquals(
            setOf(PadButton.A, PadButton.B),
            pressedButtons(placement, listOf(placement.abSpot!!.center)),
        )
    }

    @Test
    fun `a wonderswan layout round trips, needs the Y pad and is refused for another pad`() {
        val placement = splitScreen(ContentSize(360f, 640f), NO_INSETS, TouchLayout.GBA, "ws")
        val layout = customLayoutOf(placement, AREA)
        val text = "v2;Dpad:0.2:0.8:1;Ypad:0.8:0.3:1;A:0.9:0.7:1;B:0.8:0.8:1;Start:0.5:0.9:1"

        assertEquals(layout, decodeCustomLayout(layout.encode(), pad("ws")))
        assertNotNull(decodeCustomLayout(text, pad("ws")))
        assertNull(decodeCustomLayout(text.replace("Ypad:0.8:0.3:1;", ""), pad("ws")))
        assertNull(decodeCustomLayout(text, pad("nes")))
        assertNull(decodeCustomLayout(layout.encode(), pad("gba")))
    }

    @Test
    fun `a wonderswan combination can press the Y pad buttons`() {
        assertEquals(
            listOf(PadButton.A, PadButton.B, PadButton.L, PadButton.R, PadButton.L2, PadButton.R2, PadButton.Start),
            comboButtonsOf(pad("ws")),
        )
    }

    private fun verticalPlacement(content: ContentSize = ContentSize(360f, 640f)) =
        splitScreen(content, NO_INSETS, TouchLayout(9f / 14f, keepClear = false), "ws_vertical")

    @Test
    fun `the X pad presses Y up, X right, A down and B left`() {
        assertEquals(setOf(PadButton.Y, PadButton.X, PadButton.A, PadButton.B), TouchControl.Xpad.buttons)
        val placement = verticalPlacement()
        val shape = placement.controls.getValue(TouchControl.Xpad)
        val reach = shape.bounds.width / 2 * 0.75f
        val centre = shape.center
        val expected =
            mapOf(
                Point(centre.x, centre.y - reach) to setOf(PadButton.Y),
                Point(centre.x + reach, centre.y) to setOf(PadButton.X),
                Point(centre.x, centre.y + reach) to setOf(PadButton.A),
                Point(centre.x - reach, centre.y) to setOf(PadButton.B),
            )

        for ((point, buttons) in expected) {
            assertEquals("$point", buttons, pressedButtons(placement, listOf(point)))
        }
        assertEquals(emptySet<PadButton>(), pressedButtons(placement, listOf(centre)))
    }

    @Test
    fun `the vertical A and B press the RetroPad L and R`() {
        val placement = verticalPlacement()

        assertEquals(
            setOf(PadButton.L),
            pressedButtons(placement, listOf(placement.controls.getValue(TouchControl.RoundL).center)),
        )
        assertEquals(
            setOf(PadButton.R),
            pressedButtons(placement, listOf(placement.controls.getValue(TouchControl.RoundR).center)),
        )
        assertTrue(placement.controls.getValue(TouchControl.RoundL) is Circle)
    }

    @Test
    fun `a vertical layout round trips and is refused for the horizontal pad`() {
        val layout = customLayoutOf(verticalPlacement(), AREA)

        assertEquals(layout, decodeCustomLayout(layout.encode(), pad("ws_vertical")))
        assertNull(decodeCustomLayout(layout.encode(), pad("ws")))
        val horizontal =
            customLayoutOf(splitScreen(ContentSize(360f, 640f), NO_INSETS, TouchLayout.GBA, "ws"), AREA)
        assertNull(decodeCustomLayout(horizontal.encode(), pad("ws_vertical")))
    }

    @Test
    fun `a vertical combination can press the X pad and the vertical A and B buttons`() {
        assertEquals(
            listOf(PadButton.A, PadButton.B, PadButton.X, PadButton.Y, PadButton.L, PadButton.R, PadButton.Start),
            comboButtonsOf(pad("ws_vertical")),
        )
    }

    @Test
    fun `only the atari 2600, PlayStation, nintendo 64, gamecube, dreamcast and 3ds pads have the L2 control`() {
        for (system in KNOWN_SYSTEMS) {
            assertEquals(
                system,
                system in setOf("atari2600", "psx", "ps2", "n64", "gamecube", "dreamcast", "3ds"),
                TouchControl.L2 in pad(system),
            )
        }
    }

    @Test
    fun `the atari 2600 difficulty controls sit on the shoulder row above the D-pad`() {
        for (content in SMALL_SCREENS) {
            val controls = splitScreen(content, NO_INSETS, TouchLayout(4f / 3f), "atari2600").controls
            val l = controls.getValue(TouchControl.L).bounds
            val l2 = controls.getValue(TouchControl.L2).bounds
            val dpad = controls.getValue(TouchControl.Dpad).bounds

            assertEquals("$content", l.top, l2.top, DELTA)
            assertTrue("$content L2 right of L", l2.left >= l.right)
            assertTrue("$content shoulders above the D-pad", l.bottom <= dpad.top)
        }
    }

    @Test
    fun `a finger on the 2600 difficulty controls presses L and L2`() {
        val placement = splitScreen(ContentSize(360f, 640f), NO_INSETS, TouchLayout(4f / 3f), "atari2600")

        val l = placement.controls.getValue(TouchControl.L).center
        val l2 = placement.controls.getValue(TouchControl.L2).center
        assertEquals(setOf(PadButton.L), pressedButtons(placement, listOf(l)))
        assertEquals(setOf(PadButton.L2), pressedButtons(placement, listOf(l2)))
    }

    @Test
    fun `an atari 2600 layout round trips and a layout of another pad is refused for it`() {
        val placement = splitScreen(ContentSize(360f, 640f), NO_INSETS, TouchLayout.GBA, "atari2600")
        val a2600 = customLayoutOf(placement, AREA)

        assertEquals(a2600, decodeCustomLayout(a2600.encode(), pad("atari2600")))
        assertNull(decodeCustomLayout(a2600.encode(), pad("gba")))
        val gba = customLayoutOf(splitScreen(ContentSize(360f, 640f), NO_INSETS, TouchLayout.GBA, "gba"), AREA)
        assertEquals(gba, decodeCustomLayout(gba.encode(), pad("gba")))
        assertNull(decodeCustomLayout("${gba.encode()};L2:0.1:0.1:1", pad("gba")))
    }

    @Test
    fun `a system with no known pad has no touch controls`() {
        assertNull(padOf("unknown"))
        assertNull(padOf(""))
        assertNull(padOf("GBA"))
    }

    @Test
    fun `a combination offers only the buttons of the pad`() {
        assertEquals(
            listOf(PadButton.A, PadButton.B, PadButton.Start, PadButton.Select),
            comboButtonsOf(pad("nes")),
        )
        assertEquals(
            listOf(PadButton.A, PadButton.B, PadButton.L, PadButton.R, PadButton.Start, PadButton.Select),
            comboButtonsOf(pad("gba")),
        )
        assertEquals(
            listOf(
                PadButton.A,
                PadButton.B,
                PadButton.X,
                PadButton.Y,
                PadButton.L,
                PadButton.R,
                PadButton.Start,
                PadButton.Select,
            ),
            comboButtonsOf(pad("snes")),
        )
    }

    @Test
    fun `a placement holds exactly the controls of its pad`() {
        for (system in SYSTEMS) {
            for (content in ALL_SCREENS) {
                val placement = splitScreen(content, NO_INSETS, TouchLayout(4f / 3f), system)

                assertEquals("$system $content", pad(system).toSet() + MENU, placement.controls.keys)
            }
        }
    }

    @Test
    fun `a pad that is not known places no control`() {
        val placement = splitScreen(ContentSize(360f, 640f), NO_INSETS, TouchLayout.GBA, "nothing")

        assertTrue(placement.controls.isEmpty())
    }

    @Test
    fun `the gba placement stands where the original pad has it in portrait`() {
        val placement = splitScreen(ContentSize(360f, 640f), NO_INSETS, TouchLayout.GBA, "gba")

        // The line over the bottom row is 556 down: 640 less 30 under the row, its 48 and 6 between.
        assertEquals(1f, placement.scale, DELTA)
        assertCircle(Triple(88f, 484f, 72f), placement.controls[TouchControl.Dpad])
        assertCircle(Triple(312f, 464f, 32f), placement.controls[TouchControl.A])
        assertCircle(Triple(240f, 496f, 32f), placement.controls[TouchControl.B])
        assertRect(listOf(16f, 360f, 104f, 404f), placement.controls[TouchControl.L])
        assertRect(listOf(256f, 360f, 344f, 404f), placement.controls[TouchControl.R])
        assertRect(listOf(212f, 570f, 284f, 602f), placement.controls[TouchControl.Start])
        assertRect(listOf(76f, 570f, 148f, 602f), placement.controls[TouchControl.Select])
    }

    @Test
    fun `the gba placement stands where the original pad has it in landscape`() {
        val placement = splitScreen(ContentSize(640f, 360f), NO_INSETS, TouchLayout.GBA, "gba")

        assertEquals(0.75f, placement.scale, DELTA)
        assertCircle(Triple(70f, 236f, 54f), placement.controls[TouchControl.Dpad])
        assertCircle(Triple(600f, 221f, 24f), placement.controls[TouchControl.A])
        assertCircle(Triple(546f, 245f, 24f), placement.controls[TouchControl.B])
        assertRect(listOf(16f, 16f, 82f, 49f), placement.controls[TouchControl.L])
        assertRect(listOf(558f, 16f, 624f, 49f), placement.controls[TouchControl.R])
        assertRect(listOf(16f, 308f, 70f, 332f), placement.controls[TouchControl.Select])
        assertRect(listOf(76f, 308f, 130f, 332f), placement.controls[TouchControl.Start])
    }

    @Test
    fun `the snes face buttons form a diamond with X on top, Y left, A right and B at the bottom`() {
        for (content in SMALL_SCREENS) {
            val controls = splitScreen(content, NO_INSETS, TouchLayout(4f / 3f), "snes").controls
            val a = controls.getValue(TouchControl.A).center
            val b = controls.getValue(TouchControl.B).center
            val x = controls.getValue(TouchControl.X).center
            val y = controls.getValue(TouchControl.Y).center

            assertEquals("$content", x.x, b.x, DELTA)
            assertEquals("$content", a.y, y.y, DELTA)
            assertTrue("$content X above the A/Y line", x.y < a.y)
            assertTrue("$content B below the A/Y line", b.y > a.y)
            assertTrue("$content Y left of the X/B line", y.x < x.x)
            assertTrue("$content A right of the X/B line", a.x > x.x)
            assertEquals("$content", a.x - x.x, x.x - y.x, DELTA)
            assertEquals("$content", b.y - a.y, a.y - x.y, DELTA)
        }
    }

    @Test
    fun `the snes diamond sits right of the D-pad and below the shoulders`() {
        for (content in SMALL_SCREENS) {
            val controls = splitScreen(content, NO_INSETS, TouchLayout(4f / 3f), "snes").controls
            val dpad = controls.getValue(TouchControl.Dpad).bounds
            val shoulder = controls.getValue(TouchControl.R).bounds
            val y = controls.getValue(TouchControl.Y).bounds
            val x = controls.getValue(TouchControl.X).bounds

            assertTrue("$content", y.left > dpad.right)
            assertTrue("$content", x.top > shoulder.bottom)
        }
    }

    @Test
    fun `without L and R the stack has no top row so the other controls can be larger`() {
        val content = ContentSize(360f, 480f)
        val gba = splitScreen(content, NO_INSETS, TouchLayout(4f / 3f), "gba")
        val nes = splitScreen(content, NO_INSETS, TouchLayout(4f / 3f), "nes")

        assertTrue("${nes.scale} vs ${gba.scale}", nes.scale > gba.scale)
    }

    @Test
    fun `Start and Select are on the bottom row of every pad in portrait, below the D-pad`() {
        for (system in SYSTEMS) {
            val content = ContentSize(360f, 640f)
            val controls = splitScreen(content, NO_INSETS, TouchLayout(4f / 3f), system).controls
            val start = controls.getValue(TouchControl.Start).bounds
            val dpad = controls.getValue(TouchControl.Dpad).bounds

            assertTrue(system, start.top >= dpad.bottom)
            val select = controls[TouchControl.Select]?.bounds
            if (select != null) {
                assertTrue(system, select.top >= dpad.bottom)
            }
            assertEquals(system, content.height - 30f - 24f, start.center.y, DELTA)
        }
    }

    @Test
    fun `a finger on a snes button presses only that button`() {
        val placement = splitScreen(ContentSize(360f, 640f), NO_INSETS, TouchLayout(4f / 3f), "snes")
        val expected =
            mapOf(
                TouchControl.X to PadButton.X,
                TouchControl.Y to PadButton.Y,
                TouchControl.A to PadButton.A,
                TouchControl.B to PadButton.B,
            )

        for ((control, button) in expected) {
            val centre = placement.controls.getValue(control).center

            assertEquals(setOf(button), pressedButtons(placement, listOf(centre)))
        }
    }

    @Test
    fun `A and B share a spot on the diamond as they are adjacent, and X and Y do not`() {
        val placement = splitScreen(ContentSize(360f, 640f), NO_INSETS, TouchLayout(4f / 3f), "snes")
        val spot = placement.abSpot

        assertNotNull(spot)
        assertEquals(setOf(PadButton.A, PadButton.B), pressedButtons(placement, listOf(spot!!.center)))
    }

    @Test
    fun `a finger on a mega drive button presses the RetroPad button behind its label`() {
        val placement = splitScreen(ContentSize(360f, 640f), NO_INSETS, TouchLayout(4f / 3f), "md")

        for (button in listOf(PadButton.Y, PadButton.B, PadButton.A, PadButton.L, PadButton.X, PadButton.R)) {
            val control = pad("md").first { it.buttons == setOf(button) }
            val centre = placement.controls.getValue(control).center

            assertEquals(setOf(button), pressedButtons(placement, listOf(centre)))
        }
    }

    @Test
    fun `a mega drive layout round trips and is refused with a repeated button or an L`() {
        val md = customLayoutOf(splitScreen(ContentSize(360f, 640f), NO_INSETS, TouchLayout.GBA, "md"), AREA)

        assertEquals(md, decodeCustomLayout(md.encode(), pad("md")))
        assertNull(decodeCustomLayout("${md.encode()};X:0.1:0.1:1", pad("md")))
        assertNull(decodeCustomLayout("${md.encode()};L:0.1:0.1:1", pad("md")))
        assertNull(decodeCustomLayout(md.encode(), pad("nes")))
        val snes = customLayoutOf(splitScreen(ContentSize(360f, 640f), NO_INSETS, TouchLayout.GBA, "snes"), AREA)
        assertNull(decodeCustomLayout(snes.encode(), pad("md")))
    }

    @Test
    fun `a master system layout round trips for sms and gg`() {
        val sms = customLayoutOf(splitScreen(ContentSize(360f, 640f), NO_INSETS, TouchLayout.GBA, "sms"), AREA)

        assertEquals(sms, decodeCustomLayout(sms.encode(), pad("gg")))
        assertNull(decodeCustomLayout("${sms.encode()};Select:0.1:0.1:1", pad("sms")))
    }

    @Test
    fun `a gba layout saved by the current format still decodes for gba`() {
        val saved = "v2;$GBA_SPOTS"

        val decoded = decodeCustomLayout(saved, pad("gba"))

        assertEquals(pad("gba").toSet(), decoded?.spots?.keys)
        assertEquals(ControlSpot(0.2f, 0.8f, 1f), decoded?.spots?.get(TouchControl.Dpad))
    }

    @Test
    fun `a gba layout hiding L still decodes for gba`() {
        val saved = "v2;${GBA_SPOTS.replace("L:0.1:0.1:1.0;", "")};hide:L"

        val decoded = decodeCustomLayout(saved, pad("gba"))

        assertEquals(setOf(TouchControl.L), decoded?.hidden)
    }

    @Test
    fun `a layout holding L is not accepted for nes`() {
        val gbaLayout =
            customLayoutOf(splitScreen(ContentSize(360f, 640f), NO_INSETS, TouchLayout.GBA, "gba"), AREA)

        assertNull(decodeCustomLayout(gbaLayout.encode(), pad("nes")))
        assertNull(
            decodeCustomLayout(
                "v2;$NES_SPOTS;hide:L",
                pad("nes"),
            ),
        )
    }

    @Test
    fun `a nes layout round trips for nes and is not accepted for gba or snes`() {
        val nes = customLayoutOf(splitScreen(ContentSize(360f, 640f), NO_INSETS, TouchLayout.GBA, "nes"), AREA)

        assertEquals(nes, decodeCustomLayout(nes.encode(), pad("nes")))
        assertNull(decodeCustomLayout(nes.encode(), pad("gba")))
        assertNull(decodeCustomLayout(nes.encode(), pad("snes")))
    }

    @Test
    fun `a snes layout with X and Y round trips for snes only`() {
        val snes = customLayoutOf(splitScreen(ContentSize(360f, 640f), NO_INSETS, TouchLayout.GBA, "snes"), AREA)

        assertEquals(snes, decodeCustomLayout(snes.encode(), pad("snes")))
        assertNull(decodeCustomLayout(snes.encode(), pad("gba")))
    }

    @Test
    fun `a combination holding a button the pad has not is not accepted`() {
        val combo = "combo:1:A,X:0.5:0.5:1"

        assertNull(decodeCustomLayout("v2;$GBA_SPOTS;$combo", pad("gba")))
        assertNull(decodeCustomLayout("v2;$NES_SPOTS;$combo", pad("nes")))
        val snesLayout = "v2;$GBA_SPOTS;X:0.1:0.1:1;Y:0.2:0.2:1;$combo"
        assertNotNull(decodeCustomLayout(snesLayout, pad("snes")))
    }

    @Test
    fun `an empty pad accepts only an empty layout`() {
        assertNull(decodeCustomLayout("v2;Dpad:0.2:0.8:1", emptyList()))
        assertEquals(CustomLayout(emptyMap()), decodeCustomLayout("v2", emptyList()))
    }

    @Test
    fun `the nintendo ds has the super nintendo pad`() {
        assertEquals(names(pad("snes")), names(pad("nds")))
        assertEquals(listOf("Dpad", "A", "B", "X", "Y", "L", "R", "Start", "Select"), names(pad("nds")))
    }

    @Test
    fun `the PlayStation pad has the diamond, four shoulders and both sticks`() {
        assertEquals(
            listOf("Dpad", "LeftStick", "RightStick", "A", "B", "X", "Y", "L", "R", "L2", "R2", "Start", "Select"),
            names(pad("psx")),
        )
    }

    @Test
    fun `the pc engine cd pad is the pc engine pad`() {
        assertEquals(pad("pce"), pad("pcecd"))
        assertEquals(listOf("Dpad", "A", "B", "Start", "Select"), names(pad("pcecd")))
    }

    @Test
    fun `the sega cd pad is the mega drive pad`() {
        assertEquals(pad("md"), pad("segacd"))
    }

    @Test
    fun `the PlayStation L2 and R2 sit above L and R, each over its own side`() {
        for (content in SMALL_SCREENS) {
            val controls = splitScreen(content, NO_INSETS, TouchLayout(4f / 3f), "psx").controls
            val l = controls.getValue(TouchControl.L).bounds
            val r = controls.getValue(TouchControl.R).bounds
            val l2 = controls.getValue(TouchControl.L2).bounds
            val r2 = controls.getValue(TouchControl.R2).bounds
            val dpad = controls.getValue(TouchControl.Dpad).bounds

            assertEquals("$content", l.left, l2.left, DELTA)
            assertEquals("$content", r.left, r2.left, DELTA)
            assertTrue("$content L2 above L", l2.bottom <= l.top)
            assertTrue("$content R2 above R", r2.bottom <= r.top)
            assertTrue("$content shoulders above the D-pad", l.bottom <= dpad.top)
        }
    }

    @Test
    fun `a PlayStation layout survives the codec and a finger on R2 presses R2`() {
        val placement = splitScreen(ContentSize(360f, 640f), NO_INSETS, TouchLayout(4f / 3f), "psx")
        val layout = customLayoutOf(placement, AREA)
        val r2 = placement.controls.getValue(TouchControl.R2).center

        assertEquals(layout, decodeCustomLayout(layout.encode(), pad("psx")))
        assertEquals(setOf(PadButton.R2), pressedButtons(placement, listOf(r2)))
    }

    @Test
    fun `the PSP pad is the PlayStation pad without L2, R2 and the right stick`() {
        assertEquals(
            listOf("Dpad", "LeftStick", "A", "B", "X", "Y", "L", "R", "Start", "Select"),
            names(pad("psp")),
        )
        assertEquals(names(pad("psx")) - setOf("L2", "R2", "RightStick"), names(pad("psp")))
    }

    @Test
    fun `the nintendo 64 pad has the D-pad, A, B, Z, L, R, Start, the C cross and the left stick`() {
        assertEquals(listOf("Dpad", "LeftStick", "Cpad", "Y", "B", "L2", "L", "R", "Start"), names(pad("n64")))
    }

    @Test
    fun `the gamecube pad has the D-pad, both sticks, A, B, X, Y, the triggers L2 and R2, Z as R and Start`() {
        assertEquals(
            listOf("Dpad", "LeftStick", "RightStick", "A", "B", "X", "Y", "L2", "R2", "R", "Start"),
            names(pad("gamecube")),
        )
    }

    @Test
    fun `the 3DS pad has the D-pad, both sticks, A, B, X, Y, L, R, the triggers ZL and ZR, Start and Select`() {
        assertEquals(
            listOf("Dpad", "LeftStick", "RightStick", "A", "B", "X", "Y", "L", "R", "L2", "R2", "Start", "Select"),
            names(pad("3ds")),
        )
    }

    @Test
    fun `only the analog consoles have a left stick and only the PlayStation, gamecube and 3ds a right stick`() {
        for (system in KNOWN_SYSTEMS) {
            assertEquals(
                system,
                system in setOf("n64", "psp", "psx", "ps2", "gamecube", "dreamcast", "3ds"),
                TouchControl.LeftStick in pad(system),
            )
            assertEquals(
                system,
                system in setOf("psx", "ps2", "gamecube", "3ds"),
                TouchControl.RightStick in pad(system),
            )
        }
    }

    @Test
    fun `no pad has both the C cross and the right stick as both drive the right stick`() {
        for (id in KNOWN_PADS) {
            val pad = pad(id)
            assertTrue(id, TouchControl.Cpad !in pad || TouchControl.RightStick !in pad)
        }
    }

    @Test
    fun `the sticks press no button`() {
        assertEquals(emptySet<PadButton>(), TouchControl.LeftStick.buttons)
        assertEquals(emptySet<PadButton>(), TouchControl.RightStick.buttons)
        assertEquals(DPAD_SIZE, TouchControl.LeftStick.width, DELTA)
        assertEquals(Outline.Round, TouchControl.RightStick.outline)
    }

    @Test
    fun `the C cross presses the four right stick directions`() {
        assertEquals(
            setOf(
                PadButton.RightStickUp,
                PadButton.RightStickRight,
                PadButton.RightStickDown,
                PadButton.RightStickLeft,
            ),
            TouchControl.Cpad.buttons,
        )
    }

    @Test
    fun `a finger on an arm of the C cross presses that stick direction and one at its centre none`() {
        for (content in SMALL_SCREENS) {
            val placement = splitScreen(content, NO_INSETS, TouchLayout(4f / 3f), "n64")
            val shape = placement.controls.getValue(TouchControl.Cpad)
            val reach = shape.bounds.width / 2 * 0.75f
            val centre = shape.center
            val expected =
                mapOf(
                    Point(centre.x, centre.y - reach) to setOf(PadButton.RightStickUp),
                    Point(centre.x + reach, centre.y) to setOf(PadButton.RightStickRight),
                    Point(centre.x, centre.y + reach) to setOf(PadButton.RightStickDown),
                    Point(centre.x - reach, centre.y) to setOf(PadButton.RightStickLeft),
                    centre to emptySet(),
                )

            for ((point, buttons) in expected) {
                assertEquals("$content $point", buttons, pressedButtons(placement, listOf(point)))
            }
        }
    }

    @Test
    fun `a finger anywhere on a round C button presses its direction`() {
        val placement = splitScreen(ContentSize(360f, 640f), NO_INSETS, TouchLayout(4f / 3f), "n64")
        val shape = placement.controls.getValue(TouchControl.Cpad)
        val radius = shape.bounds.width / 2
        val arms =
            mapOf(
                PadButton.RightStickUp to Point(0f, -1f),
                PadButton.RightStickRight to Point(1f, 0f),
                PadButton.RightStickDown to Point(0f, 1f),
                PadButton.RightStickLeft to Point(-1f, 0f),
            )
        val nearRim = radius * C_BUTTON_RADIUS * 0.98f

        for ((button, arm) in arms) {
            val x = shape.center.x + arm.x * radius * C_BUTTON_DISTANCE
            val y = shape.center.y + arm.y * radius * C_BUTTON_DISTANCE
            for (degrees in 0 until 360 step 15) {
                val angle = Math.toRadians(degrees.toDouble())
                val point = Point(x + nearRim * cos(angle).toFloat(), y + nearRim * sin(angle).toFloat())
                assertEquals("$button at $degrees", setOf(button), pressedButtons(placement, listOf(point)))
            }
        }
    }

    @Test
    fun `a finger between two arms of the C cross presses no direction`() {
        val placement = splitScreen(ContentSize(360f, 640f), NO_INSETS, TouchLayout(4f / 3f), "n64")
        val shape = placement.controls.getValue(TouchControl.Cpad)
        val reach = shape.bounds.width / 2 * 0.5f
        val corner = Point(shape.center.x + reach, shape.center.y - reach)

        assertEquals(emptySet<PadButton>(), pressedButtons(placement, listOf(corner)))
    }

    @Test
    fun `the nintendo 64 has L and R over Z, all above the C cross and the D-pad`() {
        for (content in SMALL_SCREENS) {
            val controls = splitScreen(content, NO_INSETS, TouchLayout(4f / 3f), "n64").controls
            val z = controls.getValue(TouchControl.L2).bounds
            val l = controls.getValue(TouchControl.L).bounds
            val r = controls.getValue(TouchControl.R).bounds
            val c = controls.getValue(TouchControl.Cpad).bounds
            val dpad = controls.getValue(TouchControl.Dpad).bounds

            assertTrue("$content Z under L", l.bottom <= z.top)
            assertEquals("$content", l.top, r.top, DELTA)
            assertTrue("$content C cross below the shoulders", z.bottom <= c.top)
            assertTrue("$content D-pad below the shoulders", z.bottom <= dpad.top)
        }
    }

    @Test
    fun `a finger on a stick presses no button`() {
        val placement = splitScreen(ContentSize(360f, 640f), NO_INSETS, TouchLayout(4f / 3f), "psx")

        for (stick in listOf(TouchControl.LeftStick, TouchControl.RightStick)) {
            val centre = placement.controls.getValue(stick).center
            assertEquals(stick.name, emptySet<PadButton>(), pressedButtons(placement, listOf(centre)))
        }
    }

    @Test
    fun `a default analog layout keeps the D-pad at its smaller size through the codec`() {
        val placement = splitScreen(ContentSize(360f, 640f), NO_INSETS, TouchLayout(4f / 3f), "n64")
        val layout = customLayoutOf(placement, AREA)
        val applied = layout.applyTo(placement, AREA)

        val before = placement.controls.getValue(TouchControl.Dpad) as Circle
        val after = applied.controls.getValue(TouchControl.Dpad) as Circle
        assertEquals(before.radius, after.radius, DELTA)
        assertEquals(layout, decodeCustomLayout(layout.encode(), pad("n64")))
    }

    @Test
    fun `a nintendo 64 layout survives the codec and a finger on Z presses L2`() {
        val placement = splitScreen(ContentSize(360f, 640f), NO_INSETS, TouchLayout(4f / 3f), "n64")
        val layout = customLayoutOf(placement, AREA)
        val z = placement.controls.getValue(TouchControl.L2).center

        assertEquals(layout, decodeCustomLayout(layout.encode(), pad("n64")))
        assertEquals(setOf(PadButton.L2), pressedButtons(placement, listOf(z)))
    }

    @Test
    fun `the landscape picture does not depend on the pad, the Mega Drive one included`() {
        val content = ContentSize(800f, 360f)
        val md = splitScreen(content, NO_INSETS, TouchLayout(4f / 3f), "md")
        val nes = splitScreen(content, NO_INSETS, TouchLayout(4f / 3f), "nes")

        assertEquals(nes.picture, md.picture)
    }

    @Test
    fun `the pad ids a console lists for editing are its own, its vertical one and its screen layouts`() {
        assertEquals(listOf("gba"), touchPadIdsOf("gba"))
        assertEquals(listOf("ws", "ws_vertical"), touchPadIdsOf("ws"))
        assertEquals(listOf("wsc", "wsc_vertical"), touchPadIdsOf("wsc"))
        assertEquals(listOf("arcade", "arcade_vertical"), touchPadIdsOf("arcade"))
        assertEquals(listOf("nds_stacked", "nds_side", "nds_hybrid", "nds_one"), touchPadIdsOf("nds"))
        assertEquals(listOf("3ds_stacked", "3ds_side", "3ds_hybrid", "3ds_one"), touchPadIdsOf("3ds"))
    }
}

private val AREA = Rect(0f, 0f, 360f, 640f)
