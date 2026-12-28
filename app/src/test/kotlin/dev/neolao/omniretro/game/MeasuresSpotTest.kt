package dev.neolao.omniretro.game

import dev.neolao.omniretro.touch.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MeasuresSpotTest {
    private val content = Rect(0f, 0f, 360f, 640f)
    private val picture = Rect(0f, 0f, 360f, 270f)

    private fun spot(
        controls: List<Rect>,
        picture: Rect = this.picture,
        content: Rect = this.content,
    ) = measuresSpot(width = 100f, height = 20f, picture = picture, content = content, obstacles = controls)

    @Test
    fun `puts the line at the top left of the picture when nothing is there`() {
        assertEquals(Rect(0f, 0f, 100f, 20f), spot(emptyList()))
    }

    @Test
    fun `puts the line at the top centre when a control is on the left`() {
        assertEquals(Rect(130f, 0f, 230f, 20f), spot(listOf(Rect(0f, 0f, 60f, 60f))))
    }

    @Test
    fun `puts the line at the top right when controls are on the left and in the centre`() {
        val controls = listOf(Rect(0f, 0f, 60f, 60f), Rect(150f, 0f, 200f, 60f))
        assertEquals(Rect(260f, 0f, 360f, 20f), spot(controls))
    }

    @Test
    fun `puts the line one row lower when the top row is taken`() {
        val controls = listOf(Rect(0f, 0f, 360f, 20f))
        assertEquals(Rect(0f, 20f, 100f, 40f), spot(controls))
    }

    @Test
    fun `gives no spot when the controls cover the whole picture`() {
        assertNull(spot(listOf(Rect(0f, 0f, 360f, 270f))))
    }

    @Test
    fun `lets a control that only touches the line stay beside it`() {
        assertEquals(Rect(0f, 0f, 100f, 20f), spot(listOf(Rect(100f, 0f, 150f, 20f))))
    }

    @Test
    fun `skips the rows above the content area`() {
        val under = Rect(0f, -30f, 360f, 240f)
        val inside = spot(emptyList(), picture = under, content = content)
        assertEquals(Rect(0f, 10f, 100f, 30f), inside)
    }

    @Test
    fun `keeps the line inside the content area on the sides`() {
        val wide = Rect(-50f, 0f, 400f, 270f)
        assertEquals(Rect(125f, 0f, 225f, 20f), spot(emptyList(), picture = wide))
    }

    @Test
    fun `gives no spot when the picture is lower than the line`() {
        assertNull(spot(emptyList(), picture = Rect(0f, 0f, 360f, 10f)))
    }
}
