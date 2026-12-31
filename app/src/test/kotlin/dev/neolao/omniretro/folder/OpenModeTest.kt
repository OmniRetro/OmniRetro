package dev.neolao.omniretro.folder

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenModeTest {
    @Test
    fun `accepts the modes of Android`() {
        for (mode in listOf("r", "w", "wt", "wa", "rw", "rwt")) {
            assertTrue(mode, isOpenMode(mode))
        }
    }

    @Test
    fun `refuses a read that would empty the file, and anything else`() {
        for (mode in listOf("rt", "ra", "", "t", "R", "r ")) {
            assertFalse(mode, isOpenMode(mode))
        }
    }
}
