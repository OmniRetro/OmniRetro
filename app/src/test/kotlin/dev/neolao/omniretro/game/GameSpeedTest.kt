package dev.neolao.omniretro.game

import com.swordfish.libretrodroid.session.PictureCount
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GameSpeedTest {
    private val start = PictureCount(pictures = 1_000, nanos = 5_000_000_000)

    @Test
    fun `gives 60 pictures per second and 16 point 7 ms for 120 pictures in 2 seconds`() {
        val speed = gameSpeed(start, PictureCount(pictures = 1_120, nanos = 7_000_000_000))
        assertEquals(60, speed?.picturesPerSecond)
        assertEquals(16.7f, speed?.millisPerPicture ?: 0f, 0.05f)
    }

    @Test
    fun `gives 40 ms per picture for 25 pictures per second`() {
        val speed = gameSpeed(start, PictureCount(pictures = 1_050, nanos = 7_000_000_000))
        assertEquals(25, speed?.picturesPerSecond)
        assertEquals(40f, speed?.millisPerPicture ?: 0f, 0.05f)
    }

    @Test
    fun `gives no milliseconds when no picture came`() {
        val speed = gameSpeed(start, PictureCount(pictures = 1_000, nanos = 7_000_000_000))
        assertEquals(0, speed?.picturesPerSecond)
        assertNull(speed?.millisPerPicture)
    }

    @Test
    fun `gives nothing when no time passed`() {
        assertNull(gameSpeed(start, PictureCount(pictures = 1_010, nanos = 5_000_000_000)))
    }

    @Test
    fun `gives nothing when a reading is missing`() {
        val reading = PictureCount(pictures = 1_120, nanos = 7_000_000_000)
        assertNull(gameSpeed(null, reading))
        assertNull(gameSpeed(start, null))
    }
}
