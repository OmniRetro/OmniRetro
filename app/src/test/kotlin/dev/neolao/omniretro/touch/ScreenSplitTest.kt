package dev.neolao.omniretro.touch

import dev.neolao.omniretro.display.ConsoleHeld
import dev.neolao.omniretro.display.wonderSwanView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val DELTA = 0.01f
private val NO_INSETS = Insets(0f, 0f, 0f, 0f)
private val MENU = TouchControl.Action(0, TouchAction.Menu)

private fun assertRect(
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    actual: Rect,
) {
    assertEquals(left, actual.left, DELTA)
    assertEquals(top, actual.top, DELTA)
    assertEquals(right, actual.right, DELTA)
    assertEquals(bottom, actual.bottom, DELTA)
}

private fun assertCircle(
    x: Float,
    y: Float,
    radius: Float,
    actual: Circle,
) {
    assertEquals(x, actual.center.x, DELTA)
    assertEquals(y, actual.center.y, DELTA)
    assertEquals(radius, actual.radius, DELTA)
}

private fun TouchPlacement.circle(control: TouchControl): Circle = controls.getValue(control) as Circle

private fun TouchPlacement.rect(control: TouchControl): Rect = controls.getValue(control) as Rect

private val TouchPlacement.dpad get() = circle(TouchControl.Dpad)
private val TouchPlacement.a get() = circle(TouchControl.A)
private val TouchPlacement.b get() = circle(TouchControl.B)
private val TouchPlacement.l get() = rect(TouchControl.L)
private val TouchPlacement.r get() = rect(TouchControl.R)
private val TouchPlacement.start get() = rect(TouchControl.Start)
private val TouchPlacement.select get() = rect(TouchControl.Select)

class ScreenSplitTest {
    @Test
    fun `roomy portrait puts a full width 3 to 2 picture on top and full size controls below`() {
        val placement = splitScreen(ContentSize(360f, 800f), NO_INSETS, TouchLayout.GBA, "gba")

        assertRect(0f, 0f, 360f, 240f, placement.picture)
        assertEquals(1f, placement.scale, DELTA)
    }

    @Test
    fun `roomy portrait places each control at its spot of the original pad above the bottom row`() {
        val placement = splitScreen(ContentSize(360f, 800f), NO_INSETS, TouchLayout.GBA, "gba")

        // The bottom row is 746 high in the middle of its 48 dp; the clusters stand 6 dp above it.
        assertCircle(88f, 644f, 72f, placement.dpad)
        assertCircle(312f, 624f, 32f, placement.a)
        assertCircle(240f, 656f, 32f, placement.b)
        assertRect(16f, 520f, 104f, 564f, placement.l)
        assertRect(256f, 520f, 344f, 564f, placement.r)
        assertRect(76f, 730f, 148f, 762f, placement.select)
        assertRect(212f, 730f, 284f, 762f, placement.start)
        assertCircle(180f, 746f, 24f, placement.circle(MENU))
    }

    @Test
    fun `portrait that is a little short shrinks the controls to fit`() {
        val placement = splitScreen(ContentSize(360f, 487f), NO_INSETS, TouchLayout.GBA, "gba")

        assertEquals(0.801f, placement.scale, 0.001f)
    }

    @Test
    fun `cramped portrait stops shrinking at 0 75 and the controls cover the picture`() {
        val placement = splitScreen(ContentSize(360f, 400f), NO_INSETS, TouchLayout.GBA, "gba")

        assertEquals(0.75f, placement.scale, DELTA)
        assertRect(0f, 0f, 360f, 240f, placement.picture)
        assertEquals(54f, placement.dpad.radius, DELTA)
        assertEquals(169f, placement.l.top, DELTA)
        assertEquals(24f, placement.circle(MENU).radius, DELTA)
    }

    @Test
    fun `gesture insets push the controls away from the screen edges`() {
        val insets = Insets(left = 20f, top = 0f, right = 10f, bottom = 12f)
        val placement = splitScreen(ContentSize(360f, 800f), insets, TouchLayout.GBA, "gba")

        assertEquals(36f, placement.l.left, DELTA)
        assertEquals(334f, placement.r.right, DELTA)
        assertEquals(750f, placement.select.bottom, DELTA)
    }

    @Test
    fun `portrait shrinks the controls before the two halves would touch`() {
        val placement = splitScreen(ContentSize(320f, 900f), NO_INSETS, TouchLayout(4f / 3f), "md")

        assertEquals(0.8046f, placement.scale, 0.001f)
        val leftHalf = placement.dpad.bounds.right
        val rightHalf =
            placement.controls
                .filterKeys {
                    it != TouchControl.Dpad && !it.isBottomRow()
                }.values
                .minOf { it.bounds.left }
        assertEquals(8f, rightHalf - leftHalf, 0.1f)
    }

    @Test
    fun `roomy landscape centers a full height picture and puts each half of the pad on its side`() {
        val placement = splitScreen(ContentSize(1000f, 400f), NO_INSETS, TouchLayout.GBA, "gba")

        assertRect(200f, 0f, 800f, 400f, placement.picture)
        assertEquals(1f, placement.scale, DELTA)
        assertRect(16f, 16f, 104f, 60f, placement.l)
        assertRect(896f, 16f, 984f, 60f, placement.r)
        assertCircle(88f, 258f, 72f, placement.dpad)
        assertCircle(952f, 238f, 32f, placement.a)
        assertCircle(880f, 270f, 32f, placement.b)
    }

    @Test
    fun `landscape with asymmetric insets scales from the narrower side and keeps each side at its own edge`() {
        val insets = Insets(left = 50f, top = 10f, right = 0f, bottom = 20f)
        val placement = splitScreen(ContentSize(1000f, 400f), insets, TouchLayout.GBA, "gba")

        assertRect(200f, 0f, 800f, 400f, placement.picture)
        assertEquals(0.875f, placement.scale, DELTA)
        assertRect(66f, 26f, 143f, 64.5f, placement.l)
        assertRect(907f, 26f, 984f, 64.5f, placement.r)
        assertRect(66f, 326f, 129f, 354f, placement.select)
        assertEquals(63f, placement.dpad.radius, DELTA)
        assertEquals(66f, placement.dpad.bounds.left, DELTA)
    }

    @Test
    fun `landscape that is short scales the controls down by height without touching the shoulders`() {
        val placement = splitScreen(ContentSize(1000f, 240f), NO_INSETS, TouchLayout.GBA, "gba")

        assertRect(320f, 0f, 680f, 240f, placement.picture)
        assertEquals(0.7872f, placement.scale, 0.001f)
        assertTrue(placement.l.bottom <= placement.dpad.bounds.top)
    }

    @Test
    fun `landscape with narrow side room floors the scale at 0 75`() {
        val placement = splitScreen(ContentSize(800f, 360f), NO_INSETS, TouchLayout.GBA, "gba")

        assertRect(130f, 0f, 670f, 360f, placement.picture)
        assertEquals(0.75f, placement.scale, DELTA)
    }

    @Test
    fun `landscape screen not wide enough for 3 to 2 keeps the picture width`() {
        val placement = splitScreen(ContentSize(500f, 400f), NO_INSETS, TouchLayout.GBA, "gba")

        assertRect(0f, 33.33f, 500f, 366.67f, placement.picture)
        assertEquals(0.75f, placement.scale, DELTA)
    }

    @Test
    fun `a landscape picture keeps its full size and the inner controls of the Mega Drive may cover its edge`() {
        val placement = splitScreen(ContentSize(640f, 360f), NO_INSETS, TouchLayout(4f / 3f), "md")

        assertRect(80f, 0f, 560f, 360f, placement.picture)
        assertTrue(
            placement.controls.values.any {
                it.bounds.right > placement.picture.left &&
                    it.bounds.left < 80f + 100f
            },
        )
    }

    @Test
    fun `a square screen is split as a portrait one`() {
        val placement = splitScreen(ContentSize(400f, 400f), NO_INSETS, TouchLayout.GBA, "gba")

        assertRect(0f, 0f, 400f, 266.67f, placement.picture)
    }

    @Test
    fun `4 to 3 portrait picture is three quarters as tall as wide`() {
        val placement = splitScreen(ContentSize(360f, 800f), NO_INSETS, TouchLayout(4f / 3f), "gba")

        assertRect(0f, 0f, 360f, 270f, placement.picture)
        assertEquals(1f, placement.scale, DELTA)
    }

    @Test
    fun `16 to 9 landscape picture is wider than a 3 to 2 one`() {
        val placement = splitScreen(ContentSize(1000f, 400f), NO_INSETS, TouchLayout(16f / 9f), "gba")

        assertRect(144.44f, 0f, 855.56f, 400f, placement.picture)
    }

    @Test
    fun `fill portrait picture takes the full width and the room left above the controls at 0 75`() {
        val placement = splitScreen(ContentSize(360f, 800f), NO_INSETS, TouchLayout.FILL, "gba")

        assertRect(0f, 0f, 360f, 563f, placement.picture)
        assertEquals(0.75f, placement.scale, DELTA)
    }

    @Test
    fun `fill landscape picture takes the full height between the two sides at 0 75`() {
        val placement = splitScreen(ContentSize(1000f, 400f), NO_INSETS, TouchLayout.FILL, "gba")

        assertRect(132f, 0f, 868f, 400f, placement.picture)
        assertEquals(0.75f, placement.scale, DELTA)
    }

    @Test
    fun `placement is landscape only when the content is wider than tall`() {
        assertTrue(splitScreen(ContentSize(800f, 360f), NO_INSETS, TouchLayout.GBA, "gba").landscape)
        assertFalse(splitScreen(ContentSize(360f, 800f), NO_INSETS, TouchLayout.GBA, "gba").landscape)
        assertFalse(splitScreen(ContentSize(500f, 500f), NO_INSETS, TouchLayout.GBA, "gba").landscape)
    }

    @Test
    fun `a pad with no controls keeps the picture and places nothing`() {
        val placement = splitScreen(ContentSize(360f, 800f), NO_INSETS, TouchLayout(4f / 3f), "nothing")

        assertRect(0f, 0f, 360f, 270f, placement.picture)
        assertTrue(placement.controls.isEmpty())
    }

    private val stacked = 2f / 3f
    private val sideBySide = 512f / 192f

    private fun TouchPlacement.touchesPicture() =
        controls.values.any { shape ->
            val box = shape.bounds
            box.left < picture.right && box.right > picture.left && box.top < picture.bottom && box.bottom > picture.top
        }

    @Test
    fun `a Nintendo DS picture kept clear shrinks above the controls in a small portrait window`() {
        val placement = splitScreen(ContentSize(360f, 640f), NO_INSETS, TouchLayout(stacked, keepClear = true), "nds")

        // 640 - 30 - 54 is the line above the bottom row; the stack is 223.74 high at scale 1, 0.75 of it here; 6 dp apart.
        assertRect(52.6f, 0f, 307.4f, 382.19f, placement.picture)
        assertFalse(placement.touchesPicture())
    }

    @Test
    fun `without keep clear the same Nintendo DS picture is covered by the controls`() {
        val placement = splitScreen(ContentSize(360f, 640f), NO_INSETS, TouchLayout(stacked, keepClear = false), "nds")

        assertTrue(placement.touchesPicture())
    }

    @Test
    fun `a roomy portrait window keeps a Nintendo DS picture at full width`() {
        val placement = splitScreen(ContentSize(360f, 1000f), NO_INSETS, TouchLayout(stacked, keepClear = true), "nds")

        assertRect(0f, 0f, 360f, 540f, placement.picture)
        assertFalse(placement.touchesPicture())
    }

    @Test
    fun `a side by side Nintendo DS picture in landscape keeps its shape and the controls cover it`() {
        val placement =
            splitScreen(ContentSize(640f, 360f), NO_INSETS, TouchLayout(sideBySide, keepClear = true), "nds")

        assertEquals(sideBySide, placement.picture.width / placement.picture.height, DELTA)
        assertEquals(640f, placement.picture.width, DELTA)
        assertTrue(placement.touchesPicture())
    }

    @Test
    fun `a kept clear landscape picture is as tall as its shape allows with the controls over it`() {
        val layout = TouchLayout(pictureAspect = 8f / 3f, keepClear = true)
        val placement = splitScreen(ContentSize(1200f, 360f), NO_INSETS, layout, "nds")

        assertRect(120f, 0f, 1080f, 360f, placement.picture)
    }

    @Test
    fun `a kept clear landscape picture too wide for the height fills the width`() {
        val layout = TouchLayout(pictureAspect = 8f / 3f, keepClear = true)
        val placement = splitScreen(ContentSize(1000f, 400f), NO_INSETS, layout, "nds")

        assertRect(0f, 12.5f, 1000f, 387.5f, placement.picture)
    }

    @Test
    fun `a kept clear portrait picture still stops above the controls`() {
        val layout = TouchLayout(pictureAspect = 2f / 3f, keepClear = true)
        val placement = splitScreen(ContentSize(360f, 800f), NO_INSETS, layout, "nds")

        val highest = placement.controls.values.minOf { it.bounds.top }
        assertTrue(placement.picture.bottom <= highest)
    }

    @Test
    fun `a vertical WonderSwan picture kept clear stops above every control in a short portrait window`() {
        val view = wonderSwanView("ws", ConsoleHeld.VERTICALLY)!!
        val layout = TouchLayout(view.gameSize.aspect, keepClear = view.keepClear)
        val placement = splitScreen(ContentSize(360f, 640f), NO_INSETS, layout, view.padId)

        val highest = placement.controls.values.minOf { it.bounds.top }
        assertTrue(placement.picture.bottom <= highest)
        assertTrue(placement.picture.height < 360f / view.gameSize.aspect)
    }
}
