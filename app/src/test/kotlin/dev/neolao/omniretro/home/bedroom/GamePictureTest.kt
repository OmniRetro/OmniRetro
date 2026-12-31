package dev.neolao.omniretro.home.bedroom

import androidx.compose.ui.layout.ContentScale
import org.junit.Assert.assertEquals
import org.junit.Test

class GamePictureTest {
    @Test
    fun `a wide or square picture takes the whole screen`() {
        assertEquals(ContentScale.FillBounds, wholeOrStretched(256f / 224))
        assertEquals(ContentScale.FillBounds, wholeOrStretched(1f))
    }

    @Test
    fun `a tall picture is seen whole`() {
        assertEquals(ContentScale.Fit, wholeOrStretched(144f / 224))
    }
}
