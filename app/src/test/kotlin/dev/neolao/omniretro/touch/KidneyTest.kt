package dev.neolao.omniretro.touch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val DELTA = 0.01f
private val NO_INSETS = Insets(0f, 0f, 0f, 0f)
private val ORIGIN = Point(0f, 0f)

// At size 0.75 the band is 17 dp thick on each side of an arc of radius 42 dp, 38 degrees on each side of its middle.
// Worked out by hand: the arc's centre O is 37.5503 dp from the bounds centre, away from the bulge; the band's middle
// is 4.4517 dp past the bounds centre; the ends of the arc are at (O + 33.0965, +-25.8578).
private const val MIDDLE_SHIFT = 4.4517f
private const val ARC_CENTRE_SHIFT = 37.5503f
private const val END_ALONG = 33.0965f
private const val END_ACROSS = 25.8578f

private fun kidneyX() = TouchControl.KidneyX.shapeAround(ORIGIN, 0.75f)

private fun kidneyY() = TouchControl.KidneyY.shapeAround(ORIGIN, 0.75f)

private fun gameCube(content: ContentSize = ContentSize(412f, 915f)) =
    splitScreen(content, NO_INSETS, TouchLayout(4f / 3f), "gamecube")

class KidneyTest {
    @Test
    fun `the X band bulges right and the Y band bulges up`() {
        assertTrue(kidneyX() is Kidney)
        assertTrue(kidneyY() is Kidney)
        val x = kidneyX().bounds
        val y = kidneyY().bounds
        assertEquals(42.9035f, x.width, DELTA)
        assertEquals(85.7157f, x.height, DELTA)
        assertEquals(85.7157f, y.width, DELTA)
        assertEquals(42.9035f, y.height, DELTA)
    }

    @Test
    fun `the bounds are centred on the centre it was drawn around`() {
        val bounds = TouchControl.KidneyX.shapeAround(Point(100f, 200f), 0.75f).bounds
        assertEquals(100f, (bounds.left + bounds.right) / 2, DELTA)
        assertEquals(200f, (bounds.top + bounds.bottom) / 2, DELTA)
    }

    @Test
    fun `the band is touched at its middle and at both ends`() {
        val x = kidneyX()
        assertTrue(x.contains(Point(MIDDLE_SHIFT, 0f)))
        assertTrue(x.contains(Point(-ARC_CENTRE_SHIFT + END_ALONG, END_ACROSS)))
        assertTrue(x.contains(Point(-ARC_CENTRE_SHIFT + END_ALONG, -END_ACROSS)))
        val y = kidneyY()
        assertTrue(y.contains(Point(0f, -MIDDLE_SHIFT)))
        assertTrue(y.contains(Point(END_ACROSS, ARC_CENTRE_SHIFT - END_ALONG)))
        assertTrue(y.contains(Point(-END_ACROSS, ARC_CENTRE_SHIFT - END_ALONG)))
    }

    @Test
    fun `the label of a band goes at its middle`() {
        val x = kidneyX() as Kidney
        assertEquals(MIDDLE_SHIFT, x.bandMiddle.x, DELTA)
        assertEquals(0f, x.bandMiddle.y, DELTA)
        val y = kidneyY() as Kidney
        assertEquals(0f, y.bandMiddle.x, DELTA)
        assertEquals(-MIDDLE_SHIFT, y.bandMiddle.y, DELTA)
    }

    @Test
    fun `the hollow of the band and the space past its outer edge are not touched`() {
        val x = kidneyX()
        assertFalse(x.contains(Point(-ARC_CENTRE_SHIFT, 0f)))
        assertFalse(x.contains(Point(-ARC_CENTRE_SHIFT + 10f, 0f)))
        assertFalse(x.contains(Point(x.bounds.right + 0.5f, 0f)))
        assertTrue(x.contains(Point(x.bounds.right - 0.5f, 0f)))
        assertFalse(x.contains(Point(x.bounds.left - 0.5f, END_ACROSS)))
        assertFalse(x.contains(Point(0f, x.bounds.top + 0.5f)))
        assertFalse(kidneyY().contains(Point(0f, ARC_CENTRE_SHIFT)))
    }

    @Test
    fun `a stored size of 0_75 draws the default band and the layout gives the size back`() {
        val area = Rect(0f, 0f, 412f, 915f)
        val placement = gameCube()
        for (control in listOf(TouchControl.KidneyX, TouchControl.KidneyY)) {
            val layout = customLayoutOf(placement, area)
            val size = layout.spots.getValue(control).size
            assertEquals(placement.scale * 0.75f, size, DELTA)
            val moved =
                layout
                    .applyTo(placement, area)
                    .controls
                    .getValue(control)
                    .bounds
            val before = placement.controls.getValue(control).bounds
            assertEquals(before.left, moved.left, DELTA)
            assertEquals(before.top, moved.top, DELTA)
            assertEquals(before.right, moved.right, DELTA)
            assertEquals(before.bottom, moved.bottom, DELTA)
        }
    }

    @Test
    fun `a finger on the band presses X or Y`() {
        for (content in listOf(ContentSize(412f, 915f), ContentSize(915f, 412f))) {
            val placement = gameCube(content)
            val x = placement.controls.getValue(TouchControl.KidneyX) as Kidney
            val y = placement.controls.getValue(TouchControl.KidneyY) as Kidney
            assertEquals(setOf(PadButton.X), pressedButtons(placement, listOf(x.bandMiddle)))
            assertEquals(setOf(PadButton.Y), pressedButtons(placement, listOf(y.bandMiddle)))
        }
    }

    @Test
    fun `a finger a little outside the band still presses it`() {
        val placement = gameCube()
        val x = placement.controls.getValue(TouchControl.KidneyX)
        val outside = Point(x.bounds.right + 2f, x.center.y)
        assertFalse(x.contains(outside))
        assertEquals(setOf(PadButton.X), pressedButtons(placement, listOf(outside)))
    }

    @Test
    fun `no finger on the thicker band of X or Y presses A, on any screen`() {
        val sizes =
            listOf(
                ContentSize(320f, 568f),
                ContentSize(360f, 640f),
                ContentSize(412f, 915f),
                ContentSize(568f, 320f),
                ContentSize(915f, 412f),
                ContentSize(960f, 600f),
            )
        for (content in sizes) {
            val placement = gameCube(content)
            for (control in listOf(TouchControl.KidneyX, TouchControl.KidneyY)) {
                val bounds = placement.controls.getValue(control).bounds
                var left = bounds.left - 4f
                while (left <= bounds.right + 4f) {
                    var top = bounds.top - 4f
                    while (top <= bounds.bottom + 4f) {
                        val pressed = pressedButtons(placement, listOf(Point(left, top)))
                        val onBand = PadButton.X in pressed || PadButton.Y in pressed
                        assertFalse("$content $control at $left,$top", onBand && PadButton.A in pressed)
                        top += 0.5f
                    }
                    left += 0.5f
                }
            }
        }
    }
}
