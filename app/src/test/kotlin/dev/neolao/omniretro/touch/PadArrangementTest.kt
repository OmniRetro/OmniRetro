package dev.neolao.omniretro.touch

import dev.neolao.omniretro.display.DsLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

private val NO_INSETS = Insets(0f, 0f, 0f, 0f)
private val FOUR_THREE = TouchLayout(4f / 3f)
private const val SAME = 0.6f

/** Every size the default arrangements must work on, portrait then landscape. */
private val SIZES =
    listOf(
        ContentSize(320f, 568f),
        ContentSize(360f, 640f),
        ContentSize(412f, 915f),
        ContentSize(600f, 960f),
        ContentSize(568f, 320f),
        ContentSize(640f, 360f),
        ContentSize(915f, 412f),
        ContentSize(960f, 600f),
    )

private val Shape.x get() = center.x
private val Shape.y get() = center.y
private val Shape.radius get() = bounds.width / 2

private operator fun TouchPlacement.get(control: TouchControl): Shape = controls.getValue(control)

/** Runs [check] on the placement of [padId] at every size, telling which one failed. */
private fun onEverySize(
    padId: String,
    check: (TouchPlacement, ContentSize) -> Unit,
) {
    for (content in SIZES) {
        val placement = splitScreen(content, NO_INSETS, FOUR_THREE, padId)
        try {
            check(placement, content)
        } catch (failure: AssertionError) {
            throw AssertionError("$padId at ${content.width}x${content.height}: ${failure.message}", failure)
        }
    }
}

private fun assertLevel(
    first: Shape,
    second: Shape,
) = assertEquals(first.y, second.y, SAME)

private fun assertSameColumn(
    first: Shape,
    second: Shape,
) = assertEquals(first.x, second.x, SAME)

private fun assertAbove(
    higher: Shape,
    lower: Shape,
) = assertTrue("${higher.y} is not above ${lower.y}", higher.y < lower.y - SAME)

private fun assertLeftOf(
    left: Shape,
    right: Shape,
) = assertTrue("${left.x} is not left of ${right.x}", left.x < right.x - SAME)

/** [upper] over [lower] at the edge of the screen; side by side, [upper] at the edge, on the 320 dp high landscape. */
private fun assertShoulderRows(
    content: ContentSize,
    upper: Shape,
    lower: Shape,
) {
    if (content != ContentSize(568f, 320f)) {
        assertAbove(upper, lower)
        assertSameColumn(upper, lower)
        return
    }
    assertLevel(upper, lower)
    val middle = content.width / 2
    assertTrue(abs(upper.x - middle) > abs(lower.x - middle))
}

private fun placedBy(arrangement: Arrangement): List<TouchControl.Default> =
    (arrangement.left + arrangement.right).map { it.control } +
        arrangement.shoulders.flatMap { listOfNotNull(it.left, it.right) }

private val DS_PAD_IDS = DsLayout.entries.map { dsPadId("nds", it) }
private val THREE_DS_PAD_IDS = DsLayout.entries.map { dsPadId("3ds", it) }

class PadArrangementTest {
    @Test
    fun `the arrangement table and the pad table have the same controls for every pad`() {
        for (padId in ALL_PAD_IDS) {
            val arranged = arrangementOf(padId)
            assertNotNull(padId, arranged)
            val pills = listOf(TouchControl.Start, TouchControl.Select).filter { it in padOf(padId)!! }
            assertEquals(padId, padOf(padId)!!.toSet(), (placedBy(arranged!!) + pills).toSet())
        }
    }

    @Test
    fun `an id with no pad has no arrangement and no control`() {
        assertNull(arrangementOf("nothing"))
        val placement = splitScreen(ContentSize(360f, 640f), NO_INSETS, FOUR_THREE, "nothing")
        assertTrue(placement.controls.isEmpty())
    }

    @Test
    fun `NES like pads have A and B level, B on the left, right of the D-pad`() {
        for (padId in listOf("nes", "pce", "pcecd", "sms", "atari7800", "lynx")) {
            onEverySize(padId) { placement, content ->
                assertLevel(placement[TouchControl.A], placement[TouchControl.B])
                assertLeftOf(placement[TouchControl.B], placement[TouchControl.A])
                assertTrue(placement[TouchControl.Dpad].x < content.width / 2)
                assertTrue(placement[TouchControl.B].x > content.width / 2)
            }
        }
    }

    @Test
    fun `Game Boy like pads have A above and right of B`() {
        for (padId in listOf("gb", "gbc", "gba", "gg", "ngp", "ngc", "ws", "wsc")) {
            onEverySize(padId) { placement, _ ->
                assertAbove(placement[TouchControl.A], placement[TouchControl.B])
                assertLeftOf(placement[TouchControl.B], placement[TouchControl.A])
            }
        }
    }

    @Test
    fun `the diamond pads have X on top, Y left, A right and B at the bottom`() {
        val diamonds = listOf("snes", "psx", "ps2", "psp", "dreamcast") + DS_PAD_IDS + THREE_DS_PAD_IDS
        for (padId in diamonds) {
            onEverySize(padId) { placement, _ ->
                assertAbove(placement[TouchControl.X], placement[TouchControl.A])
                assertLevel(placement[TouchControl.Y], placement[TouchControl.A])
                assertAbove(placement[TouchControl.A], placement[TouchControl.B])
                assertSameColumn(placement[TouchControl.X], placement[TouchControl.B])
                assertLeftOf(placement[TouchControl.Y], placement[TouchControl.X])
                assertLeftOf(placement[TouchControl.X], placement[TouchControl.A])
            }
        }
    }

    @Test
    fun `the PlayStation D-pad is above the left stick and the right stick below the diamond and nearer the middle`() {
        for (padId in listOf("psx", "ps2")) {
            onEverySize(padId) { placement, content ->
                assertAbove(placement[TouchControl.Dpad], placement[TouchControl.LeftStick])
                assertTrue(placement[TouchControl.Dpad].x < content.width / 2)
                assertTrue(placement[TouchControl.LeftStick].x < content.width / 2)
                assertAbove(placement[TouchControl.B], placement[TouchControl.RightStick])
                val middle = content.width / 2
                val stick = abs(placement[TouchControl.RightStick].x - middle)
                assertTrue(stick < abs(placement[TouchControl.A].x - middle))
            }
        }
    }

    @Test
    fun `the PlayStation D-pad is larger than its sticks and the PSP D-pad larger than its stick`() {
        onEverySize("psx") { placement, _ ->
            assertTrue(placement[TouchControl.Dpad].radius > placement[TouchControl.LeftStick].radius)
        }
        onEverySize("psp") { placement, _ ->
            assertAbove(placement[TouchControl.Dpad], placement[TouchControl.LeftStick])
            assertTrue(placement[TouchControl.Dpad].radius > placement[TouchControl.LeftStick].radius)
        }
    }

    @Test
    fun `the 3DS has the circle pad above the D-pad and the C-stick above and nearer the middle than the buttons`() {
        for (padId in THREE_DS_PAD_IDS + "3ds") {
            onEverySize(padId) { placement, content ->
                assertAbove(placement[TouchControl.LeftStick], placement[TouchControl.Dpad])
                assertAbove(placement[TouchControl.RightStick], placement[TouchControl.A])
                val middle = content.width / 2
                assertTrue(
                    abs(placement[TouchControl.RightStick].x - middle) < abs(placement[TouchControl.A].x - middle),
                )
                assertTrue(placement[TouchControl.RightStick].radius < placement[TouchControl.LeftStick].radius)
                assertShoulderRows(content, placement[TouchControl.L2], placement[TouchControl.L])
                assertShoulderRows(content, placement[TouchControl.R2], placement[TouchControl.R])
            }
        }
    }

    @Test
    fun `the Dreamcast and the GameCube have the stick above the D-pad`() {
        for (padId in listOf("dreamcast", "gamecube")) {
            onEverySize(padId) { placement, content ->
                assertAbove(placement[TouchControl.LeftStick], placement[TouchControl.Dpad])
                assertTrue(placement[TouchControl.LeftStick].x < content.width / 2)
            }
        }
    }

    @Test
    fun `the GameCube A is the largest button, B lower left of it, X right, Y above, the C stick below`() {
        onEverySize("gamecube") { placement, content ->
            val a = placement[TouchControl.A]
            assertTrue(a.radius > placement[TouchControl.B].radius)
            for (other in listOf(TouchControl.KidneyX, TouchControl.KidneyY)) {
                assertTrue(a.radius > placement[other].bounds.let { minOf(it.width, it.height) } / 2)
            }
            assertLeftOf(placement[TouchControl.B], a)
            assertAbove(a, placement[TouchControl.B])
            assertLeftOf(a, placement[TouchControl.KidneyX])
            assertAbove(placement[TouchControl.KidneyY], a)
            assertAbove(a, placement[TouchControl.RightStick])
            assertShoulderRows(content, placement[TouchControl.R2], placement[TouchControl.R])
        }
    }

    @Test
    fun `the Nintendo 64 has B upper left of A and the C cross upper right of both`() {
        // The pad's Y button is the console's B and the pad's B button its A.
        onEverySize("n64") { placement, content ->
            val a = placement[TouchControl.B]
            val b = placement[TouchControl.Y]
            assertLeftOf(b, a)
            assertAbove(b, a)
            assertAbove(placement[TouchControl.Cpad], b)
            assertLeftOf(b, placement[TouchControl.Cpad])
            assertAbove(placement[TouchControl.Dpad], placement[TouchControl.LeftStick])
            assertTrue(placement[TouchControl.Dpad].x < content.width / 2)
            assertShoulderRows(content, placement[TouchControl.L], placement[TouchControl.L2])
        }
    }

    @Test
    fun `the Mega Drive has X Y Z above A B C, each row from the left, in two sizes`() {
        for (padId in listOf("md", "segacd")) {
            onEverySize(padId) { placement, _ ->
                val top = listOf(TouchControl.RoundL, TouchControl.X, TouchControl.RoundR).map { placement[it] }
                val bottom = listOf(TouchControl.Y, TouchControl.B, TouchControl.A).map { placement[it] }
                assertTrue(top.maxOf { it.y } < bottom.minOf { it.y })
                assertLeftOf(top[0], top[1])
                assertLeftOf(top[1], top[2])
                assertLeftOf(bottom[0], bottom[1])
                assertLeftOf(bottom[1], bottom[2])
                assertEquals(bottom[2].x, top[2].x, 4f)
                assertTrue(top[0].radius < bottom[0].radius)
            }
        }
    }

    @Test
    fun `the arcade has 3 4 5 above 1 2 6, each row from the left`() {
        for (padId in listOf("arcade", "arcade_vertical")) {
            onEverySize(padId) { placement, _ ->
                val top = listOf(TouchControl.Y, TouchControl.X, TouchControl.RoundL).map { placement[it] }
                val bottom = listOf(TouchControl.B, TouchControl.A, TouchControl.RoundR).map { placement[it] }
                assertLevel(top[0], top[1])
                assertLevel(top[1], top[2])
                assertLevel(bottom[0], bottom[1])
                assertLevel(bottom[1], bottom[2])
                assertAbove(top[0], bottom[0])
                for (column in 0..2) {
                    assertSameColumn(top[column], bottom[column])
                }
                assertLeftOf(top[0], top[1])
                assertLeftOf(top[1], top[2])
            }
        }
    }

    @Test
    fun `the WonderSwan held horizontally has both crosses on the left, Y above X, and A and B on the right`() {
        for (padId in listOf("ws", "wsc")) {
            onEverySize(padId) { placement, content ->
                assertAbove(placement[TouchControl.Ypad], placement[TouchControl.Dpad])
                assertSameColumn(placement[TouchControl.Ypad], placement[TouchControl.Dpad])
                assertTrue(placement[TouchControl.Ypad].x < content.width / 2)
                assertTrue(placement[TouchControl.Dpad].x < content.width / 2)
                assertTrue(placement[TouchControl.B].x > content.width / 2)
                assertTrue(placement[TouchControl.A].x > content.width / 2)
            }
        }
    }

    @Test
    fun `the WonderSwan held vertically has the Y cross left, the X cross right and A and B above it`() {
        for (padId in listOf("ws_vertical", "wsc_vertical")) {
            onEverySize(padId) { placement, content ->
                assertTrue(placement[TouchControl.Dpad].x < content.width / 2)
                assertTrue(placement[TouchControl.Xpad].x > content.width / 2)
                assertLeftOf(placement[TouchControl.RoundL], placement[TouchControl.RoundR])
                assertAbove(placement[TouchControl.RoundL], placement[TouchControl.Xpad])
                assertAbove(placement[TouchControl.RoundR], placement[TouchControl.Xpad])
            }
        }
    }

    @Test
    fun `the Atari 2600 has the fire button on the right and the two difficulty switches on a row above`() {
        onEverySize("atari2600") { placement, content ->
            assertTrue(placement[TouchControl.B].x > content.width / 2)
            assertLevel(placement[TouchControl.L], placement[TouchControl.L2])
            assertLeftOf(placement[TouchControl.L], placement[TouchControl.L2])
            assertAbove(placement[TouchControl.L], placement[TouchControl.Dpad])
            assertAbove(placement[TouchControl.L2], placement[TouchControl.B])
        }
    }

    @Test
    fun `the Lynx options are shoulders in the top corners`() {
        onEverySize("lynx") { placement, content ->
            assertLevel(placement[TouchControl.L], placement[TouchControl.R])
            assertTrue(placement[TouchControl.L].x < content.width / 2)
            assertTrue(placement[TouchControl.R].x > content.width / 2)
            assertAbove(placement[TouchControl.L], placement[TouchControl.Dpad])
        }
    }

    @Test
    fun `shoulders are directly above the clusters in portrait and at the top edge in landscape`() {
        val padIds =
            listOf("gba", "snes", "psx", "n64", "gamecube", "psp", "dreamcast", "atari2600", "lynx", "3ds_stacked")
        for (padId in padIds) {
            val shoulders =
                padOf(padId)!!.filter {
                    it in
                        setOf(TouchControl.L, TouchControl.R, TouchControl.L2, TouchControl.R2)
                }
            onEverySize(padId) { placement, content ->
                val shoulderBottoms = shoulders.map { placement[it].bounds.bottom }
                val others = placement.controls.filterKeys { it !in shoulders && !it.isBottomRow() }
                if (content.width < content.height) {
                    val gap = others.values.minOf { it.bounds.top } - shoulderBottoms.max()
                    assertTrue("gap $gap", gap in 0f..9f)
                } else {
                    assertEquals(16f, shoulders.minOf { placement[it].bounds.top }, SAME)
                }
            }
        }
    }

    @Test
    fun `a pad shows its shoulder rows with L2 and R2 above L and R`() {
        onEverySize("psx") { placement, content ->
            assertShoulderRows(content, placement[TouchControl.L2], placement[TouchControl.L])
            assertShoulderRows(content, placement[TouchControl.R2], placement[TouchControl.R])
            assertLeftOf(placement[TouchControl.L], placement[TouchControl.R])
        }
    }
}

internal fun TouchControl.isBottomRow(): Boolean =
    this == TouchControl.Start ||
        this == TouchControl.Select ||
        (this is TouchControl.Action && action == TouchAction.Menu)
