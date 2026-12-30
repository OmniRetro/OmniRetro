package dev.neolao.omniretro.touch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private val PLACEMENT = splitScreen(ContentSize(360f, 800f), Insets(0f, 0f, 0f, 0f), TouchLayout.GBA, "gba")

private fun pressed(vararg pointers: Point): Set<PadButton> = pressedButtons(PLACEMENT, pointers.toList())

// The D-pad is a circle of radius 72 centred on (88, 644).
private fun dpadAt(
    degrees: Double,
    distance: Double,
): Point {
    val radians = Math.toRadians(degrees)
    return Point((88 + distance * Math.cos(radians)).toFloat(), (644 - distance * Math.sin(radians)).toFloat())
}

class TouchHitsTest {
    @Test
    fun `a finger on the D-pad presses the direction of its angle`() {
        assertEquals(setOf(PadButton.Right), pressed(dpadAt(0.0, 50.0)))
        assertEquals(setOf(PadButton.Up), pressed(dpadAt(90.0, 50.0)))
        assertEquals(setOf(PadButton.Left), pressed(dpadAt(180.0, 50.0)))
        assertEquals(setOf(PadButton.Down), pressed(dpadAt(270.0, 50.0)))
    }

    @Test
    fun `a finger on a D-pad diagonal presses two directions`() {
        assertEquals(setOf(PadButton.Up, PadButton.Right), pressed(dpadAt(45.0, 50.0)))
        assertEquals(setOf(PadButton.Up, PadButton.Left), pressed(dpadAt(135.0, 50.0)))
        assertEquals(setOf(PadButton.Down, PadButton.Left), pressed(dpadAt(225.0, 50.0)))
        assertEquals(setOf(PadButton.Down, PadButton.Right), pressed(dpadAt(315.0, 50.0)))
    }

    @Test
    fun `D-pad sector borders sit at 22 5 degrees from each axis`() {
        assertEquals(setOf(PadButton.Right), pressed(dpadAt(20.0, 50.0)))
        assertEquals(setOf(PadButton.Up, PadButton.Right), pressed(dpadAt(25.0, 50.0)))
    }

    @Test
    fun `the D-pad centre dead zone presses nothing`() {
        assertEquals(emptySet<PadButton>(), pressed(Point(98f, 644f)))
        assertEquals(setOf(PadButton.Right), pressed(Point(88f + 16f, 644f)))
    }

    @Test
    fun `a finger just outside the D-pad circle presses no direction`() {
        assertEquals(emptySet<PadButton>(), pressed(dpadAt(0.0, 74.0)))
    }

    @Test
    fun `a finger on A or B presses that button`() {
        assertEquals(setOf(PadButton.A), pressed(Point(312f, 624f)))
        assertEquals(setOf(PadButton.B), pressed(Point(240f, 656f)))
    }

    @Test
    fun `the gap between A and B presses both`() {
        // A is at (312, 624), B at (240, 656): the spot is 20 around the middle (276, 640), off both circles.
        assertEquals(setOf(PadButton.A, PadButton.B), pressed(Point(276f, 640f)))
        assertEquals(setOf(PadButton.A, PadButton.B), pressed(Point(280.9f, 651f)))
    }

    @Test
    fun `a finger beyond the A and B gap presses nothing`() {
        assertEquals(emptySet<PadButton>(), pressed(Point(284.9f, 660.1f)))
    }

    @Test
    fun `shoulder hit areas are at least 48 tall`() {
        // L and R are 44 tall, from 520 to 564; the 48 tall hit area goes from 518 to 566.
        assertEquals(setOf(PadButton.L), pressed(Point(60f, 542f)))
        assertEquals(setOf(PadButton.L), pressed(Point(60f, 518.5f)))
        assertEquals(setOf(PadButton.R), pressed(Point(300f, 565.5f)))
    }

    @Test
    fun `start and select hit areas are at least 48 tall`() {
        // The pills are 32 tall, from 730 to 762; the hit area goes from 722 to 770.
        assertEquals(setOf(PadButton.Start), pressed(Point(248f, 769f)))
        assertEquals(setOf(PadButton.Start), pressed(Point(248f, 723f)))
        assertEquals(setOf(PadButton.Select), pressed(Point(112f, 769f)))
    }

    @Test
    fun `several fingers press the union of their buttons`() {
        val buttons = pressed(dpadAt(0.0, 50.0), Point(312f, 624f), Point(60f, 542f))

        assertEquals(setOf(PadButton.Right, PadButton.A, PadButton.L), buttons)
    }

    @Test
    fun `fingers outside every control or no finger press nothing`() {
        assertEquals(emptySet<PadButton>(), pressed(Point(100f, 100f), Point(180f, 500f)))
        assertEquals(emptySet<PadButton>(), pressed())
    }

    @Test
    fun `the control under a finger is the last one drawn`() {
        val area = touchArea(ContentSize(360f, 800f), Insets(0f, 0f, 0f, 0f))
        val base = customLayoutOf(PLACEMENT, area)
        val overlapping =
            CustomLayout(
                base.spots +
                    (TouchControl.A to ControlSpot(0.5f, 0.5f, 1f)) +
                    (TouchControl.B to ControlSpot(0.6f, 0.5f, 1f)),
            ).applyTo(PLACEMENT, area)

        assertEquals(TouchControl.A, controlAt(overlapping, Point(160f, 400f)))
        assertEquals(TouchControl.B, controlAt(overlapping, Point(200f, 400f)))
        assertEquals(TouchControl.B, controlAt(overlapping, Point(240f, 400f)))
        assertNull(controlAt(overlapping, Point(180f, 300f)))
    }

    @Test
    fun `a small control is found within its 48 dp hit area`() {
        // Start is 32 dp tall and its 48 dp hit area reaches 8 dp above its top edge: 7 dp above still hits.
        val start = PLACEMENT.controls.getValue(TouchControl.Start).bounds

        assertEquals(TouchControl.Start, controlAt(PLACEMENT, Point(start.center.x, start.top - 7f)))
    }

    @Test
    fun `a finger on A inside the A and B spot presses only A`() {
        val point = Point(288.8f, 634.3f)
        val controls = PLACEMENT.controls

        assertTrue(controls.getValue(TouchControl.A).contains(point))
        assertTrue(PLACEMENT.abSpot!!.contains(point))
        assertEquals(setOf(PadButton.A), pressed(point))
    }

    @Test
    fun `a finger on B inside the A and B spot presses only B`() {
        val point = Point(263.2f, 645.7f)
        val controls = PLACEMENT.controls

        assertTrue(controls.getValue(TouchControl.B).contains(point))
        assertTrue(PLACEMENT.abSpot!!.contains(point))
        assertEquals(setOf(PadButton.B), pressed(point))
    }
}
