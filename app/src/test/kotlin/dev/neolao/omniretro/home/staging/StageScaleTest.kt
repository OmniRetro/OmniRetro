package dev.neolao.omniretro.home.staging

import org.junit.Assert.assertEquals
import org.junit.Test

class StageScaleTest {
    @Test
    fun `follows the height in landscape and the width in portrait`() {
        assertEquals(StageScale(1f), stageScaleOf(960f, 540f))
        assertEquals(StageScale(0.75f), stageScaleOf(900f, 405f))
        assertEquals(StageScale(0.75f), stageScaleOf(360f, 800f))
    }

    @Test
    fun `shrinks on a squarer screen, where the room would not fit`() {
        assertEquals(StageScale(0.8f), stageScaleOf(720f, 700f))
        assertEquals(StageScale(0.8f), stageScaleOf(700f, 800f))
    }
}
