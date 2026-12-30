package dev.neolao.omniretro.touch

import dev.neolao.omniretro.display.DsLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ButtonLabelsTest {
    @Test
    fun `mega drive shows the RetroPad Y, B and A as A, B and C`() {
        assertEquals(ButtonFace.Text("A"), buttonFace("md", PadButton.Y))
        assertEquals(ButtonFace.Text("B"), buttonFace("md", PadButton.B))
        assertEquals(ButtonFace.Text("C"), buttonFace("md", PadButton.A))
    }

    @Test
    fun `master system and game gear show the RetroPad B and A as 1 and 2`() {
        for (system in listOf("sms", "gg")) {
            assertEquals(system, ButtonFace.Text("1"), buttonFace(system, PadButton.B))
            assertEquals(system, ButtonFace.Text("2"), buttonFace(system, PadButton.A))
        }
    }

    @Test
    fun `atari systems name their buttons as the consoles do`() {
        assertEquals(ButtonFace.Text("Fire"), buttonFace("atari2600", PadButton.B))
        assertEquals(ButtonFace.Text("Reset"), buttonFace("atari2600", PadButton.Start))
        assertEquals(ButtonFace.Text("Diff A"), buttonFace("atari2600", PadButton.L))
        assertEquals(ButtonFace.Text("Diff B"), buttonFace("atari2600", PadButton.L2))
        assertEquals(ButtonFace.Text("L2"), buttonFace("snes", PadButton.L2))
        assertEquals(ButtonFace.Text("1"), buttonFace("atari7800", PadButton.B))
        assertEquals(ButtonFace.Text("2"), buttonFace("atari7800", PadButton.A))
        assertEquals(ButtonFace.Text("Pause"), buttonFace("atari7800", PadButton.Start))
        assertEquals(ButtonFace.Text("Option 1"), buttonFace("lynx", PadButton.L))
        assertEquals(ButtonFace.Text("Option 2"), buttonFace("lynx", PadButton.R))
        assertEquals(ButtonFace.Text("Pause"), buttonFace("lynx", PadButton.Start))
        assertEquals(ButtonFace.Text("Select"), buttonFace("atari2600", PadButton.Select))
        assertEquals(ButtonFace.Text("A"), buttonFace("lynx", PadButton.A))
    }

    @Test
    fun `the pc engine names its buttons I, II and Run`() {
        assertEquals(ButtonFace.Text("I"), buttonFace("pce", PadButton.A))
        assertEquals(ButtonFace.Text("II"), buttonFace("pce", PadButton.B))
        assertEquals(ButtonFace.Text("Run"), buttonFace("pce", PadButton.Start))
        assertEquals(ButtonFace.Text("Select"), buttonFace("pce", PadButton.Select))
    }

    @Test
    fun `the neo geo pocket shows the RetroPad B and A as A and B and Start as Option`() {
        for (system in listOf("ngp", "ngc")) {
            assertEquals(system, ButtonFace.Text("A"), buttonFace(system, PadButton.B))
            assertEquals(system, ButtonFace.Text("B"), buttonFace(system, PadButton.A))
            assertEquals(system, ButtonFace.Text("Option"), buttonFace(system, PadButton.Start))
        }
    }

    @Test
    fun `the horizontal wonderswan names the Y pad arms Y1 to Y4 and keeps A and B`() {
        for (system in listOf("ws", "wsc")) {
            assertEquals(system, ButtonFace.Text("Y1"), buttonFace(system, PadButton.R2))
            assertEquals(system, ButtonFace.Text("Y2"), buttonFace(system, PadButton.R))
            assertEquals(system, ButtonFace.Text("Y3"), buttonFace(system, PadButton.L2))
            assertEquals(system, ButtonFace.Text("Y4"), buttonFace(system, PadButton.L))
            assertEquals(system, ButtonFace.Text("A"), buttonFace(system, PadButton.A))
            assertNull(system, ownFace(system, PadButton.A))
            assertNull(system, ownFaceOf(TouchControl.Ypad, system))
        }
    }

    @Test
    fun `the vertical wonderswan names the X pad arms X1 to X4 and the L and R buttons A and B`() {
        for (system in listOf("ws_vertical", "wsc_vertical")) {
            assertEquals(system, ButtonFace.Text("X1"), buttonFace(system, PadButton.Y))
            assertEquals(system, ButtonFace.Text("X2"), buttonFace(system, PadButton.X))
            assertEquals(system, ButtonFace.Text("X3"), buttonFace(system, PadButton.A))
            assertEquals(system, ButtonFace.Text("X4"), buttonFace(system, PadButton.B))
            assertEquals(system, ButtonFace.Text("A"), ownFaceOf(TouchControl.RoundL, system))
            assertEquals(system, ButtonFace.Text("B"), ownFaceOf(TouchControl.RoundR, system))
            assertNull(system, ownFaceOf(TouchControl.Xpad, system))
        }
    }

    @Test
    fun `the gamepad shows both names of a wonderswan button used by both pads`() {
        assertEquals(listOf(ButtonFace.Text("Y4"), ButtonFace.Text("A")), buttonFaces("ws", PadButton.L))
        assertEquals(listOf(ButtonFace.Text("Y2"), ButtonFace.Text("B")), buttonFaces("wsc", PadButton.R))
        assertEquals(listOf(ButtonFace.Text("A"), ButtonFace.Text("X3")), buttonFaces("ws", PadButton.A))
        assertEquals(listOf(ButtonFace.Text("B"), ButtonFace.Text("X4")), buttonFaces("ws", PadButton.B))
    }

    @Test
    fun `the gamepad shows one name for a wonderswan button used by one pad or named the same`() {
        assertEquals(listOf(ButtonFace.Text("Y1")), buttonFaces("ws", PadButton.R2))
        assertEquals(listOf(ButtonFace.Text("Y3")), buttonFaces("ws", PadButton.L2))
        assertEquals(listOf(ButtonFace.Text("X1")), buttonFaces("ws", PadButton.Y))
        assertEquals(listOf(ButtonFace.Text("X2")), buttonFaces("wsc", PadButton.X))
        assertEquals(listOf(ButtonFace.Text("Start")), buttonFaces("ws", PadButton.Start))
    }

    @Test
    fun `the gamepad shows the one name of a button of any other console`() {
        assertEquals(listOf(ButtonFace.Text("A")), buttonFaces("gba", PadButton.A))
        assertEquals(listOf(ButtonFace.Text("A")), buttonFaces("md", PadButton.Y))
        assertEquals(listOf(ButtonFace.Text("Fire")), buttonFaces("atari2600", PadButton.B))
        assertEquals(listOf(ButtonFace.Text("A")), buttonFaces("unknown", PadButton.A))
    }

    @Test
    fun `a control is described by the label of its single button when it has one of its own`() {
        assertEquals(ButtonFace.Text("Diff B"), ownFaceOf(TouchControl.L2, "atari2600"))
        assertEquals(ButtonFace.Text("Reset"), ownFaceOf(TouchControl.Start, "atari2600"))
        assertEquals(ButtonFace.Text("Option 1"), ownFaceOf(TouchControl.L, "lynx"))
        assertEquals(ButtonFace.Text("C"), ownFaceOf(TouchControl.A, "md"))
    }

    @Test
    fun `a control with no face of its own, a combination or an action has no own face`() {
        assertNull(ownFaceOf(TouchControl.A, "gba"))
        assertNull(ownFaceOf(TouchControl.Start, "md"))
        assertNull(ownFaceOf(TouchControl.Dpad, "atari2600"))
        assertNull(ownFaceOf(TouchControl.Combo(1, setOf(PadButton.A, PadButton.B)), "md"))
        assertNull(ownFaceOf(TouchControl.Action(1, TouchAction.Menu), "md"))
    }

    @Test
    fun `other systems and other buttons keep the button name`() {
        assertEquals(ButtonFace.Text("A"), buttonFace("gba", PadButton.A))
        assertEquals(ButtonFace.Text("Y"), buttonFace("snes", PadButton.Y))
        assertEquals(ButtonFace.Text("Start"), buttonFace("md", PadButton.Start))
        assertEquals(ButtonFace.Text("A"), buttonFace("unknown", PadButton.A))
    }

    @Test
    fun `every labelled system is known and every labelled button is on its pad`() {
        val screenLayoutPads = DsLayout.entries.map { dsPadId("3ds", it) }
        for ((system, labels) in BUTTON_LABELS_BY_SYSTEM) {
            assertTrue("$system is not a known pad", system in KNOWN_PADS + screenLayoutPads)
            for (button in labels.keys) {
                assertTrue("$system has no $button button", padOf(system).orEmpty().any { button in it.buttons })
            }
        }
    }

    @Test
    fun `a console label of Start or Select replaces the generic text, other consoles have none`() {
        assertEquals(ButtonFace.Text("Pause"), ownFace("lynx", PadButton.Start))
        assertEquals(ButtonFace.Text("Reset"), ownFace("atari2600", PadButton.Start))
        assertEquals(null, ownFace("gba", PadButton.Start))
        assertEquals(null, ownFace("lynx", PadButton.Select))
    }

    @Test
    fun `arcade pads number the six face buttons and name Select Coin`() {
        for (padId in listOf("arcade", "arcade_vertical")) {
            val labels = listOf(PadButton.B, PadButton.A, PadButton.Y, PadButton.X, PadButton.L, PadButton.R)
            assertEquals(
                padId,
                listOf("1", "2", "3", "4", "5", "6").map { ButtonFace.Text(it) },
                labels.map { buttonFace(padId, it) },
            )
            assertEquals(padId, ButtonFace.Text("Coin"), buttonFace(padId, PadButton.Select))
            assertEquals(padId, ButtonFace.Text("Start"), buttonFace(padId, PadButton.Start))
        }
        assertEquals(listOf(ButtonFace.Text("1")), buttonFaces("arcade", PadButton.B))
    }

    @Test
    fun `the playstation draws its face buttons and writes its shoulder buttons`() {
        assertEquals(ButtonFace.Symbol(PlayStationSymbol.Cross), buttonFace("psx", PadButton.B))
        assertEquals(ButtonFace.Symbol(PlayStationSymbol.Circle), buttonFace("psx", PadButton.A))
        assertEquals(ButtonFace.Symbol(PlayStationSymbol.Square), buttonFace("psx", PadButton.Y))
        assertEquals(ButtonFace.Symbol(PlayStationSymbol.Triangle), buttonFace("psx", PadButton.X))
        assertEquals(ButtonFace.Text("L1"), buttonFace("psx", PadButton.L))
        assertEquals(ButtonFace.Text("R1"), buttonFace("psx", PadButton.R))
        assertEquals(ButtonFace.Text("L2"), buttonFace("psx", PadButton.L2))
        assertEquals(ButtonFace.Text("R2"), buttonFace("psx", PadButton.R2))
    }

    @Test
    fun `the pc engine cd shows the pc engine labels`() {
        for (button in listOf(PadButton.A, PadButton.B, PadButton.Start, PadButton.Select)) {
            assertEquals(button.name, buttonFace("pce", button), buttonFace("pcecd", button))
        }
        assertEquals(ButtonFace.Text("Run"), buttonFace("pcecd", PadButton.Start))
    }

    @Test
    fun `the sega cd shows the mega drive labels`() {
        assertEquals(ButtonFace.Text("A"), buttonFace("segacd", PadButton.Y))
        assertEquals(ButtonFace.Text("B"), buttonFace("segacd", PadButton.B))
        assertEquals(ButtonFace.Text("C"), buttonFace("segacd", PadButton.A))
    }

    @Test
    fun `the nintendo 64 shows A, B, Z and the C arms`() {
        assertEquals(ButtonFace.Text("A"), buttonFace("n64", PadButton.B))
        assertEquals(ButtonFace.Text("B"), buttonFace("n64", PadButton.Y))
        assertEquals(ButtonFace.Text("Z"), buttonFace("n64", PadButton.L2))
        for (arm in listOf(
            PadButton.RightStickUp,
            PadButton.RightStickDown,
            PadButton.RightStickLeft,
            PadButton.RightStickRight,
        )) {
            assertEquals(ButtonFace.Text("C"), buttonFace("n64", arm))
        }
    }

    @Test
    fun `the dreamcast shows its own letters at the places its core reads them`() {
        val expected =
            mapOf(
                PadButton.B to ButtonFace.Text("A"),
                PadButton.A to ButtonFace.Text("B"),
                PadButton.Y to ButtonFace.Text("X"),
                PadButton.X to ButtonFace.Text("Y"),
                PadButton.L2 to ButtonFace.Text("L"),
                PadButton.R2 to ButtonFace.Text("R"),
            )
        assertEquals(expected, expected.keys.associateWith { buttonFace("dreamcast", it) })
    }

    @Test
    fun `the gamecube shows L and R on the triggers and Z on the RetroPad R`() {
        assertEquals(ButtonFace.Text("L"), buttonFace("gamecube", PadButton.L2))
        assertEquals(ButtonFace.Text("R"), buttonFace("gamecube", PadButton.R2))
        assertEquals(ButtonFace.Text("Z"), buttonFace("gamecube", PadButton.R))
        for (button in listOf(PadButton.A, PadButton.B, PadButton.X, PadButton.Y, PadButton.Start)) {
            assertEquals(ButtonFace.Text(button.name), buttonFace("gamecube", button))
        }
    }

    @Test
    fun `the 3DS shows ZL and ZR on the triggers and the RetroPad name on its other buttons`() {
        assertEquals(ButtonFace.Text("ZL"), buttonFace("3ds", PadButton.L2))
        assertEquals(ButtonFace.Text("ZR"), buttonFace("3ds", PadButton.R2))
        for (button in listOf(PadButton.A, PadButton.B, PadButton.X, PadButton.Y, PadButton.L, PadButton.R)) {
            assertEquals(ButtonFace.Text(button.name), buttonFace("3ds", button))
        }
    }

    @Test
    fun `the PlayStation 2 shows the labels of the PlayStation`() {
        for (button in PadButton.entries) {
            assertEquals(button.name, buttonFace("psx", button), buttonFace("ps2", button))
        }
        assertEquals(ButtonFace.Symbol(PlayStationSymbol.Cross), buttonFace("ps2", PadButton.B))
        assertEquals(ButtonFace.Text("R2"), buttonFace("ps2", PadButton.R2))
    }

    @Test
    fun `the psp draws the playstation symbols and writes plain L and R`() {
        assertEquals(ButtonFace.Symbol(PlayStationSymbol.Cross), buttonFace("psp", PadButton.B))
        assertEquals(ButtonFace.Symbol(PlayStationSymbol.Circle), buttonFace("psp", PadButton.A))
        assertEquals(ButtonFace.Symbol(PlayStationSymbol.Square), buttonFace("psp", PadButton.Y))
        assertEquals(ButtonFace.Symbol(PlayStationSymbol.Triangle), buttonFace("psp", PadButton.X))
        assertEquals(ButtonFace.Text("L"), buttonFace("psp", PadButton.L))
        assertEquals(ButtonFace.Text("R"), buttonFace("psp", PadButton.R))
    }

    @Test
    fun `the three playstation pads draw cross, circle, square and triangle on B, A, Y and X`() {
        for (system in listOf("psx", "ps2", "psp")) {
            val symbols =
                listOf(PadButton.B, PadButton.A, PadButton.Y, PadButton.X).map { ownFace(system, it) }
            assertEquals(
                system,
                listOf(
                    PlayStationSymbol.Cross,
                    PlayStationSymbol.Circle,
                    PlayStationSymbol.Square,
                    PlayStationSymbol.Triangle,
                ).map { ButtonFace.Symbol(it) },
                symbols,
            )
        }
    }

    @Test
    fun `no other console draws a symbol, the nintendo 3ds included`() {
        val pads = KNOWN_PADS - setOf("psx", "ps2", "psp") + DsLayout.entries.map { dsPadId("3ds", it) } + "unknown"
        for (padId in pads) {
            for (button in PadButton.entries) {
                assertTrue("$padId $button", buttonFace(padId, button) is ButtonFace.Text)
            }
        }
    }

    @Test
    fun `a button of a playstation pad other than the four face buttons stays text`() {
        for (system in listOf("psx", "ps2", "psp")) {
            for (button in PadButton.entries - setOf(PadButton.B, PadButton.A, PadButton.Y, PadButton.X)) {
                assertTrue("$system $button", buttonFace(system, button) is ButtonFace.Text)
            }
        }
    }

    @Test
    fun `a playstation symbol is a symbol for the gamepad screen too`() {
        assertEquals(listOf(ButtonFace.Symbol(PlayStationSymbol.Cross)), buttonFaces("psx", PadButton.B))
        assertEquals(listOf(ButtonFace.Text("L1")), buttonFaces("psx", PadButton.L))
    }

    @Test
    fun `every pad with symbols is known and draws them on its own buttons`() {
        for ((system, symbols) in PLAYSTATION_SYMBOLS_BY_SYSTEM) {
            assertTrue("$system is not a known pad", system in KNOWN_PADS)
            for (button in symbols.keys) {
                assertTrue("$system has no $button button", padOf(system).orEmpty().any { button in it.buttons })
            }
        }
    }

    @Test
    fun `only a symbol face has a symbol`() {
        assertNull(ButtonFace.Text("A").symbolOrNull)
        assertEquals(PlayStationSymbol.Circle, ButtonFace.Symbol(PlayStationSymbol.Circle).symbolOrNull)
    }

    @Test
    fun `the six Mega Drive buttons are labelled A B C on the bottom row and X Y Z above`() {
        for (system in listOf("md", "segacd")) {
            val labels =
                mapOf(
                    TouchControl.Y to "A",
                    TouchControl.B to "B",
                    TouchControl.A to "C",
                    TouchControl.RoundL to "X",
                    TouchControl.X to "Y",
                    TouchControl.RoundR to "Z",
                )
            for ((control, label) in labels) {
                assertEquals("$system $control", ButtonFace.Text(label), ownFaceOf(control, system))
            }
        }
    }

    @Test
    fun `the round arcade buttons are spoken as 5 and 6`() {
        for (padId in listOf("arcade", "arcade_vertical")) {
            assertEquals(ButtonFace.Text("5"), ownFaceOf(TouchControl.RoundL, padId))
            assertEquals(ButtonFace.Text("6"), ownFaceOf(TouchControl.RoundR, padId))
        }
    }

    @Test
    fun `the gamepad screen names the Mega Drive shoulder buttons X and Z and the X button Y`() {
        assertEquals(listOf(ButtonFace.Text("X")), buttonFaces("md", PadButton.L))
        assertEquals(listOf(ButtonFace.Text("Y")), buttonFaces("md", PadButton.X))
        assertEquals(listOf(ButtonFace.Text("Z")), buttonFaces("segacd", PadButton.R))
    }
}
