package dev.neolao.omniretro.gamepad

import dev.neolao.omniretro.touch.PadButton
import org.junit.Assert.assertEquals
import org.junit.Test

private val A = Role.Game(PadButton.A)
private val B = Role.Game(PadButton.B)

private val DEFAULT =
    PadMapping(linkedMapOf(A to 96, B to 97, Role.Pause to 4, Role.FastForward to 105, Role.Rewind to null))

private const val HEAD = "pad-mappings-v2\n"
private const val HEAD_V1 = "pad-mappings-v1\n"

class PadMappingCodecTest {
    @Test
    fun `a table round-trips`() {
        val edited =
            PadMapping(
                linkedMapOf(
                    A to 97,
                    B to 96,
                    Role.Pause to 110,
                    Role.FastForward to null,
                    Role.Rewind to 105,
                ),
            )
        val back = decodeMappings(encodeMappings(mapOf("Pad" to edited))) { DEFAULT }
        assertEquals(mapOf("Pad" to edited), back)
    }

    @Test
    fun `a WonderSwan table with the R2 role is written with its button name and read back`() {
        val wonderSwan = PadMapping(linkedMapOf(Role.Game(PadButton.R2) to 105, Role.Game(PadButton.A) to 96))
        val text = encodeMappings(mapOf("Pad" to wonderSwan))

        assertEquals(HEAD + "Pad\tR2=105\tA=96", text)
        assertEquals(mapOf("Pad" to wonderSwan), decodeMappings(text) { wonderSwan })
    }

    @Test
    fun `pad names with separators, equals signs and newlines round-trip`() {
        val names = listOf("A\tB", "x=y", "line\nbreak", "100% 8BitDo & co", "")
        val tables = names.associateWith { DEFAULT }
        assertEquals(tables, decodeMappings(encodeMappings(tables)) { DEFAULT })
    }

    @Test
    fun `no text and another version read as empty`() {
        assertEquals(emptyMap<String, PadMapping>(), decodeMappings(null) { DEFAULT })
        assertEquals(emptyMap<String, PadMapping>(), decodeMappings("") { DEFAULT })
        assertEquals(emptyMap<String, PadMapping>(), decodeMappings("pad-mappings-v9\nP\tA=96") { DEFAULT })
        assertEquals(emptyMap<String, PadMapping>(), decodeMappings("garbage") { DEFAULT })
    }

    @Test
    fun `two roles on one input keep the first and give the other its default`() {
        val text = HEAD + "P\tA=110\tB=110\tPause=4\tFastForward=105\tRewind=none"
        val table = decodeMappings(text) { DEFAULT }["P"]!!
        assertEquals(110, table.inputs[A])
        assertEquals(97, table.inputs[B])
    }

    @Test
    fun `a default that still clashes after the repair gives the whole default`() {
        val text = HEAD + "P\tA=97\tB=garbage\tPause=4\tFastForward=105\tRewind=none"
        assertEquals(DEFAULT, decodeMappings(text) { DEFAULT }["P"])
    }

    @Test
    fun `Pause with no input falls back to Back`() {
        val text = HEAD + "P\tA=96\tB=97\tPause=none\tFastForward=105\tRewind=none"
        assertEquals(4, decodeMappings(text) { DEFAULT }["P"]!!.inputs[Role.Pause])
    }

    @Test
    fun `a missing game button falls back to its default and an unknown role is ignored`() {
        val text = HEAD + "P\tA=110\tZ=111\tPause=4\tFastForward=none\tRewind=none"
        val table = decodeMappings(text) { DEFAULT }["P"]!!
        assertEquals(110, table.inputs[A])
        assertEquals(97, table.inputs[B])
        assertEquals(null, table.inputs[Role.FastForward])
        assertEquals(DEFAULT.inputs.keys, table.inputs.keys)
    }

    @Test
    fun `a game button with no input falls back to its default`() {
        val text = HEAD + "P\tA=none\tB=97\tPause=4\tFastForward=105\tRewind=none"
        assertEquals(96, decodeMappings(text) { DEFAULT }["P"]!!.inputs[A])
    }

    @Test
    fun `a pause chord round-trips`() {
        val edited = PadMapping(DEFAULT.inputs, 103 to 102)
        val back = decodeMappings(encodeMappings(mapOf("Pad" to edited))) { CHORD_DEFAULT }
        assertEquals(mapOf("Pad" to edited), back)
    }

    @Test
    fun `a table without a chord gets the default chord`() {
        val back = decodeMappings(HEAD + "Pad\tA=97\tB=96\tPause=4\tFastForward=105\tRewind=none") { CHORD_DEFAULT }
        assertEquals(109 to 108, back.getValue("Pad").pauseChord)
    }

    @Test
    fun `a broken chord gets the default chord`() {
        for (broken in listOf("x+y", "102", "102+102", "102+", "none")) {
            val text = HEAD + "Pad\tA=96\tB=97\tPause=4\tFastForward=105\tRewind=none\tPauseChord=$broken"
            assertEquals(broken, 109 to 108, decodeMappings(text) { CHORD_DEFAULT }.getValue("Pad").pauseChord)
        }
    }

    @Test
    fun `the chord is written as two key codes joined by a plus`() {
        val text = encodeMappings(mapOf("Pad" to PadMapping(linkedMapOf(A to 96), 103 to 102)))
        assertEquals(HEAD + "Pad\tA=96\tPauseChord=103+102", text)
    }

    @Test
    fun `a chord written in the other order is read as the default order`() {
        val text = HEAD + "Pad\tA=96\tB=97\tPause=4\tFastForward=105\tRewind=none\tPauseChord=108+109"
        assertEquals(109 to 108, decodeMappings(text) { CHORD_DEFAULT }.getValue("Pad").pauseChord)
    }

    @Test
    fun `a shortcut on a chord key is cleared and every other role kept`() {
        val text = HEAD + "Pad\tA=96\tB=95\tPause=4\tFastForward=109\tRewind=none\tPauseChord=109+108"
        val expected =
            PadMapping(
                linkedMapOf(
                    A to 96,
                    B to 95,
                    Role.Pause to 4,
                    Role.FastForward to null,
                    Role.Rewind to null,
                ),
                109 to 108,
            )
        assertEquals(expected, decodeMappings(text) { CHORD_DEFAULT }.getValue("Pad"))
    }

    @Test
    fun `a legacy table without a chord gets the default chord, clearing the shortcut on its keys`() {
        val text = HEAD + "Pad\tA=96\tB=95\tPause=4\tFastForward=109\tRewind=none"
        val expected =
            PadMapping(
                linkedMapOf(
                    A to 96,
                    B to 95,
                    Role.Pause to 4,
                    Role.FastForward to null,
                    Role.Rewind to null,
                ),
                109 to 108,
            )
        assertEquals(expected, decodeMappings(text) { CHORD_DEFAULT }.getValue("Pad"))
    }

    @Test
    fun `Pause on a chord key is kept`() {
        val text = HEAD + "Pad\tA=96\tB=97\tPause=109\tFastForward=105\tRewind=none"
        assertEquals(109, decodeMappings(text) { CHORD_DEFAULT }.getValue("Pad").inputs[Role.Pause])
    }

    private val bridge = Role.Game(PadButton.L)
    private val shoulderR = Role.Game(PadButton.R)
    private val x = Role.Game(PadButton.X)

    /** The Mega Drive mapping once it has the roles L, R and X: their default keys are L1 (102), R1 (103) and X (99). */
    private val sixButtons =
        PadMapping(
            linkedMapOf(
                A to 96,
                B to 97,
                bridge to 102,
                shoulderR to 103,
                x to 99,
                Role.Pause to 4,
                Role.FastForward to null,
                Role.Rewind to null,
            ),
        )

    @Test
    fun `a mapping saved before the new roles keeps the player's keys and gives the new roles their keys`() {
        val text = HEAD + "P\tA=97\tB=96\tPause=4\tFastForward=none\tRewind=none"
        val table = decodeMappings(text) { sixButtons }.getValue("P")
        assertEquals(97, table.inputs[A])
        assertEquals(96, table.inputs[B])
        assertEquals(102, table.inputs[bridge])
        assertEquals(103, table.inputs[shoulderR])
        assertEquals(99, table.inputs[x])
    }

    @Test
    fun `a shortcut saved on the key of a new role gives way and the other roles are kept`() {
        val text = HEAD + "P\tA=97\tB=96\tPause=4\tFastForward=103\tRewind=102"
        val table = decodeMappings(text) { sixButtons }.getValue("P")
        assertEquals(null, table.inputs[Role.FastForward])
        assertEquals(null, table.inputs[Role.Rewind])
        assertEquals(103, table.inputs[shoulderR])
        assertEquals(102, table.inputs[bridge])
        assertEquals(97, table.inputs[A])
        assertEquals(96, table.inputs[B])
    }

    @Test
    fun `a game button saved on the key of a new role stays and the new role takes a free default key`() {
        val text = HEAD + "P\tA=102\tB=96\tPause=4\tFastForward=none\tRewind=none"
        val table = decodeMappings(text) { sixButtons }.getValue("P")
        assertEquals(102, table.inputs[A])
        assertEquals(96, table.inputs[B])
        assertEquals(97, table.inputs[bridge])
        assertEquals(103, table.inputs[shoulderR])
        assertEquals(99, table.inputs[x])
    }

    @Test
    fun `Pause saved on the key of a new role stays and the new role takes a free default key`() {
        val text = HEAD + "P\tA=100\tB=97\tPause=103\tFastForward=none\tRewind=none"
        val table = decodeMappings(text) { sixButtons }.getValue("P")
        assertEquals(103, table.inputs[Role.Pause])
        assertEquals(100, table.inputs[A])
        assertEquals(102, table.inputs[bridge])
        assertEquals(99, table.inputs[x])
        assertEquals(96, table.inputs[shoulderR])
    }

    @Test
    fun `Pause on the key of a new role leaves its own default key when every other one is taken`() {
        val text = HEAD + "P\tA=96\tB=97\tPause=99\tFastForward=103\tRewind=none"
        val table = decodeMappings(text) { sixButtons }.getValue("P")
        assertEquals(99, table.inputs[Role.Pause])
        assertEquals(96, table.inputs[A])
        assertEquals(97, table.inputs[B])
        assertEquals(102, table.inputs[bridge])
        assertEquals(103, table.inputs[shoulderR])
        assertEquals(4, table.inputs[x])
        assertEquals(null, table.inputs[Role.FastForward])
    }

    @Test
    fun `a shortcut on the last free default key gives way to a new role`() {
        val text = HEAD + "P\tA=96\tB=97\tPause=99\tFastForward=4\tRewind=110"
        val table = decodeMappings(text) { sixButtons }.getValue("P")
        assertEquals(99, table.inputs[Role.Pause])
        assertEquals(4, table.inputs[x])
        assertEquals(null, table.inputs[Role.FastForward])
        assertEquals(110, table.inputs[Role.Rewind])
    }

    @Test
    fun `each pad is repaired against its own default`() {
        val other = PadMapping(DEFAULT.inputs + (Role.Pause to 110))
        val text = encodeMappings(mapOf("One" to DEFAULT, "Two" to DEFAULT)).replace("Pause=4", "Pause=broken")
        val tables =
            decodeMappings(text) { name ->
                if (name == "Two") {
                    other
                } else {
                    DEFAULT
                }
            }
        assertEquals(4, tables.getValue("One").inputs[Role.Pause])
        assertEquals(110, tables.getValue("Two").inputs[Role.Pause])
    }

    @Test
    fun `a general table keeps a shortcut on the key of a game button`() {
        val general = generalMapping(fastForward = 105, rewind = 104, dsScreen = 104)
        val edited = general.copy(inputs = general.inputs + (A to 110))
        assertEquals(mapOf("Pad" to edited), decodeMappings(encodeMappings(mapOf("Pad" to edited))) { general })
    }

    @Test
    fun `a version 1 table, whose A played B and X played Y, keeps what each key plays`() {
        val default = defaultMapping("snes", generalMapping(105, 104, null), false, true, false)
        val text = HEAD_V1 + "P\tA=110\tB=97\tX=99\tY=111\tL=102\tR=103\tPause=4"
        val table = decodeMappings(text) { default }.getValue("P")
        assertEquals(110, table.inputs[B])
        assertEquals(97, table.inputs[A])
        assertEquals(99, table.inputs[Role.Game(PadButton.Y)])
        assertEquals(111, table.inputs[Role.Game(PadButton.X)])
        assertEquals(102, table.inputs[Role.Game(PadButton.L)])
    }

    @Test
    fun `a version 1 table never moved reads as the default`() {
        val default = defaultMapping("gba", generalMapping(105, 104, null), false, true, false)
        val text = HEAD_V1 + "P\tA=96\tB=97\tL=102\tR=103\tStart=108\tSelect=109\tPause=4\tFastForward=105\tRewind=none"
        assertEquals(default, decodeMappings(text) { default }["P"])
    }
}

private val CHORD_DEFAULT = PadMapping(DEFAULT.inputs, 109 to 108)
