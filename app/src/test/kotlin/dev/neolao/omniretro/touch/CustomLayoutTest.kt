package dev.neolao.omniretro.touch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

private const val DELTA = 0.01f
private val NO_INSETS = Insets(0f, 0f, 0f, 0f)
private val CONTENT = ContentSize(360f, 800f)
private val AREA = touchArea(CONTENT, NO_INSETS)
private val DEFAULT = splitScreen(CONTENT, NO_INSETS, TouchLayout.GBA, "gba")
private val BASE = customLayoutOf(DEFAULT, AREA)

private fun TouchPlacement.circle(control: TouchControl): Circle = controls.getValue(control) as Circle

private fun CustomLayout.with(
    control: TouchControl,
    x: Float,
    y: Float,
    size: Float = 1f,
): CustomLayout = CustomLayout(spots + (control to ControlSpot(x, y, size)))

/** The same controls with the same shapes, to the float noise of going through a layout of fractions and back. */
private fun assertSamePlacement(
    expected: TouchPlacement,
    actual: TouchPlacement,
) {
    assertEquals(expected.picture, actual.picture)
    assertEquals(expected.controls.keys, actual.controls.keys)
    for ((control, shape) in expected.controls) {
        val actualBounds = actual.controls.getValue(control).bounds
        assertEquals("$control left", shape.bounds.left, actualBounds.left, DELTA)
        assertEquals("$control top", shape.bounds.top, actualBounds.top, DELTA)
        assertEquals("$control right", shape.bounds.right, actualBounds.right, DELTA)
        assertEquals("$control bottom", shape.bounds.bottom, actualBounds.bottom, DELTA)
    }
}

class CustomLayoutTest {
    @Test
    fun `the area is the content without the gesture insets`() {
        val area = touchArea(ContentSize(360f, 800f), Insets(10f, 20f, 30f, 40f))

        assertEquals(Rect(10f, 20f, 330f, 760f), area)
    }

    @Test
    fun `a layout built from a placement applies back to the same controls`() {
        val applied = BASE.applyTo(DEFAULT, AREA)

        val a = applied.circle(TouchControl.A)
        assertEquals(312f, a.center.x, DELTA)
        assertEquals(624f, a.center.y, DELTA)
        assertEquals(32f, a.radius, DELTA)
        assertEquals(
            212f,
            applied.controls
                .getValue(TouchControl.Start)
                .bounds.left,
            DELTA,
        )
        assertEquals(DEFAULT.circle(TouchControl.Dpad).radius, applied.circle(TouchControl.Dpad).radius, DELTA)
    }

    @Test
    fun `a layout puts A at its stored fraction of the area`() {
        val applied = BASE.with(TouchControl.A, 0.5f, 0.25f).applyTo(DEFAULT, AREA)

        val a = applied.circle(TouchControl.A)
        assertEquals(180f, a.center.x, DELTA)
        assertEquals(200f, a.center.y, DELTA)
    }

    @Test
    fun `a size factor of 2 doubles the nominal radius of A`() {
        val applied = BASE.with(TouchControl.A, 0.5f, 0.5f, 2f).applyTo(DEFAULT, AREA)

        assertEquals(64f, applied.circle(TouchControl.A).radius, DELTA)
    }

    @Test
    fun `a size factor is taken against the nominal size whatever the default scale`() {
        val small = splitScreen(ContentSize(360f, 440f), NO_INSETS, TouchLayout.GBA, "gba")
        val area = touchArea(ContentSize(360f, 440f), NO_INSETS)
        val applied = BASE.with(TouchControl.A, 0.5f, 0.5f, 1.5f).applyTo(small, area)

        assertEquals(48f, applied.circle(TouchControl.A).radius, DELTA)
    }

    @Test
    fun `dropping a control beyond the right edge keeps it fully inside`() {
        val moved = BASE.movedTo(TouchControl.A, Point(1312f, 658.26f), AREA).applyTo(DEFAULT, AREA)

        val a = moved.circle(TouchControl.A)
        assertEquals(328f, a.center.x, DELTA)
        assertEquals(658.26f, a.center.y, DELTA)
    }

    @Test
    fun `dropping a pill beyond the top left corner keeps it fully inside`() {
        val moved = BASE.movedTo(TouchControl.Start, Point(-1000f, -1000f), AREA).applyTo(DEFAULT, AREA)

        assertEquals(Rect(0f, 0f, 72f, 32f), moved.controls.getValue(TouchControl.Start))
    }

    @Test
    fun `dropping a control puts its centre at the given point when it stays inside`() {
        val moved = BASE.movedTo(TouchControl.A, Point(212f, 608.26f), AREA).applyTo(DEFAULT, AREA)

        val a = moved.circle(TouchControl.A)
        assertEquals(212f, a.center.x, DELTA)
        assertEquals(608.26f, a.center.y, DELTA)
    }

    @Test
    fun `dropping a control into an area smaller than it centres it`() {
        val tiny = Rect(0f, 0f, 40f, 40f)

        val moved = BASE.movedTo(TouchControl.A, Point(5f, 5f), tiny).applyTo(DEFAULT, tiny)

        assertEquals(Point(20f, 20f), moved.circle(TouchControl.A).center)
    }

    @Test
    fun `dropping respects the gesture insets`() {
        val area = touchArea(CONTENT, Insets(0f, 0f, 40f, 0f))

        val moved =
            customLayoutOf(
                DEFAULT,
                area,
            ).movedTo(TouchControl.A, Point(1312f, 658.26f), area).applyTo(DEFAULT, area)

        assertEquals(288f, moved.circle(TouchControl.A).center.x, DELTA)
    }

    @Test
    fun `enlarging a control at the edge shifts it back inside`() {
        val resized = BASE.resized(TouchControl.A, 2f, AREA).applyTo(DEFAULT, AREA)

        val a = resized.circle(TouchControl.A)
        assertEquals(64f, a.radius, DELTA)
        assertEquals(296f, a.center.x, DELTA)
        assertEquals(624f, a.center.y, DELTA)
    }

    @Test
    fun `a size factor is limited to half the smallest default and twice the largest`() {
        val big = BASE.resized(TouchControl.Start, 5f, AREA)
        val small = BASE.resized(TouchControl.Start, 0.01f, AREA)

        assertEquals(8f / 3f, big.spots.getValue(TouchControl.Start).size, DELTA)
        assertEquals(7f / 72f, small.spots.getValue(TouchControl.Start).size, DELTA)
    }

    @Test
    fun `a control larger than the area is centred`() {
        val narrow = touchArea(ContentSize(200f, 800f), NO_INSETS)
        val layout = BASE.with(TouchControl.Dpad, 0.2f, 0.5f, 2f)

        val applied = layout.applyTo(DEFAULT, narrow)

        assertEquals(100f, applied.circle(TouchControl.Dpad).center.x, DELTA)
    }

    @Test
    fun `a layout stored on one content size keeps its proportions on another`() {
        val bigContent = ContentSize(720f, 1600f)
        val big = splitScreen(bigContent, NO_INSETS, TouchLayout.GBA, "gba")

        val applied = BASE.applyTo(big, touchArea(bigContent, NO_INSETS))

        val a = applied.circle(TouchControl.A)
        assertEquals(624f, a.center.x, DELTA)
        assertEquals(1248f, a.center.y, DELTA)
        assertEquals(32f, a.radius, DELTA)
    }

    @Test
    fun `the A and B spot sits midway between them in the default layout`() {
        val spot = DEFAULT.abSpot

        assertNotNull(spot)
        assertEquals(276f, spot!!.center.x, DELTA)
        assertEquals(640f, spot.center.y, DELTA)
        assertEquals(20f, spot.radius, DELTA)
    }

    @Test
    fun `the A and B spot follows them while they are close`() {
        val close = BASE.with(TouchControl.A, 0.5f, 0.5f).with(TouchControl.B, 260f / 360f, 0.5f).applyTo(DEFAULT, AREA)

        val spot = close.abSpot
        assertNotNull(spot)
        assertEquals(220f, spot!!.center.x, DELTA)
        assertEquals(400f, spot.center.y, DELTA)
    }

    @Test
    fun `the A and B spot is gone once they are moved apart`() {
        val apart = BASE.with(TouchControl.A, 0.5f, 0.5f).applyTo(DEFAULT, AREA)

        assertNull(apart.abSpot)
    }

    @Test
    fun `the A and B spot disappears when the edge gap passes 24 for radii of 32`() {
        fun gapped(edgeGap: Float): TouchPlacement =
            BASE
                .with(TouchControl.A, 0.5f, 0.5f)
                .with(TouchControl.B, (180f + 64f + edgeGap) / 360f, 0.5f)
                .applyTo(DEFAULT, AREA)

        assertNotNull(gapped(23f).abSpot)
        assertNull(gapped(25f).abSpot)
    }

    @Test
    fun `overlapping A and the D-pad press both under a finger in the shared area`() {
        val overlapped = BASE.with(TouchControl.A, 88f / 360f, 644f / 800f).applyTo(DEFAULT, AREA)

        val buttons = pressedButtons(overlapped, listOf(Point(108f, 644f)))

        assertEquals(setOf(PadButton.A, PadButton.Right), buttons)
    }

    @Test
    fun `a finger on a moved A presses it and not where it used to be`() {
        val moved = BASE.with(TouchControl.A, 0.5f, 0.25f).applyTo(DEFAULT, AREA)

        assertEquals(setOf(PadButton.A), pressedButtons(moved, listOf(Point(180f, 200f))))
        assertEquals(emptySet<PadButton>(), pressedButtons(moved, listOf(Point(312f, 624f))))
    }

    @Test
    fun `the default layout of a scaled placement gives each control the scale and its shape kind`() {
        val content = ContentSize(360f, 400f)
        val scaled = splitScreen(content, NO_INSETS, TouchLayout.GBA, "gba")
        val area = touchArea(content, NO_INSETS)

        val layout = customLayoutOf(scaled, area)
        val applied = layout.applyTo(scaled, area)

        assertEquals(0.75f, scaled.scale, DELTA)
        for (control in GBA_PAD) {
            assertEquals(0.75f, layout.spots.getValue(control).size, DELTA)
            assertEquals(control.outline == Outline.Round, scaled.controls.getValue(control) is Circle)
            val expected = scaled.controls.getValue(control).bounds
            val actual = applied.controls.getValue(control).bounds
            assertEquals(expected.left, actual.left, DELTA)
            assertEquals(expected.top, actual.top, DELTA)
            assertEquals(expected.right, actual.right, DELTA)
            assertEquals(expected.bottom, actual.bottom, DELTA)
        }
    }

    @Test
    fun `the default placement is played when nothing usable was saved`() {
        assertSamePlacement(DEFAULT, playedPlacement(DEFAULT, null, AREA))
        assertSamePlacement(DEFAULT, playedPlacement(DEFAULT, decodeCustomLayout("v1;garbage", GBA_PAD), AREA))
    }

    @Test
    fun `the saved layout is played over the default placement`() {
        val saved = BASE.with(TouchControl.A, 0.5f, 0.25f)

        val played = playedPlacement(DEFAULT, saved, AREA)

        assertEquals(200f, played.circle(TouchControl.A).center.y, DELTA)
    }

    @Test
    fun `the saved layout is what editing starts from, not the clamped drawing of it`() {
        val saved = BASE.with(TouchControl.A, 1f, 0.5f, 2f)

        assertEquals(saved, playedLayout(DEFAULT, saved, AREA))
        assertEquals(BASE, playedLayout(DEFAULT, null, AREA))
    }
}
