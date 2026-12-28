package dev.neolao.omniretro.companion

import dev.neolao.omniretro.touch.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CompanionPlacementTest {
    private val phone = Rect(0f, 0f, 411f, 900f)
    private val wide = Rect(0f, 0f, 900f, 400f)

    @Test
    fun `under the picture it goes down to the first control`() {
        val controls = listOf(Rect(10f, 600f, 100f, 700f), Rect(300f, 640f, 400f, 700f))

        val place = companionUnder(phone, Rect(0f, 0f, 411f, 308f), controls)

        assertEquals(Rect(0f, 308f, 411f, 596f), place)
        assertFalse(isCovered(place!!, controls))
    }

    @Test
    fun `under the picture it goes down to the bottom without touch controls`() {
        assertEquals(Rect(0f, 308f, 411f, 900f), companionUnder(phone, Rect(0f, 0f, 411f, 308f), emptyList()))
    }

    @Test
    fun `under the picture it keeps a height one can read, behind the controls when they leave less`() {
        val controls = listOf(Rect(10f, 350f, 100f, 700f))

        val place = companionUnder(phone, Rect(0f, 0f, 411f, 308f), controls)!!

        assertEquals(150f, place.height, 0.01f)
        assertTrue(isCovered(place, controls))
    }

    @Test
    fun `it is not shown where the picture leaves no room`() {
        assertNull(companionUnder(phone, Rect(0f, 0f, 411f, 850f), emptyList()))
        assertNull(
            companionBesidePicture(
                Rect(0f, 0f, 300f, 200f),
                listOf(Rect(0f, 0f, 120f, 200f), Rect(180f, 0f, 300f, 200f)),
            ),
        )
    }

    @Test
    fun `beside the picture it takes a third of the width, above the controls on the right`() {
        val controls = listOf(Rect(10f, 200f, 150f, 390f), Rect(750f, 220f, 890f, 390f))

        val places = companionBesidePicture(wide, controls)!!

        assertEquals(Rect(0f, 0f, 594f, 400f), places.picture)
        assertEquals(Rect(594f, 0f, 900f, 216f), places.companion)
    }

    @Test
    fun `beside the picture it takes the whole height without touch controls`() {
        assertEquals(Rect(594f, 0f, 900f, 400f), companionBesidePicture(wide, emptyList())!!.companion)
    }

    @Test
    fun `the picture and the companion share the room between the controls when those reach the top`() {
        val controls = listOf(Rect(10f, 10f, 150f, 390f), Rect(750f, 10f, 890f, 390f))

        val places = companionBesidePicture(wide, controls)!!

        assertEquals(154f, places.picture.left, 0.01f)
        assertEquals(746f, places.companion.right, 0.01f)
        assertTrue(places.picture.right < places.companion.left)
        assertTrue(places.picture.width > places.companion.width)
        assertFalse(isCovered(places.companion, controls))
    }
}
