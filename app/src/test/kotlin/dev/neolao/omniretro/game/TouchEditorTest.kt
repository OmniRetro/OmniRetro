package dev.neolao.omniretro.game

import dev.neolao.omniretro.touch.ContentSize
import dev.neolao.omniretro.touch.ControlSpot
import dev.neolao.omniretro.touch.CustomLayout
import dev.neolao.omniretro.touch.GBA_PAD
import dev.neolao.omniretro.touch.Guides
import dev.neolao.omniretro.touch.Insets
import dev.neolao.omniretro.touch.LayoutChange
import dev.neolao.omniretro.touch.PadButton
import dev.neolao.omniretro.touch.Point
import dev.neolao.omniretro.touch.TouchAction
import dev.neolao.omniretro.touch.TouchControl
import dev.neolao.omniretro.touch.TouchLayout
import dev.neolao.omniretro.touch.adding
import dev.neolao.omniretro.touch.applyTo
import dev.neolao.omniretro.touch.customLayoutOf
import dev.neolao.omniretro.touch.decodeCustomLayout
import dev.neolao.omniretro.touch.encode
import dev.neolao.omniretro.touch.hiding
import dev.neolao.omniretro.touch.movedTo
import dev.neolao.omniretro.touch.padOf
import dev.neolao.omniretro.touch.splitScreen
import dev.neolao.omniretro.touch.touchArea
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val DELTA = 0.001f
private val AREA = touchArea(ContentSize(360f, 800f), Insets(0f, 0f, 0f, 0f))
private val PLACEMENT = splitScreen(ContentSize(360f, 800f), Insets(0f, 0f, 0f, 0f), TouchLayout.GBA, "gba")
private val DEFAULT = customLayoutOf(PLACEMENT, AREA)

private fun CustomLayout.at(
    control: TouchControl,
    x: Float,
    y: Float,
    size: Float = 1f,
): CustomLayout = CustomLayout(spots + (control to ControlSpot(x, y, size)))

// The saved layout has the D-pad in the middle of the area, away from every edge.
private val SAVED = DEFAULT.at(TouchControl.Dpad, 0.5f, 0.5f)

private fun CustomLayout.centreOf(
    control: TouchControl,
    dx: Float,
    dy: Float,
): Point {
    val spot = spots.getValue(control)
    return Point(AREA.left + spot.x * AREA.width + dx, AREA.top + spot.y * AREA.height + dy)
}

// Moves a control by a delta from where it is, without the magnet.
private fun TouchEditor.dragFreeBy(
    control: TouchControl,
    dx: Float,
    dy: Float,
): TouchEditor = copy(magnet = false).dragTo(control, layout.centreOf(control, dx, dy))

// A, B and the Start pill alone: A in the middle, B low right, Start high left.
private val SNAP_LAYOUT =
    CustomLayout(
        mapOf(
            TouchControl.A to ControlSpot(0.5f, 0.5f, 1f),
            TouchControl.B to ControlSpot(0.8f, 0.8f, 1f),
            TouchControl.Start to ControlSpot(0.25f, 0.1f, 1f),
        ),
    )

private fun snapEditor() = TouchEditor(PLACEMENT, AREA, SNAP_LAYOUT, 1f)

// B is 1.5 times and Start 1.3 times their default size; A is at its default size.
private fun sizedEditor() =
    TouchEditor(
        PLACEMENT,
        AREA,
        CustomLayout(
            mapOf(
                TouchControl.A to ControlSpot(0.5f, 0.5f, PLACEMENT.scale),
                TouchControl.B to ControlSpot(0.8f, 0.8f, 1.5f * PLACEMENT.scale),
                TouchControl.Start to ControlSpot(0.25f, 0.1f, 1.3f * PLACEMENT.scale),
            ),
        ),
        1f,
    )

private fun editor(opacity: Float = 0.8f) = TouchEditor(PLACEMENT, AREA, SAVED, opacity)

private val CONTENT = ContentSize(360f, 800f)
private val SNES_PLACEMENT = splitScreen(CONTENT, Insets(0f, 0f, 0f, 0f), TouchLayout(4f / 3f), "snes")
private val NES_PLACEMENT = splitScreen(CONTENT, Insets(0f, 0f, 0f, 0f), TouchLayout(4f / 3f), "nes")

// Wide enough for the controls of the analog pads to keep their full size.
private val FULL_SCALE_CONTENT = ContentSize(412f, 900f)
private val FULL_SCALE_AREA = touchArea(FULL_SCALE_CONTENT, Insets(0f, 0f, 0f, 0f))
private val N64_EDITOR_PLACEMENT =
    splitScreen(FULL_SCALE_CONTENT, Insets(0f, 0f, 0f, 0f), TouchLayout(4f / 3f), "n64")
private val PSX_EDITOR_PLACEMENT =
    splitScreen(FULL_SCALE_CONTENT, Insets(0f, 0f, 0f, 0f), TouchLayout(4f / 3f), "psx")

private fun defaultEditor(
    placement: dev.neolao.omniretro.touch.TouchPlacement,
    area: dev.neolao.omniretro.touch.Rect = AREA,
) = TouchEditor(placement, area, customLayoutOf(placement, area), 1f)

private val MENU = TouchControl.Action(0, TouchAction.Menu)

private fun narrowEditor(id: String): TouchEditor {
    val placement = splitScreen(ContentSize(220f, 800f), Insets(0f, 0f, 0f, 0f), TouchLayout(4f / 3f), id)
    return defaultEditor(placement)
}

private fun TouchEditor.sizeOf(control: TouchControl): Float = layout.spots.getValue(control).size

class TouchEditorTest {
    private fun assertSliderLowEnd(
        id: String,
        opened: TouchEditor,
        control: TouchControl,
        expectedSize: Float,
    ) {
        val resized = opened.select(control).resizeRelative(0.5f, true)

        assertEquals(expectedSize, resized.sizeOf(control), DELTA)
        assertEquals(0.5f, resized.selectedRelativeSize, DELTA)
        assertEquals(resized.layout, decodeCustomLayout(resized.layout.encode(), padOf(id)!!))
    }

    @Test
    fun `the n64 D-pad reaches half its size at the slider low end at scale 1`() {
        assertSliderLowEnd("n64", defaultEditor(N64_EDITOR_PLACEMENT, FULL_SCALE_AREA), TouchControl.Dpad, 0.38889f)
    }

    @Test
    fun `the n64 D-pad reaches half its size at the slider low end at scale 0 75`() {
        assertSliderLowEnd("n64", narrowEditor("n64"), TouchControl.Dpad, 0.29167f)
    }

    @Test
    fun `the PSX right stick reaches half its size at the slider low end at scale 1`() {
        assertSliderLowEnd(
            "psx",
            defaultEditor(PSX_EDITOR_PLACEMENT, FULL_SCALE_AREA),
            TouchControl.RightStick,
            0.31944f,
        )
    }

    @Test
    fun `the PSX right stick reaches half its size at the slider low end at scale 0 75`() {
        assertSliderLowEnd("psx", narrowEditor("psx"), TouchControl.RightStick, 0.23958f)
    }

    @Test
    fun `snapping the PSX right stick near 1 5 follows its own default, not the left stick one`() {
        val opened = defaultEditor(PSX_EDITOR_PLACEMENT, FULL_SCALE_AREA)
        val leftBig = opened.select(TouchControl.LeftStick).resizeRelative(1.5f, false)

        val snapped = leftBig.select(TouchControl.RightStick).resizeRelative(1.48f, true)

        assertEquals(1.5f, leftBig.selectedRelativeSize, DELTA)
        assertEquals(1.5f * 92f / 144f, snapped.sizeOf(TouchControl.RightStick), 0.0001f)
    }

    @Test
    fun `an untouched D-pad on the n64 pad is at 100 percent of its default size`() {
        val opened = defaultEditor(N64_EDITOR_PLACEMENT, FULL_SCALE_AREA).select(TouchControl.Dpad)

        assertEquals(1f, opened.selectedRelativeSize, DELTA)
    }

    @Test
    fun `resizing the n64 D-pad to 100 percent keeps its default size`() {
        val opened = defaultEditor(N64_EDITOR_PLACEMENT, FULL_SCALE_AREA).select(TouchControl.Dpad)

        val resized = opened.resizeRelative(1f, true)

        assertEquals(
            opened.default.spots
                .getValue(TouchControl.Dpad)
                .size,
            resized.layout.spots
                .getValue(TouchControl.Dpad)
                .size,
            DELTA,
        )
    }

    @Test
    fun `resizing the PSX right stick to 100 percent keeps its default size`() {
        val opened = defaultEditor(PSX_EDITOR_PLACEMENT, FULL_SCALE_AREA).select(TouchControl.RightStick)

        val resized = opened.resizeRelative(1f, true)

        assertEquals(1f, opened.selectedRelativeSize, DELTA)
        assertEquals(
            opened.default.spots
                .getValue(TouchControl.RightStick)
                .size,
            resized.layout.spots
                .getValue(TouchControl.RightStick)
                .size,
            DELTA,
        )
    }

    @Test
    fun `a GBA control is at 100 percent when untouched`() {
        assertEquals(1f, defaultEditor(PLACEMENT).select(TouchControl.A).selectedRelativeSize, DELTA)
    }

    @Test
    fun `a fresh editor has nothing selected and no change`() {
        val fresh = editor()

        assertNull(fresh.selected)
        assertEquals(SAVED, fresh.layout)
        assertEquals(0.8f, fresh.opacity, DELTA)
        assertFalse(fresh.dirty)
    }

    @Test
    fun `dragging the D-pad to a point puts its centre there and makes the editor dirty`() {
        val dragged = editor().dragFreeBy(TouchControl.Dpad, 36f, -80f)

        val spot = dragged.layout.spots.getValue(TouchControl.Dpad)
        assertEquals(0.6f, spot.x, DELTA)
        assertEquals(0.4f, spot.y, DELTA)
        assertEquals(1f, spot.size, DELTA)
        assertTrue(dragged.dirty)
    }

    @Test
    fun `dragging an unselected control selects it`() {
        val dragged = editor().select(TouchControl.A).dragFreeBy(TouchControl.Dpad, 10f, 0f)

        assertEquals(TouchControl.Dpad, dragged.selected)
    }

    @Test
    fun `dragging past the edge keeps the control inside the area`() {
        val dragged = editor().dragFreeBy(TouchControl.Dpad, 1000f, 0f)

        assertEquals(
            0.8f,
            dragged.layout.spots
                .getValue(TouchControl.Dpad)
                .x,
            DELTA,
        )
    }

    @Test
    fun `selecting nothing deselects`() {
        assertNull(editor().select(TouchControl.B).select(null).selected)
    }

    @Test
    fun `selecting alone is not a change`() {
        assertFalse(editor().select(TouchControl.B).dirty)
    }

    @Test
    fun `resizing sizes the selected control only`() {
        val resized = editor().select(TouchControl.A).resize(1.5f)

        assertEquals(
            1.5f,
            resized.layout.spots
                .getValue(TouchControl.A)
                .size,
            DELTA,
        )
        assertEquals(
            1f,
            resized.layout.spots
                .getValue(TouchControl.B)
                .size,
            DELTA,
        )
        assertTrue(resized.dirty)
    }

    @Test
    fun `resizing is limited to the smallest default at half size and the largest at twice its size`() {
        val selected = editor().select(TouchControl.A)

        // Twice the X cross of a vertical WonderSwan: 128 dp of 96, doubled.
        assertEquals(
            8f / 3f,
            selected
                .resize(3f)
                .layout.spots
                .getValue(TouchControl.A)
                .size,
            DELTA,
        )
        // Half of the 3DS C-stick at the smallest scale: 56 dp of 144, 0.5 of it, halved.
        assertEquals(
            7f / 72f,
            selected
                .resize(0.01f)
                .layout.spots
                .getValue(TouchControl.A)
                .size,
            DELTA,
        )
    }

    @Test
    fun `resizing without a selection changes nothing`() {
        val resized = editor().resize(1.5f)

        assertEquals(SAVED, resized.layout)
        assertFalse(resized.dirty)
    }

    @Test
    fun `reset puts the default layout back and keeps the opacity`() {
        val reset = editor(opacity = 0.8f).dragFreeBy(TouchControl.Dpad, 10f, 0f).withOpacity(0.4f).reset()

        assertEquals(DEFAULT, reset.layout)
        assertEquals(0.4f, reset.opacity, DELTA)
        assertTrue(reset.dirty)
    }

    @Test
    fun `reset unselects an added button that no longer exists`() {
        val reset = editor().addAction(TouchAction.QuickSave).reset()

        assertNull(reset.selected)
        assertEquals(1f, reset.selectedRelativeSize, DELTA)
    }

    @Test
    fun `reset keeps a selected default control`() {
        val reset = editor().select(TouchControl.A).reset()

        assertEquals(TouchControl.A, reset.selected)
    }

    @Test
    fun `reset on the default layout is not a change`() {
        val reset = TouchEditor(PLACEMENT, AREA, DEFAULT, 1f).reset()

        assertFalse(reset.dirty)
    }

    @Test
    fun `changing the opacity makes the editor dirty`() {
        val faded = editor().withOpacity(0.3f)

        assertEquals(0.3f, faded.opacity, DELTA)
        assertTrue(faded.dirty)
    }

    @Test
    fun `opacity is limited between a tenth and opaque`() {
        assertEquals(0.1f, editor().withOpacity(0f).opacity, DELTA)
        assertEquals(1f, editor().withOpacity(5f).opacity, DELTA)
    }

    @Test
    fun `a layout with a control at the smallest and the largest size survives opening and Done`() {
        val extremes = DEFAULT.at(TouchControl.A, 1f, 0.5f, 2f).at(TouchControl.Start, 0.5f, 0.5f, 0.375f)

        val opened = TouchEditor(PLACEMENT, AREA, extremes, 1f).dragFreeBy(TouchControl.Dpad, 36f, 0f)

        val change = opened.layoutChange as LayoutChange.Store
        assertEquals(
            extremes.movedTo(TouchControl.Dpad, extremes.centreOf(TouchControl.Dpad, 36f, 0f), AREA),
            decodeCustomLayout(change.layout.encode(), GBA_PAD),
        )
    }

    @Test
    fun `Done stores nothing after a reset to the default`() {
        assertEquals(LayoutChange.Clear, editor().reset().layoutChange)
    }

    @Test
    fun `the editor keeps the orientation and default it was opened with`() {
        val sideways = splitScreen(ContentSize(800f, 360f), Insets(0f, 0f, 0f, 0f), TouchLayout.GBA, "gba")

        val portraitEditor = editor()
        val landscapeEditor = TouchEditor(sideways, AREA, SAVED, 1f)

        assertFalse(portraitEditor.landscape)
        assertTrue(landscapeEditor.landscape)
        assertEquals(DEFAULT, portraitEditor.default)
        assertEquals(customLayoutOf(sideways, AREA), landscapeEditor.default)
    }

    @Test
    fun `the orientation to save survives editing`() {
        val edited = editor().dragFreeBy(TouchControl.A, 5f, 5f).withOpacity(0.4f).reset()

        assertFalse(edited.landscape)
        assertEquals(PLACEMENT, edited.defaultPlacement)
    }

    private fun sizedEditor(
        factor: Float,
        scale: Float,
    ): TouchEditor {
        val rescaled = CustomLayout(DEFAULT.spots.mapValues { (_, spot) -> spot.copy(size = scale) })
        val placement = rescaled.applyTo(PLACEMENT, AREA).copy(scale = scale)
        val saved = DEFAULT.at(TouchControl.A, 0.5f, 0.5f, factor)
        return TouchEditor(placement, AREA, saved, 1f).select(TouchControl.A)
    }

    private fun TouchEditor.sizeOfA(): Float = layout.spots.getValue(TouchControl.A).size

    @Test
    fun `a size saved above the slider keeps its value and widens the range to it`() {
        val opened = sizedEditor(2f, 0.75f)

        assertEquals(2.667f, opened.selectedRelativeSize, DELTA)
        assertEquals(0.5f, opened.sliderRange.start, DELTA)
        assertEquals(2.667f, opened.sliderRange.endInclusive, DELTA)
    }

    @Test
    fun `resizing to the shown value keeps the saved factor`() {
        val opened = sizedEditor(2f, 0.75f)

        val touched = opened.resizeRelative(opened.selectedRelativeSize, true)

        assertEquals(2f, touched.sizeOfA(), DELTA)
    }

    @Test
    fun `a nudge moves the size from its true current value`() {
        val nudged = sizedEditor(2f, 0.75f).resizeRelative(2.6f, true)

        assertEquals(1.95f, nudged.sizeOfA(), DELTA)
    }

    @Test
    fun `a size saved below the slider keeps its value and widens the range down to it`() {
        val opened = sizedEditor(0.375f, 1f)

        assertEquals(0.375f, opened.selectedRelativeSize, DELTA)
        assertEquals(0.375f, opened.sliderRange.start, DELTA)
        assertEquals(2f, opened.sliderRange.endInclusive, DELTA)
    }

    @Test
    fun `a default size ranges from half to double of it`() {
        val opened = sizedEditor(0.75f, 0.75f)

        assertEquals(1f, opened.selectedRelativeSize, DELTA)
        assertEquals(0.5f, opened.sliderRange.start, DELTA)
        assertEquals(2f, opened.sliderRange.endInclusive, DELTA)
        assertEquals(0.375f, opened.resizeRelative(0.5f, true).sizeOfA(), DELTA)
        assertEquals(1.5f, opened.resizeRelative(2f, true).sizeOfA(), DELTA)
    }

    @Test
    fun `without a selection the slider shows 100 percent over the plain range and resizing changes nothing`() {
        val none = editor()

        assertEquals(1f, none.selectedRelativeSize, DELTA)
        assertEquals(0.5f, none.sliderRange.start, DELTA)
        assertEquals(2f, none.sliderRange.endInclusive, DELTA)
        assertEquals(none, none.resizeRelative(1.5f, true))
    }

    @Test
    fun `every size the slider can produce is accepted by the codec`() {
        for (scale in listOf(0.75f, 0.9f, 1f)) {
            val opened = sizedEditor(scale, scale)
            for (relative in listOf(opened.sliderRange.start, 1f, opened.sliderRange.endInclusive)) {
                val layout = opened.resizeRelative(relative, true).layout

                assertEquals(layout, decodeCustomLayout(layout.encode(), GBA_PAD))
            }
        }
    }

    @Test
    fun `hiding the selected default control removes it and unselects it`() {
        val hidden = editor().select(TouchControl.A).hide()

        assertFalse(TouchControl.A in hidden.layout.spots)
        assertEquals(setOf<TouchControl>(TouchControl.A), hidden.layout.hidden)
        assertNull(hidden.selected)
        assertTrue(hidden.dirty)
    }

    @Test
    fun `hide does nothing without a selection or on an added button`() {
        val added = editor().addAction(TouchAction.Menu)

        assertEquals(editor(), editor().hide())
        assertEquals(added, added.hide())
    }

    @Test
    fun `showing a hidden control puts it back at its default place and selects it`() {
        val shown = editor().select(TouchControl.B).hide().show(TouchControl.B)

        assertEquals(DEFAULT.spots.getValue(TouchControl.B), shown.layout.spots.getValue(TouchControl.B))
        assertEquals(TouchControl.B, shown.selected)
        assertTrue(shown.layout.hidden.isEmpty())
    }

    @Test
    fun `adding a combo or an action selects the new button`() {
        val combo = editor().addCombo(setOf(PadButton.A, PadButton.B))
        val action = combo.addAction(TouchAction.Rewind)

        assertEquals(TouchControl.Combo(1, setOf(PadButton.A, PadButton.B)), combo.selected)
        assertEquals(TouchControl.Action(2, TouchAction.Rewind), action.selected)
        assertEquals(listOf(MENU, combo.selected, action.selected), action.layout.added)
    }

    @Test
    fun `a menu button added back has the size of the default one on a small screen`() {
        val small = PLACEMENT.copy(scale = 0.75f)
        val editor = TouchEditor(small, AREA, customLayoutOf(small, AREA), 1f).select(MENU).remove()

        val menu = editor.addAction(TouchAction.Menu)
        val rewind = editor.addAction(TouchAction.Rewind)

        val menuSpots = menu.layout.spots
        val rewindSpots = rewind.layout.spots
        assertEquals(1f, menuSpots.getValue(menu.selected!!).size, 0.001f)
        assertEquals(0.75f, rewindSpots.getValue(rewind.selected!!).size, 0.001f)
    }

    @Test
    fun `adding is refused past eight buttons`() {
        val full = (1..8).fold(editor()) { state, _ -> state.addAction(TouchAction.Menu) }

        assertFalse(full.canAdd)
        assertEquals(full, full.addAction(TouchAction.Menu))
        assertTrue(editor().canAdd)
    }

    @Test
    fun `removing the selected added button unselects it`() {
        val removed = editor().addAction(TouchAction.Menu).remove()

        assertEquals(editor().layout, removed.layout)
        assertNull(removed.selected)
    }

    @Test
    fun `remove does nothing on a default control`() {
        val selected = editor().select(TouchControl.A)

        assertEquals(selected, selected.remove())
    }

    @Test
    fun `done stores a layout with a hidden control`() {
        val hidden = TouchEditor(PLACEMENT, AREA, DEFAULT, 1f).select(TouchControl.A).hide()

        assertEquals(LayoutChange.Store(DEFAULT.hiding(TouchControl.A)), hidden.layoutChange)
    }

    @Test
    fun `done clears a stored layout once its hidden control is shown again`() {
        val stored = TouchEditor(PLACEMENT, AREA, DEFAULT.hiding(TouchControl.A), 1f)

        assertEquals(LayoutChange.Clear, stored.show(TouchControl.A).layoutChange)
    }

    @Test
    fun `done stores a layout with an added button`() {
        val added = TouchEditor(PLACEMENT, AREA, DEFAULT, 1f).addAction(TouchAction.Menu)

        assertTrue((added.layoutChange as LayoutChange.Store).layout.added.isNotEmpty())
    }

    @Test
    fun `done clears a stored layout once its added button is removed`() {
        val stored = TouchEditor(PLACEMENT, AREA, DEFAULT.adding(TouchControl.Action(1, TouchAction.Menu), AREA), 1f)

        assertEquals(LayoutChange.Clear, stored.select(TouchControl.Action(1, TouchAction.Menu)).remove().layoutChange)
    }

    @Test
    fun `reset brings back hidden controls and drops added buttons`() {
        val reset =
            editor()
                .select(TouchControl.A)
                .hide()
                .addAction(TouchAction.Menu)
                .reset()

        assertEquals(DEFAULT, reset.layout)
    }

    @Test
    fun `an added button starts at the default size`() {
        val added = editor().addAction(TouchAction.Menu)

        assertEquals(1f, added.selectedRelativeSize, DELTA)
    }

    @Test
    fun `dragging near another control's edge snaps to it and shows its guide`() {
        val dragged = snapEditor().dragTo(TouchControl.Start, Point(183f, 300f))

        val spot = dragged.layout.spots.getValue(TouchControl.Start)
        assertEquals(184f / 360f, spot.x, DELTA)
        assertEquals(300f / 800f, spot.y, DELTA)
        assertEquals(Guides(x = 148f, y = null), dragged.guides)
    }

    @Test
    fun `dragging farther than the snap distance follows the finger with no guide`() {
        val dragged = snapEditor().dragTo(TouchControl.Start, Point(197f, 300f))

        assertEquals(
            197f / 360f,
            dragged.layout.spots
                .getValue(TouchControl.Start)
                .x,
            DELTA,
        )
        assertEquals(Guides(), dragged.guides)
    }

    @Test
    fun `dragging near the area edge snaps to it`() {
        val dragged = snapEditor().dragTo(TouchControl.Start, Point(40f, 300f))

        assertEquals(
            36f / 360f,
            dragged.layout.spots
                .getValue(TouchControl.Start)
                .x,
            DELTA,
        )
        assertEquals(Guides(x = 0f, y = null), dragged.guides)
    }

    @Test
    fun `a hidden control is not a snap candidate`() {
        val editor = TouchEditor(PLACEMENT, AREA, SNAP_LAYOUT.hiding(TouchControl.B), 1f)

        val dragged = editor.dragTo(TouchControl.Start, Point(294f, 500f))

        assertEquals(
            294f / 360f,
            dragged.layout.spots
                .getValue(TouchControl.Start)
                .x,
            DELTA,
        )
        assertEquals(Guides(), dragged.guides)
    }

    @Test
    fun `with the magnet off a drag follows the finger and shows no guide`() {
        val dragged = snapEditor().toggleMagnet().dragTo(TouchControl.Start, Point(183f, 300f))

        assertEquals(
            183f / 360f,
            dragged.layout.spots
                .getValue(TouchControl.Start)
                .x,
            DELTA,
        )
        assertEquals(Guides(), dragged.guides)
    }

    @Test
    fun `the magnet is on in a new editor and toggles`() {
        assertTrue(snapEditor().magnet)
        assertFalse(snapEditor().toggleMagnet().magnet)
        assertTrue(snapEditor().toggleMagnet().toggleMagnet().magnet)
    }

    @Test
    fun `switching the magnet off clears the guides at once`() {
        val snapped = snapEditor().dragTo(TouchControl.Start, Point(183f, 300f))

        assertEquals(Guides(), snapped.toggleMagnet().guides)
    }

    @Test
    fun `releasing the drag clears the guides and keeps the position`() {
        val snapped = snapEditor().dragTo(TouchControl.Start, Point(183f, 300f))

        val released = snapped.endDrag()

        assertEquals(Guides(), released.guides)
        assertEquals(snapped.layout, released.layout)
    }

    @Test
    fun `a snap is reported only when a guide newly appears`() {
        val first = snapEditor().dragTo(TouchControl.Start, Point(183f, 300f))
        val held = first.dragTo(TouchControl.Start, Point(182f, 300f))
        val free = held.dragTo(TouchControl.Start, Point(197f, 300f))
        val again = free.dragTo(TouchControl.Start, Point(183f, 300f))

        assertTrue(first.snapEngaged)
        assertFalse(held.snapEngaged)
        assertFalse(free.snapEngaged)
        assertTrue(again.snapEngaged)
    }

    @Test
    fun `resizing near 100 percent snaps to the default size`() {
        val resized = sizedEditor().select(TouchControl.A).resizeRelative(0.98f, true)

        assertEquals(
            PLACEMENT.scale,
            resized.layout.spots
                .getValue(TouchControl.A)
                .size,
            DELTA,
        )
    }

    @Test
    fun `resizing near the size of a control of the same shape snaps to it`() {
        val resized = sizedEditor().select(TouchControl.A).resizeRelative(1.48f, true)

        assertEquals(
            1.5f * PLACEMENT.scale,
            resized.layout.spots
                .getValue(TouchControl.A)
                .size,
            DELTA,
        )
    }

    @Test
    fun `resizing near the size of a control of another shape does not snap`() {
        val resized = sizedEditor().select(TouchControl.A).resizeRelative(1.31f, true)

        assertEquals(
            1.31f * PLACEMENT.scale,
            resized.layout.spots
                .getValue(TouchControl.A)
                .size,
            DELTA,
        )
    }

    @Test
    fun `the X of the GameCube snaps to its own default size and not to the size of the Y`() {
        val content = ContentSize(411f, 923f)
        val insets = Insets(0f, 0f, 0f, 0f)
        val placement = splitScreen(content, insets, TouchLayout(4f / 3f), "gamecube")
        val yBig =
            defaultEditor(
                placement,
                touchArea(content, insets),
            ).select(TouchControl.KidneyY).resizeRelative(1.5f, false)
        val x = yBig.select(TouchControl.KidneyX)

        assertEquals(1f, x.resizeRelative(0.98f, true).selectedRelativeSize, DELTA)
        assertEquals(1.48f, x.resizeRelative(1.48f, true).selectedRelativeSize, DELTA)
    }

    @Test
    fun `resizing with the magnet off does not snap`() {
        val resized = sizedEditor().toggleMagnet().select(TouchControl.A).resizeRelative(0.98f, true)

        assertEquals(
            0.98f * PLACEMENT.scale,
            resized.layout.spots
                .getValue(TouchControl.A)
                .size,
            DELTA,
        )
    }

    @Test
    fun `a small resize step from 100 percent moves off it when not snapping`() {
        val editor = sizedEditor().select(TouchControl.A)

        val stepped = editor.resizeRelative(1.015f, false)
        val snapped = editor.resizeRelative(1.015f, true)

        assertEquals(1.015f * PLACEMENT.scale, stepped.sizeOfA(), DELTA)
        assertEquals(PLACEMENT.scale, snapped.sizeOfA(), DELTA)
    }

    @Test
    fun `reset on snes puts the diamond back`() {
        val snesDefault = customLayoutOf(SNES_PLACEMENT, AREA)
        val moved = TouchEditor(SNES_PLACEMENT, AREA, snesDefault, 1f).dragFreeBy(TouchControl.X, 30f, 40f)

        val reset = moved.reset()

        assertEquals(snesDefault, reset.layout)
        val x = reset.layout.spots.getValue(TouchControl.X)
        val a = reset.layout.spots.getValue(TouchControl.A)
        val y = reset.layout.spots.getValue(TouchControl.Y)
        assertTrue(x.y < a.y)
        assertTrue(y.x < x.x)
    }

    @Test
    fun `the editor of a console lists only the controls of its pad`() {
        val nes = TouchEditor(NES_PLACEMENT, AREA, customLayoutOf(NES_PLACEMENT, AREA), 1f)
        val snes = TouchEditor(SNES_PLACEMENT, AREA, customLayoutOf(SNES_PLACEMENT, AREA), 1f)

        assertEquals(padOf("nes"), nes.pad)
        assertEquals(padOf("snes"), snes.pad)
        assertFalse(TouchControl.L in nes.layout.spots)
        assertTrue(TouchControl.X in snes.layout.spots)
    }

    @Test
    fun `showing a hidden snes control puts it at its own default place`() {
        val snesDefault = customLayoutOf(SNES_PLACEMENT, AREA)
        val hidden = TouchEditor(SNES_PLACEMENT, AREA, snesDefault, 1f).select(TouchControl.Y).hide()

        val shown = hidden.show(TouchControl.Y)

        assertEquals(snesDefault, shown.layout)
    }

    @Test
    fun `a combination with X and Y can be added on snes`() {
        val snes = TouchEditor(SNES_PLACEMENT, AREA, customLayoutOf(SNES_PLACEMENT, AREA), 1f)

        val added = snes.addCombo(setOf(PadButton.X, PadButton.Y))

        assertEquals(setOf(PadButton.X, PadButton.Y), (added.selected as TouchControl.Combo).buttons)
    }

    @Test
    fun `selectBy takes the first shown control when nothing is selected`() {
        assertEquals(TouchControl.Dpad, editor().selectBy(1).selected)
    }

    @Test
    fun `selectBy backwards takes the last shown control when nothing is selected`() {
        assertEquals(MENU, editor().selectBy(-1).selected)
    }

    @Test
    fun `selectBy goes to the following control in drawing order`() {
        assertEquals(TouchControl.B, editor().select(TouchControl.A).selectBy(1).selected)
    }

    @Test
    fun `selectBy backwards goes to the preceding control`() {
        assertEquals(TouchControl.A, editor().select(TouchControl.B).selectBy(-1).selected)
    }

    @Test
    fun `selectBy goes from the last pad control to the menu button and wraps to the first`() {
        assertEquals(MENU, editor().select(TouchControl.Select).selectBy(1).selected)
        assertEquals(TouchControl.Dpad, editor().select(MENU).selectBy(1).selected)
    }

    @Test
    fun `selectBy backwards wraps from the first control to the menu button`() {
        assertEquals(MENU, editor().select(TouchControl.Dpad).selectBy(-1).selected)
        assertEquals(TouchControl.Select, editor().select(MENU).selectBy(-1).selected)
    }

    @Test
    fun `selectBy skips a hidden control`() {
        val hidden = editor().select(TouchControl.A).hide()

        assertEquals(TouchControl.B, hidden.select(TouchControl.Dpad).selectBy(1).selected)
    }

    @Test
    fun `selectBy keeps the editor when no control is shown`() {
        val withoutPad = editor().pad.fold(editor()) { current, control -> current.select(control).hide() }
        val none = withoutPad.select(MENU).remove()

        assertEquals(none, none.selectBy(1))
    }

    @Test
    fun `nudge moves the selected control by exactly the delta`() {
        val moved = editor().select(TouchControl.Dpad).nudge(8f, -8f)

        val centre =
            moved.layout
                .applyTo(PLACEMENT, AREA)
                .controls
                .getValue(TouchControl.Dpad)
                .center
        assertEquals(188f, centre.x, DELTA)
        assertEquals(392f, centre.y, DELTA)
    }

    @Test
    fun `two nudges add up`() {
        val moved = editor().select(TouchControl.Dpad).nudge(8f, 0f).nudge(8f, 0f)

        val centre =
            moved.layout
                .applyTo(PLACEMENT, AREA)
                .controls
                .getValue(TouchControl.Dpad)
                .center
        assertEquals(196f, centre.x, DELTA)
    }

    @Test
    fun `nudge keeps the control inside the touch area on the left`() {
        val moved = editor().select(TouchControl.Dpad).nudge(-1000f, 0f)

        assertEquals(
            AREA.left,
            moved.layout
                .applyTo(PLACEMENT, AREA)
                .controls
                .getValue(TouchControl.Dpad)
                .bounds.left,
            DELTA,
        )
    }

    @Test
    fun `nudge keeps the control inside the touch area at the bottom`() {
        val moved = editor().select(TouchControl.Dpad).nudge(0f, 1000f)

        assertEquals(
            AREA.bottom,
            moved.layout
                .applyTo(PLACEMENT, AREA)
                .controls
                .getValue(TouchControl.Dpad)
                .bounds.bottom,
            DELTA,
        )
    }

    @Test
    fun `nudge keeps the editor without a selection`() {
        assertEquals(editor(), editor().nudge(8f, 8f))
    }

    @Test
    fun `nudge does not snap although the magnet is on`() {
        // B's centre line is 4 dp right of where an 8 dp nudge lands A: a drag would snap onto it.
        val layout =
            CustomLayout(
                mapOf(
                    TouchControl.A to ControlSpot(0.5f, 0.5f, 1f),
                    TouchControl.B to ControlSpot(0.5f + 12f / 360f, 0.8f, 1f),
                ),
            )
        val start = TouchEditor(PLACEMENT, AREA, layout, 1f).select(TouchControl.A)
        val before =
            start.layout
                .applyTo(PLACEMENT, AREA)
                .controls
                .getValue(TouchControl.A)
                .center

        val moved = start.nudge(8f, 0f)

        val after =
            moved.layout
                .applyTo(PLACEMENT, AREA)
                .controls
                .getValue(TouchControl.A)
                .center
        assertEquals(before.x + 8f, after.x, DELTA)
        assertEquals(Guides(), moved.guides)
    }

    @Test
    fun `nudge makes the editor dirty`() {
        assertTrue(editor().select(TouchControl.Dpad).nudge(8f, 0f).dirty)
    }

    @Test
    fun `a button added on a tall phone leaves every other control at its place`() {
        val content = ContentSize(411f, 923f)
        val area = touchArea(content, Insets(0f, 0f, 0f, 0f))
        for (id in listOf("psx", "n64", "gamecube", "ps2", "snes", "psp")) {
            val placement = splitScreen(content, Insets(0f, 0f, 0f, 0f), TouchLayout(4f / 3f), id)
            val before = customLayoutOf(placement, area)
            val opened = TouchEditor(placement, area, before, 1f)

            val change = opened.addAction(TouchAction.QuickSave).layoutChange as LayoutChange.Store

            val added = TouchControl.Action(1, TouchAction.QuickSave)
            assertEquals(id, before.spots, change.layout.spots - added)
        }
    }

    @Test
    fun `dragging a control leaves the ones at the top of the screen at their place`() {
        val opened = TouchEditor(PLACEMENT, AREA, SAVED.at(TouchControl.A, 0.5f, 0.1f), 1f)

        val change = opened.dragFreeBy(TouchControl.Dpad, 0f, 100f).layoutChange as LayoutChange.Store

        assertEquals(ControlSpot(0.5f, 0.1f, 1f), change.layout.spots.getValue(TouchControl.A))
        assertEquals(
            0.625f,
            change.layout.spots
                .getValue(TouchControl.Dpad)
                .y,
            DELTA,
        )
    }

    @Test
    fun `a control can be dragged up to the top edge of the screen`() {
        val dragged = editor().dragFreeBy(TouchControl.A, 0f, -2000f)

        val bounds =
            dragged.layout
                .applyTo(PLACEMENT, AREA)
                .controls
                .getValue(TouchControl.A)
                .bounds
        assertEquals(AREA.top, bounds.top, DELTA)
    }

    @Test
    fun `reset after a move gives back the default layout, which Done stores as no layout`() {
        val reset = editor().dragFreeBy(TouchControl.L, 0f, 400f).reset()

        assertEquals(DEFAULT, reset.layout)
        assertEquals(LayoutChange.Clear, reset.layoutChange)
    }

    @Test
    fun `the selection is within the top only when the selected control reaches it`() {
        // A is 64 dp high: centred at 80 dp its top is at 48 dp, centred at 400 dp at 368 dp.
        val high = TouchEditor(PLACEMENT, AREA, SAVED.at(TouchControl.A, 0.5f, 0.1f), 1f)
        val low = TouchEditor(PLACEMENT, AREA, SAVED.at(TouchControl.A, 0.5f, 0.5f), 1f)

        assertTrue(high.select(TouchControl.A).isSelectionWithinTop(49f))
        assertFalse(high.select(TouchControl.A).isSelectionWithinTop(47f))
        assertFalse(low.select(TouchControl.A).isSelectionWithinTop(96f))
        assertFalse(high.isSelectionWithinTop(96f))
    }
}
