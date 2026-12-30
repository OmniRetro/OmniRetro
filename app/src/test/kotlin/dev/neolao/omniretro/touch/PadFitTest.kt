package dev.neolao.omniretro.touch

import dev.neolao.omniretro.companion.companionBesidePicture
import dev.neolao.omniretro.companion.isCovered
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

private val NO_INSETS = Insets(0f, 0f, 0f, 0f)
private val STATUS_AND_GESTURE_BARS = Insets(left = 0f, top = 24f, right = 0f, bottom = 24f)
private val CUTOUT_LEFT = Insets(left = 40f, top = 0f, right = 0f, bottom = 16f)
private const val SAME = 0.6f
private val MENU = TouchControl.Action(0, TouchAction.Menu)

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
        ContentSize(320f, 480f),
        ContentSize(360f, 520f),
        ContentSize(800f, 1280f),
        ContentSize(1280f, 800f),
    )
private val PICTURES =
    listOf(
        TouchLayout.GBA,
        TouchLayout(4f / 3f),
        TouchLayout(16f / 9f),
        TouchLayout(2f / 3f, keepClear = true),
        TouchLayout.FILL,
    )
private val ROOMY = listOf(ContentSize(412f, 915f), ContentSize(1100f, 500f))

/** The insets a screen of this shape may have: bars everywhere, a cutout on a side in landscape only. */
private fun insetsFor(content: ContentSize): List<Insets> {
    if (content.width > content.height) {
        return listOf(NO_INSETS, STATUS_AND_GESTURE_BARS, CUTOUT_LEFT)
    }
    return listOf(NO_INSETS, STATUS_AND_GESTURE_BARS)
}

private fun place(
    padId: String,
    content: ContentSize,
    insets: Insets = NO_INSETS,
    layout: TouchLayout = TouchLayout(4f / 3f),
) = splitScreen(content, insets, layout, padId)

private fun TouchPlacement.circle(control: TouchControl) = controls.getValue(control) as Circle

private fun TouchPlacement.rect(control: TouchControl) = controls.getValue(control) as Rect

class PadFitTest {
    @Test
    fun `every default placement has the menu button, 48 dp wide, and it is not a default control`() {
        for (padId in ALL_PAD_IDS) {
            for (content in SIZES) {
                val placement = place(padId, content)
                assertEquals("$padId $content", 24f, placement.circle(MENU).radius, 0.001f)
                assertEquals(padId, 1, placement.controls.keys.count { it is TouchControl.Action })
                assertEquals(padId, padOf(padId)!!.toSet() + MENU, placement.controls.keys)
            }
        }
    }

    @Test
    fun `a pad that is not known gets no menu button`() {
        assertFalse(MENU in place("nothing", ContentSize(360f, 640f)).controls)
    }

    @Test
    fun `a finger on the menu button fires Menu and presses no pad button`() {
        for (padId in ALL_PAD_IDS) {
            val placement = place(padId, ContentSize(360f, 640f))
            val finger = listOf(placement.circle(MENU).center)
            assertEquals(padId, setOf(TouchAction.Menu), touchedActions(placement, finger))
            assertTrue(padId, pressedButtons(placement, finger).isEmpty())
        }
    }

    @Test
    fun `the menu button keeps its size when the other controls shrink`() {
        for (padId in ALL_PAD_IDS) {
            val tight = place(padId, ContentSize(320f, 568f))
            val roomy = place(padId, ContentSize(412f, 915f))
            assertEquals(padId, roomy.circle(MENU).radius, tight.circle(MENU).radius, 0.001f)
        }
    }

    @Test
    fun `the menu button is on the bottom row, below every other control but Start`() {
        for (padId in ALL_PAD_IDS) {
            for (content in SIZES) {
                val placement = place(padId, content)
                val menu = placement.circle(MENU)
                val others = placement.controls.filterKeys { !it.isBottomRow() }.values
                assertTrue("$padId $content", others.all { it.bounds.bottom <= menu.bounds.top + SAME })
            }
        }
    }

    @Test
    fun `in portrait Select, the menu button and Start sit in a row centred on the screen`() {
        for (padId in listOf("nes", "snes", "gba", "psx", "arcade", "atari2600")) {
            val content = ContentSize(360f, 640f)
            val placement = place(padId, content)
            val select = placement.rect(TouchControl.Select)
            val menu = placement.circle(MENU)
            val start = placement.rect(TouchControl.Start)
            assertEquals(padId, select.center.y, menu.center.y, SAME)
            assertEquals(padId, start.center.y, menu.center.y, SAME)
            assertEquals(padId, content.width / 2, menu.center.x, SAME)
            assertTrue(padId, select.right < menu.bounds.left && menu.bounds.right < start.left)
            assertEquals(padId, content.width - start.right, select.left, SAME)
        }
    }

    @Test
    fun `in portrait a lone Start pill and the menu button form a group centred on the screen`() {
        for (padId in listOf("sms", "gg", "ngp", "md", "wsc", "lynx", "n64", "dreamcast")) {
            val content = ContentSize(360f, 640f)
            val placement = place(padId, content)
            val menu = placement.circle(MENU)
            val start = placement.rect(TouchControl.Start)
            assertEquals(padId, start.center.y, menu.center.y, SAME)
            assertTrue(padId, menu.bounds.right < start.left)
            assertEquals(padId, content.width / 2, (menu.bounds.left + start.right) / 2, SAME)
        }
    }

    @Test
    fun `in landscape Select is on the left, Start on the right and the menu button just right of Select`() {
        val sides = listOf("nes", "snes", "gb", "psx", "psp", "arcade", "atari2600", "atari7800")
        for (padId in sides) {
            val content = ContentSize(915f, 412f)
            val placement = place(padId, content)
            val select = placement.rect(TouchControl.Select)
            val menu = placement.circle(MENU)
            val start = placement.rect(TouchControl.Start)
            assertTrue(padId, select.right < menu.bounds.left && menu.bounds.left - select.right < 12f)
            assertTrue(padId, start.left > content.width / 2)
            assertEquals(padId, 16f, select.left, SAME)
            assertEquals(padId, content.width - 16f, start.right, SAME)
            assertEquals(padId, select.center.y, start.center.y, SAME)
        }
    }

    @Test
    fun `in landscape a pad with no Select has the menu button at the left edge and Start at the right`() {
        for (padId in listOf("sms", "lynx", "n64", "dreamcast", "gamecube", "ws")) {
            val content = ContentSize(915f, 412f)
            val placement = place(padId, content)
            assertEquals(padId, 16f, placement.circle(MENU).bounds.left, SAME)
            assertEquals(padId, content.width - 16f, placement.rect(TouchControl.Start).right, SAME)
        }
    }

    @Test
    fun `in landscape the Game Boy Advance has Select and Start on the left and the menu button after them`() {
        val placement = place("gba", ContentSize(915f, 412f))
        val select = placement.rect(TouchControl.Select)
        val start = placement.rect(TouchControl.Start)
        val menu = placement.circle(MENU)
        assertEquals(16f, select.left, SAME)
        assertTrue(select.right < start.left && start.right < menu.bounds.left)
        assertTrue(menu.bounds.right < 915f / 2)
    }

    @Test
    fun `in landscape the DS and 3DS have Start and Select on the right and the menu button on the left`() {
        for (padId in listOf("nds_stacked", "nds_side", "3ds_hybrid", "3ds_one")) {
            val content = ContentSize(915f, 412f)
            val placement = place(padId, content)
            val select = placement.rect(TouchControl.Select)
            val start = placement.rect(TouchControl.Start)
            assertEquals(padId, content.width - 16f, select.right, SAME)
            assertTrue(padId, start.right < select.left)
            assertEquals(padId, 16f, placement.circle(MENU).bounds.left, SAME)
        }
    }

    @Test
    fun `in landscape Start sits above the buttons in the right half for one pill handhelds`() {
        for (padId in listOf("gg", "ngp", "ngc")) {
            val content = ContentSize(915f, 412f)
            val placement = place(padId, content)
            val start = placement.rect(TouchControl.Start)
            val menu = placement.circle(MENU)
            assertTrue(padId, start.center.x > content.width / 2)
            assertTrue(padId, start.bottom < menu.bounds.top)
            assertTrue(padId, start.center.y < menu.center.y - 48f)
            assertEquals(padId, 16f, menu.bounds.left, SAME)
        }
    }

    @Test
    fun `in landscape the Mega Drive has Start at the bottom right, so that a companion fits above the buttons`() {
        for (padId in listOf("md", "segacd")) {
            for (content in listOf(ContentSize(915f, 412f), ContentSize(870f, 412f))) {
                val placement = place(padId, content)
                val area = Rect(0f, 0f, content.width, content.height)
                val controls = placement.controls.values.map { it.bounds }

                val places = companionBesidePicture(area, controls)!!

                assertEquals(content.width - 16f, placement.rect(TouchControl.Start).right, SAME)
                assertEquals("$padId $content", content.width, places.companion.right, SAME)
                assertFalse("$padId $content", isCovered(places.companion, controls))
            }
        }
    }

    @Test
    fun `no two controls overlap, whatever the pad, size, picture and insets`() {
        for (padId in ALL_PAD_IDS) {
            for (content in SIZES) {
                for (picture in PICTURES) {
                    for (insets in insetsFor(content)) {
                        val controls = place(padId, content, insets, picture).controls.entries.toList()
                        for ((index, first) in controls.withIndex()) {
                            for (second in controls.drop(index + 1)) {
                                assertFalse(
                                    "$padId ${content.width}x${content.height} ${first.key} and ${second.key}",
                                    overlap(first.value, second.value),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun `every control stays inside the touch area, whatever the pad, size, picture and insets`() {
        for (padId in ALL_PAD_IDS) {
            for (content in SIZES) {
                for (picture in PICTURES) {
                    for (insets in insetsFor(content)) {
                        val area = touchArea(content, insets)
                        for ((control, shape) in place(padId, content, insets, picture).controls) {
                            val bounds = shape.bounds
                            val inside =
                                bounds.left >= area.left - SAME &&
                                    bounds.right <= area.right + SAME &&
                                    bounds.top >= area.top - SAME &&
                                    bounds.bottom <= area.bottom + SAME
                            assertTrue("$padId ${content.width}x${content.height} $control", inside)
                        }
                    }
                }
            }
        }
    }

    @Test
    fun `a landscape cutout pushes the controls in from the side`() {
        val content = ContentSize(915f, 412f)
        val area = touchArea(content, CUTOUT_LEFT)
        for (padId in ALL_PAD_IDS) {
            val left = place(padId, content, CUTOUT_LEFT).controls.values.minOf { it.bounds.left }
            assertEquals(padId, area.left + 16f, left, SAME)
        }
    }

    @Test
    fun `the scale is full on a roomy screen and never leaves its range`() {
        for (padId in ALL_PAD_IDS) {
            for (content in ROOMY) {
                assertEquals("$padId $content", 1f, place(padId, content).scale, 0.001f)
            }
            for (content in SIZES) {
                val scale = place(padId, content).scale
                assertTrue("$padId $content $scale", scale >= MIN_SCALE - 0.001f && scale <= MAX_SCALE + 0.001f)
            }
        }
    }

    @Test
    fun `a default control halved at the smallest scale still fits the size range of the codec`() {
        val area = touchArea(ContentSize(320f, 568f), NO_INSETS)
        for (padId in ALL_PAD_IDS) {
            val placement = place(padId, ContentSize(320f, 568f))
            val layout = customLayoutOf(placement, area)
            for (control in padOf(padId)!!) {
                val halved = layout.spots.getValue(control).size * MIN_RELATIVE_SIZE
                assertTrue("$padId $control $halved", halved >= MIN_SIZE_FACTOR - 0.0001f)
            }
        }
    }

    @Test
    fun `the 3DS C-stick is the smallest share of its own size`() {
        val placement = place("3ds_stacked", ContentSize(320f, 568f))
        assertEquals(MIN_SCALE, placement.scale, 0.001f)
        val ratio = placement.circle(TouchControl.RightStick).radius * 2 / TouchControl.RightStick.width
        assertEquals(56f / 144f * MIN_SCALE, ratio, 0.001f)
        assertNotNull(placement.controls[MENU])
    }

    @Test
    fun `every default control can be doubled and halved, and the result is read back`() {
        for (padId in ALL_PAD_IDS) {
            for (content in listOf(ContentSize(411f, 891f), ContentSize(320f, 568f), ContentSize(568f, 120f))) {
                val area = touchArea(content, NO_INSETS)
                val layout = customLayoutOf(place(padId, content), area)
                for ((control, spot) in layout.spots) {
                    for (factor in listOf(MIN_RELATIVE_SIZE, MAX_RELATIVE_SIZE)) {
                        val resized = layout.resized(control, spot.size * factor, area)
                        val size = resized.spots.getValue(control).size
                        assertEquals("$padId $content $control", spot.size * factor, size, 0.001f)
                        assertNotNull("$padId $control", decodeCustomLayout(resized.encode(), padOf(padId)!!))
                    }
                }
            }
        }
    }

    @Test
    fun `a default layout survives the codec for every pad, the menu button included`() {
        for (padId in ALL_PAD_IDS) {
            val content = ContentSize(360f, 640f)
            val layout = customLayoutOf(place(padId, content), touchArea(content, NO_INSETS))
            assertEquals(padId, layout, decodeCustomLayout(layout.encode(), padOf(padId)!!))
        }
    }
}
